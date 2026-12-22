#!/usr/bin/env bash
# JVM and dictionary tests, plus Android compilation when the SDK is installed.
set -euo pipefail
cd "$(dirname "$0")"
if grep -RnE --include='*.java' '^[[:space:]]*import[[:space:]]+(static[[:space:]]+)?android' core text; then
    echo "Error: core and text must not import Android classes." >&2
    exit 1
fi

rm -rf build/test && mkdir -p build/test
javac --release 17 -encoding UTF-8 -d build/test $(find core/src text/src text/cli core/test text/test -name '*.java')
for t in $(find core/test text/test -name '*Test.java' | sort); do
    t="${t#*/test/}"; t="${t%.java}"
    java -cp build/test "${t//\//.}"
done

PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s tools

SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="$SDK/build-tools/${BUILD_TOOLS_VERSION:-35.0.0}"
PLATFORM="$SDK/platforms/android-35/android.jar"
if [ ! -d "$SDK" ]; then
    echo "Android compilation skipped: SDK not found at $SDK"
    exit 0
fi
[ -f "$PLATFORM" ] || { echo "Android SDK Platform 35 is required (sdkmanager \"platforms;android-35\")" >&2; exit 1; }
PLATFORM29="$SDK/platforms/android-29/android.jar"
[ -f "$PLATFORM29" ] || { echo "Android SDK Platform 29 is required (sdkmanager \"platforms;android-29\")" >&2; exit 1; }
[ -x "$BT/aapt2" ] || { echo "Android build-tools are required at $BT" >&2; exit 1; }

rm -rf build/android && mkdir -p build/android/gen build/android/classes
cat > build/android/AndroidManifest.xml <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="io.github.bsamsonov.listenreadkit.test">
    <application />
</manifest>
XML
"$BT/aapt2" compile --dir ui/res -o build/android/kit-res.zip
"$BT/aapt2" link -o build/android/r.apk -I "$PLATFORM" --manifest build/android/AndroidManifest.xml \
    --java build/android/gen --extra-packages io.github.bsamsonov.listenreadkit.ui \
    --min-sdk-version 29 --target-sdk-version 35 build/android/kit-res.zip
javac --release 17 -Xlint:-options -encoding UTF-8 -classpath "$PLATFORM" -d build/android/classes \
    $(find core/src text/src anki/src ui/src build/android/gen -name '*.java')
echo "Android compilation (API 35): OK"

# The example app sees only the public API of the compiled kit.
"$BT/aapt2" link -o build/android/example.apk -I "$PLATFORM" --manifest example/AndroidManifest.xml \
    --min-sdk-version 29 --target-sdk-version 35 build/android/kit-res.zip
mkdir -p build/android/example
javac --release 17 -Xlint:-options -encoding UTF-8 -classpath "build/android/classes:$PLATFORM" -d build/android/example \
    $(find example/src -name '*.java')
echo "Example compilation: OK"

# Android 10 (minSdk): only Compat may use what came later. javac also sees what the dex does not (constants of newer
# versions are copied into the code), the dex shows what javac takes from the JDK.
UI=io/github/bsamsonov/listenreadkit/ui
rm -rf build/api29 && mkdir -p build/api29/compat/$UI build/api29/classes build/api29/dex
cp build/android/classes/$UI/Compat*.class build/api29/compat/$UI/
javac --release 17 -Xlint:-options -encoding UTF-8 -classpath "$PLATFORM29:build/api29/compat" -d build/api29/classes \
    $(find core/src text/src anki/src ui/src build/android/gen -name '*.java' ! -path ui/src/$UI/Compat.java)
"$BT/d8" --min-api 29 --lib "$PLATFORM" --output build/api29/dex $(find build/android/classes -name '*.class')
"$BT/dexdump" -d build/api29/dex/classes.dex \
    | PYTHONDONTWRITEBYTECODE=1 python3 tools/check_api.py "$PLATFORM29" --allow "L$UI/Compat;"
echo "API 29: OK"

# Tests of the ui classes which need no device: android.jar only throws, so they stay with plain Java parts.
mkdir -p build/android/test
javac --release 17 -Xlint:-options -encoding UTF-8 -classpath "build/android/classes:$PLATFORM" -d build/android/test \
    $(find ui/test core/test -name '*.java')
for t in $(find ui/test -name '*Test.java' | sort); do
    t="${t#*/test/}"; t="${t%.java}"
    java -cp "build/android/test:build/android/classes:$PLATFORM" "${t//\//.}"   # the platform: WordCard is loaded
done
