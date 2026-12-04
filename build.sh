#!/bin/sh
# Builds the APK with the plain Android SDK tools. No Gradle, no dependencies.
#
#   ./build.sh            build into build/
#   ./build.sh install    build, then install on the connected device
#
# Put overrides in local.env (not committed). See docs/building.md.
set -e
cd "$(dirname "$0")"
[ -f local.env ] && . ./local.env

SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
BT="${BUILD_TOOLS:-$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)}"
JAR="${PLATFORM:-$(ls -d "$SDK"/platforms/android-* | sort -V | tail -1)}/android.jar"

VERSION=$(sed -n 's/.*versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)
OUT="build/ink-home-$VERSION.apk"

rm -rf build && mkdir -p build/classes build/dex

"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml -A assets build/res.zip
javac --release 11 -Xlint:-options -cp "$JAR" -d build/classes $(find src -name '*.java')
# bundled libraries, if fetched (tools/fetch-libs.sh); Ink Home only reaches them by reflection
LIBS=$(find libs -name '*.jar' 2>/dev/null || true)
"$BT/d8" --release --min-api 26 --lib "$JAR" --output build/dex $(find build/classes -name '*.class') $LIBS

cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q -j ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk

# Without a keystore of your own, sign with a throwaway one made on first build.
# Fine for your own device. An APK signed this way can't update an official release.
if [ -z "$KEYSTORE" ]; then
  KEYSTORE=debug.keystore
  KEYSTORE_PASS=android
  KEY_ALIAS=debug
  if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
      -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Debug" >/dev/null 2>&1
  fi
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "${KEY_ALIAS:-inkhome}" \
  --ks-pass "pass:$KEYSTORE_PASS" --key-pass "pass:$KEYSTORE_PASS" \
  --out "$OUT" build/aligned.apk

echo "built $OUT"
if [ "$1" = "install" ]; then
  "$SDK/platform-tools/adb" install -r "$OUT"
fi
