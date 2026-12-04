# Building

The whole build is [`build.sh`](../build.sh), about fifty lines calling the SDK tools directly. I didn't want a Gradle project for a handful of source files.

## What you need

- A JDK, 11 or newer.
- The Android SDK with one **build-tools** version and one **platform** installed. Android Studio's SDK Manager is the easy way to get both. `sdkmanager "build-tools;35.0.0" "platforms;android-35"` works too.
- `zip`, which macOS and most Linux systems already have.

The script looks for the SDK in `$ANDROID_HOME` and falls back to `~/Library/Android/sdk`, the default on macOS. On Linux, set `ANDROID_HOME`. I've only built it on a Mac.

## Build

```sh
./build.sh
```

The APK lands in `build/ink-home-<version>.apk`. The version comes from `versionName` in `AndroidManifest.xml`.

```sh
./build.sh install
```

does the same and then installs it on the connected device with `adb install -r`. USB debugging has to be on: Apps → ≡ → App Management → USB Debug Mode.

## Signing

Android won't install an unsigned APK. If you don't say otherwise, the script makes a throwaway key (`debug.keystore`) the first time and signs with that. That's all you need for your own tablet.

Because your key isn't mine, your build can't be installed over a release downloaded from this repo, or the other way round. Uninstall one before installing the other.

## Settings

Create a file called `local.env` next to the script if you want to override anything. It's read on every build and ignored by git.

```sh
# sign with your own key instead of the throwaway one
KEYSTORE="$HOME/keys/mine.keystore"
KEYSTORE_PASS="..."
KEY_ALIAS=mykey

# pin SDK versions instead of using the newest installed
BUILD_TOOLS="$ANDROID_HOME/build-tools/35.0.0"
PLATFORM="$ANDROID_HOME/platforms/android-35"

# pick a device when more than one is connected
export ANDROID_SERIAL=abc123
```

## Layout of the repo

```
AndroidManifest.xml
build.sh
assets/fonts/        the font files
res/                 app icon and theme
src/dev/inkhome/
  HomeActivity       the home screen
  HomeRouter         catches the Home button
  PersonalizeActivity  name, title, icon
  OwnerLine          the "icon name > title" strip
  Glyph              every icon, drawn in code
  Monogram, YearBar  app initials, the year bar
  Fonts, Prefs       typefaces, saved choices
```

## The bundled library

Builds bundle one library, [HiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) (Apache-2.0). It's only used by the front light key, to reach the Boox light controller that newer Android hides from apps. Fetch it before building:

```sh
sh tools/fetch-libs.sh   # downloads it from Maven Central into libs/, checking its SHA-1
./build.sh
```

Without it the app still builds and runs; the front light key falls back to Boox's brightness panel.
