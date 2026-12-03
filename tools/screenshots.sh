#!/bin/sh
# Takes the README screenshots on an emulator set to the Palma 3's screen
# (824 x 1648, about 300 dpi), with sample favorites and books loaded.
# Run by .github/workflows/screenshots.yml; needs a rootable emulator image.
set -eu

OUT=docs/screenshots
PKG=dev.inkhome
mkdir -p "$OUT"

adb wait-for-device
adb root >/dev/null; sleep 3; adb wait-for-device
adb shell wm size 824x1648
adb shell wm density 300

# quiet, fixed status bar
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0915 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 82 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null

adb install -r build/ink-home-*.apk
# first start creates the data folder, then stop it to load sample settings
adb shell am start -W -n "$PKG/.HomeActivity" >/dev/null; sleep 2
adb shell am force-stop "$PKG"

# six installed apps as favorites, as full component names
FAVS=$(adb shell cmd package query-activities --brief \
        -a android.intent.action.MAIN -c android.intent.category.LAUNCHER \
    | tr -d '\r' | grep '/' | sed 's/^ *//' | grep -v "^$PKG/" \
    | awk -F/ '{ c=$2; if (substr(c,1,1)==".") c=$1 c; print $1 "/" c }' \
    | head -6 | awk 'BEGIN{ORS="&#10;"} {print}')

BOOKS='[{&quot;kind&quot;:&quot;kindle&quot;,&quot;title&quot;:&quot;Project Hail Mary&quot;,&quot;target&quot;:&quot;B08FHBV4ZX&quot;,&quot;autoTitle&quot;:false},{&quot;kind&quot;:&quot;kindle&quot;,&quot;title&quot;:&quot;The Hobbit&quot;,&quot;target&quot;:&quot;B007978NPG&quot;,&quot;autoTitle&quot;:false}]'

cat > /tmp/inkhome.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="favoriteOrder">${FAVS}</string>
    <boolean name="appIcons" value="true" />
    <string name="books">${BOOKS}</string>
</map>
XML
adb push /tmp/inkhome.xml /data/local/tmp/inkhome.xml >/dev/null
OWNER=$(adb shell stat -c %u:%g /data/data/$PKG | tr -d '\r')
adb shell "mkdir -p /data/data/$PKG/shared_prefs \
  && cp /data/local/tmp/inkhome.xml /data/data/$PKG/shared_prefs/inkhome.xml \
  && chown -R $OWNER /data/data/$PKG/shared_prefs \
  && chmod 660 /data/data/$PKG/shared_prefs/inkhome.xml \
  && restorecon -R /data/data/$PKG/shared_prefs"

shot() { # name, then activity to open
    adb shell am start -W -n "$PKG/$2" >/dev/null
    sleep "${3:-4}"
    adb exec-out screencap -p > "$OUT/$1.png"
    echo "took $OUT/$1.png"
}

# home: give the covers time to download on the first start
shot home .HomeActivity 15
shot favorites .FavoritesActivity
adb shell input keyevent KEYCODE_BACK; sleep 1
shot add-book .AddBookActivity
adb shell input keyevent KEYCODE_BACK; sleep 1
shot personalize .PersonalizeActivity
