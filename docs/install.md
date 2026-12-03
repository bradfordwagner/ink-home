# Installing Ink Home

Takes about two minutes. You don't need a computer, though it's a little quicker with one.

Everything below was done on a Go 10.3 (Gen II) Lumi with firmware 4.2. Menu names may differ slightly on other models.

## 1. Get the APK onto the tablet

Pick whichever is easiest.

**On the tablet itself.** Open NeoBrowser, go to the [releases page](https://github.com/YadaCoder/ink-home/releases/latest) and download `ink-home-x.y.z.apk`. Open the downloaded file. If Android asks whether to allow installs from this source, allow it and go back.

**From a computer over USB.** Copy the APK to the tablet's storage, then open it from Storage on the tablet. BOOXDrop works too.

**With adb**, if you have it set up:

```sh
adb install ink-home-1.0.0.apk
```

## 2. Unfreeze it

Boox has a feature called App Freeze, and by default it freezes every app you install yourself. A frozen app doesn't open and won't show up in the next step, so this one matters.

1. Open the stock **Apps** tab.
2. Tap the **≡** menu in the top right corner.
3. **App Management**, then **App Freeze**.
4. Find **Ink Home** in the list and switch it **OFF**.

The line at the bottom should now read `Frozen: 0`.

## 3. Put it behind the Home button

Go home the way you usually do, with the gesture or the NaviBall.

Instead of the stock screen you get a small box titled **Complete action using**, with two entries:

- **ContentBrowser**, which is the stock Boox screen under its internal name
- **Ink Home**

Tap **Ink Home**, then **Always**.

<p align="center">
  <img src="install.png" width="460" alt="Freeze Settings with Ink Home switched off, and the Complete action using box">
</p>

From now on Home lands on Ink Home, and it stays that way after a restart.

## 4. Make it yours

Tap "favorites", then edit, to pick your apps. Tap "reading", then add, for book shortcuts. Hold the date to personalize. See [customizing](customize.md).

## Updating

Install the new APK over the old one. Your favorites, books and settings are kept, as long as the new APK is signed with the same key, and so is the Home button choice. You don't have to unfreeze it again.

## If something's off

**The box in step 3 never appears.** Ink Home is still frozen. Go back to step 2. If it's already off, open Ink Home once from the Apps tab and try Home again.

**I tapped "Just once".** No harm done. The box will come back the next time you go home.

**I picked ContentBrowser and Always by accident.** I haven't had to undo this myself. It should be the same **Open by default → Clear default preferences** button, on the stock launcher's page under **App Management → App Info** rather than Ink Home's. If you can't find it, open an issue and we'll work it out.

**Ink Home stopped opening after an update of the tablet.** Check App Freeze first. If that's fine, the firmware may have changed something. Please [open an issue](https://github.com/YadaCoder/ink-home/issues) with your model and firmware version.

## Removing it

Either of these puts things back exactly as they were:

- **Keep the app, give Home back to Boox:** Apps → ≡ → App Management → App Info → Ink Home → Open by default → **Clear default preferences**.
- **Uninstall:** same App Info page, **Uninstall**.

Ink Home doesn't change any system setting, so there's nothing else to undo.
