#!/usr/bin/env bash
# JVM and dictionary tests, plus Android compilation when the SDK is installed.
#   bash test.sh                the tests
#   bash test.sh --update-api   the same, and docs/api/signatures.txt is written anew after a change of the public API
set -euo pipefail
cd "$(dirname "$0")"
if grep -RnE --include='*.java' '^[[:space:]]*import[[:space:]]+(static[[:space:]]+)?android' core text; then
    echo "Error: core and text must not import Android classes." >&2
    exit 1
fi
if grep -RnE --include='*.java' 'Log\.[a-z]+\(.*, *(e|ex|error|failure|cause)\)' anki ui; then
    echo "Error: the message of an exception may hold what the reader reads: log Trace.of(e)." >&2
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

# The public API is the one in docs/api/signatures.txt.
rm -rf build/tools && mkdir -p build/tools
javac --release 17 -d build/tools tools/ApiSnapshot.java
javac --release 17 -Xlint:-options -encoding UTF-8 -proc:only -processorpath build/tools -processor ApiSnapshot \
    -Aout=build/signatures.txt -classpath "$PLATFORM" $(find core/src text/src anki/src ui/src build/android/gen -name '*.java')
if [ "${1:-}" = --update-api ]; then
    cp build/signatures.txt docs/api/signatures.txt
elif ! diff -u docs/api/signatures.txt build/signatures.txt; then
    echo "Error: the public API has changed. If that is intended, run \"bash test.sh --update-api\", describe the change in" >&2
    echo "docs/api and CHANGELOG.md, and take a new minor version. A class for the kit only is marked @Internal." >&2
    exit 1
fi
echo "Public API: OK"

# The example app and the examples of docs/api see only the public API of the compiled kit.
mkdir -p build/android/example build/android/docs build/android/assets
javac --release 17 -Xlint:-options -encoding UTF-8 -classpath "build/android/classes:$PLATFORM" -d build/android/example \
    $(find example/src -name '*.java')
javac --release 17 -Xlint:-options,-deprecation -encoding UTF-8 -classpath "build/android/classes:$PLATFORM" -d build/android/docs \
    $(find docs/api/examples -name '*.java')
for f in $(grep -rl 'void main(' docs/api/examples | sort); do
    c="docs.${f#docs/api/examples/}"; c="${c%.java}"
    java -ea -cp "build/android/docs:build/android/classes" "${c//\//.}" > build/android/docs.log 2>&1 \
        || { cat build/android/docs.log; echo "Error: $f" >&2; exit 1; }
done
python3 -B tools/check_internal.py example docs/api/examples
python3 -B tools/check_app.py example
python3 -B tools/check_docs.py "$PLATFORM"
printf 'word\n' > build/android/assets/dict.tsv   # its build needs the network; here only the script is tried
ASSETS="$PWD/build/android/assets" OUT="$PWD/build/android/example-apk" bash example/build.sh > build/android/example.log 2>&1 \
    || { cat build/android/example.log; exit 1; }
echo "Examples: OK"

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
