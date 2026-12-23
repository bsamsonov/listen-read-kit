#!/usr/bin/env bash
# Builds the example app with the kit from source, without Gradle: a start for the build of your own app.
# Needs JDK 17, Python 3, curl and zip, and in the Android SDK "platforms;android-35" and "build-tools;35.0.0".
#   KIT     the folder of the kit; in your app it is ../kit
#   ASSETS  the folder with dict.tsv; made by the first build, which downloads 20 MB
#   OUT     the build folder; the APK is $OUT/app.apk
set -euo pipefail
cd "$(dirname "$0")"
KIT="${KIT:-..}"
ASSETS="${ASSETS:-$KIT/assets}"
OUT="${OUT:-$KIT/build/example}"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="$SDK/build-tools/${BUILD_TOOLS_VERSION:-35.0.0}"
PLATFORM="$SDK/platforms/android-35/android.jar"

if [ ! -f "$ASSETS/dict.tsv" ]; then
    bash "$KIT/tools/get_dict.sh"
    mkdir -p "$ASSETS"
    python3 "$KIT/tools/build_dict.py" "$KIT/dict/en-ru.sqlite3" "$ASSETS/dict.tsv"
fi

rm -rf "$OUT/gen" "$OUT/classes" "$OUT/dex"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

# Resources, manifest and assets. An app with resources of its own compiles and links them here too.
"$BT/aapt2" compile --dir "$KIT/ui/res" -o "$OUT/kit-res.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$PLATFORM" --manifest AndroidManifest.xml --java "$OUT/gen" \
    --extra-packages io.github.bsamsonov.listenreadkit.ui --min-sdk-version 29 --target-sdk-version 35 \
    -A "$ASSETS" -A "$KIT/dicts" -A "$KIT/notices" "$OUT/kit-res.zip"

# Code: the sources of the app together with those of the kit.
javac --release 17 -Xlint:-options -encoding UTF-8 -classpath "$PLATFORM" -d "$OUT/classes" \
    $(find src "$KIT/core/src" "$KIT/text/src" "$KIT/anki/src" "$KIT/ui/src" "$OUT/gen" -name '*.java')
"$BT/d8" --min-api 29 --lib "$PLATFORM" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
(cd "$OUT/dex" && zip -q ../unsigned.apk classes*.dex)

# A key for debugging. Keep the key of a published app: an update must be signed with the same one.
[ -f "$OUT/debug.keystore" ] || keytool -genkeypair -keystore "$OUT/debug.keystore" -storepass android -keypass android \
    -alias debug -keyalg RSA -validity 10000 -dname "CN=Debug" 2> /dev/null
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "$OUT/debug.keystore" --ks-pass pass:android --out "$OUT/app.apk" "$OUT/aligned.apk"
echo "APK: $OUT/app.apk"
