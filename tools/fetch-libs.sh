#!/bin/sh
# Fetches the one library Ink Home bundles into libs/:
#   HiddenApiBypass (LSPosed, Apache-2.0), used only by the front light key to
#   reach the Boox light controller, which newer Android hides from apps.
# Checked against Maven Central's SHA-1. build.sh picks up whatever is in libs/.
set -eu
GROUP=org/lsposed/hiddenapibypass
NAME=hiddenapibypass
VERSION=6.1
BASE="https://repo1.maven.org/maven2/$GROUP/$NAME/$VERSION/$NAME-$VERSION.aar"

mkdir -p libs
tmp=$(mktemp -d)
curl -sSfL --retry 6 --retry-all-errors --retry-delay 15 -o "$tmp/lib.aar" "$BASE"
want=$(curl -sSfL --retry 6 --retry-all-errors --retry-delay 15 "$BASE.sha1" | cut -c1-40)
have=$(sha1sum "$tmp/lib.aar" 2>/dev/null | cut -c1-40 || shasum "$tmp/lib.aar" | cut -c1-40)
[ "$want" = "$have" ] || { echo "checksum mismatch for $NAME $VERSION" >&2; exit 1; }
(cd "$tmp" && unzip -q -o lib.aar classes.jar)
mv "$tmp/classes.jar" "libs/$NAME-$VERSION.jar"
rm -rf "$tmp"
echo "libs/$NAME-$VERSION.jar"
