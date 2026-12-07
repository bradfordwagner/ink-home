<p align="center">
  <img src="docs/icon.svg" width="88" alt="Ink Home icon">
</p>

# Ink Home

A quiet home screen for Boox e-ink devices. Black on white, two typefaces, nothing that moves.

<p align="center">
  <img src="docs/screenshots/home.png" width="300" alt="Ink Home on a Boox Palma 3: date and battery, the reading row with two book covers, and a grid of favorite apps">
</p>

<p align="center"><sub>On a Palma 3 sized screen. The original layout for the 10" tablets is <a href="docs/home.png">here</a>.</sub></p>

I bought a Go 10.3 for reading and for planning my work. The stock home screen always felt like a phone launcher stretched over paper, and since firmware 4 Boox no longer lets you pick a different one. So I wrote my own, and found a way to put it behind the Home button without root.

## What's on the page

- **The date**, with the time and battery beside it.
- **Reading**: shortcuts straight into a book. A Kindle book by its Amazon link, or an EPUB, PDF or TXT on the device. Covers are prepared for e-ink (greyscale, dithered to the panel's 16 levels), and file shortcuts show how far you've read when Boox shares it. Tap "reading" for add, reorder and remove.
- **Favorites**: the apps you pick, in the order you choose, as crisp 1-bit icons. Tap "favorites" for find, edit and the full list.
- **Files, Library, Settings** in a slim bar along the bottom.
- **No scrolling.** Reading and favorites share the screen in whole rows; anything that doesn't fit goes on further pages. Swipe sideways in a section, or tap its page dots.
- **Volume keys** do what you choose on the home screen: a press and a hold each, from front light, clean refresh, open your current book or any app, find, scroll, or size. Out of the box they make everything bigger and smaller.

No account, no background service. The only network use is fetching a Kindle book's cover and title once, when you add it to the reading row; everything else works offline. The APK is about 700 KB, most of it fonts.

## Will it work on my Boox?

| Device | Firmware | Status |
| --- | --- | --- |
| Go 10.3 (Gen II) Lumi | 4.2 | Works, this is my daily device |

That's the only one I own. It should behave the same on other models running firmware 4.x, but I can't promise that. If you try it, please [open an issue](https://github.com/YadaCoder/ink-home/issues) with your model and firmware, whether it worked or not, and I'll keep this table honest.

## Install

1. Download the APK from the [latest release](https://github.com/bradfordwagner/ink-home/releases/latest) and install it.
2. If it won't open, unfreeze it. On the Palma: **Settings → Apps & Notifications → Freeze Settings**. On the 10" tablets: **Apps → ≡ → App Management → App Freeze**. Boox freezes newly installed apps.
3. Make it your home screen. On the Palma 3: **Settings → Default apps → Desktop → Ink Home**. On firmware that doesn't list it there, press Home; a box asks which app to use. Pick **Ink Home**, then **Always**.

The [install guide](docs/install.md) has the long version, with a screenshot and what to do when a step doesn't go as described.

## More screens

<p align="center">
  <img src="docs/screenshots/favorites.png" width="220" alt="Choosing favorites: tap apps to tick them, the number is their place">
  <img src="docs/screenshots/add-book.png" width="220" alt="Adding a reading shortcut: a Kindle book or a file on the device">
  <img src="docs/screenshots/personalize.png" width="220" alt="Personalize: app icons or letters, and size">
</p>

**Favorites** (tap "favorites", then edit): tick apps; the number is their place. "reorder" shows just your favorites; tap one, tap another, they swap.
**Add shortcut** (tap "reading", then add): paste a Kindle book's Amazon link, or pick a file.
**Personalize** (hold the date): app icons or letters, and size.

Want different tiles, another font, your own icon in the list, or a different app name? That takes a rebuild, which is one script and about ten seconds. See [customizing](docs/customize.md).

## Going back

Nothing here is permanent.

- To give the Home button back to Boox, pick the Boox launcher under **Settings → Default apps → Desktop**, or clear Ink Home's defaults under **App Info → Ink Home → Open by default**.
- Or just uninstall it. Home goes straight back to the stock screen.

## Rough edges

- Kindle reading progress isn't shown: Kindle keeps your position to itself.
- A Kindle title comes from the book's Amazon page, which sometimes answers with a captcha instead. Hold the book and rename it if the title doesn't fill in.
- It's laid out for portrait. Landscape works but nobody has made it pretty.
- All of this leans on how firmware 4.2 behaves. A Boox update could break it, and if one does I'll say so here.

## Build it yourself

You need a JDK and the Android SDK. No Gradle, no dependencies.

```sh
./build.sh           # writes build/ink-home-<version>.apk
./build.sh install   # and installs it on the connected tablet
```

More in [building](docs/building.md). If you're curious how an app that isn't allowed to be the launcher ends up behind the Home button anyway, that's in [how it works](docs/how-it-works.md).

## Licence

[MIT](LICENSE). The bundled fonts, [Literata](https://github.com/googlefonts/literata) and [JetBrains Mono](https://github.com/JetBrains/JetBrainsMono), are under the SIL Open Font License. Copies are in [`licenses/`](licenses).

Not affiliated with Onyx or Boox.
