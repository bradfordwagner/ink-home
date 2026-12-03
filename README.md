<p align="center">
  <img src="docs/icon.svg" width="88" alt="Ink Home icon">
</p>

# Ink Home

A quiet home screen for Boox e-ink tablets. Black on white, two typefaces, nothing that moves.

<p align="center">
  <img src="docs/home.png" width="520" alt="Ink Home on a Boox Go 10.3">
</p>

I bought a Go 10.3 for reading and for planning my work. The stock home screen always felt like a phone launcher stretched over paper, and since firmware 4 Boox no longer lets you pick a different one. So I wrote my own, and found a way to put it behind the Home button without root.

## What's on the page

- **The date**, big, with the time next to it.
- **Notes, Library, Quick note.** Quick note opens a blank page. The stock one reopens whatever template you used last, which is not what I want from a quick note.
- **Files, Settings, Boox home.** The stock screen is always one tap away.
- **Every installed app**, in alphabetical order. Tap to open, hold for its app info.
- **The year so far**, one block per month.
- **A status line** with your name, your title and a small icon, plus uptime, Wi-Fi and battery. Hold it to change what it says.

No account, no background service. The only network use is fetching a Kindle book's cover and title once, when you add it to the reading row; everything else works offline. The APK is about 700 KB, most of it fonts.

## Will it work on my Boox?

| Device | Firmware | Status |
| --- | --- | --- |
| Go 10.3 (Gen II) Lumi | 4.2 | Works, this is my daily device |

That's the only one I own. It should behave the same on other models running firmware 4.x, but I can't promise that. If you try it, please [open an issue](https://github.com/YadaCoder/ink-home/issues) with your model and firmware, whether it worked or not, and I'll keep this table honest.

## Install

1. Download the APK from the [latest release](https://github.com/YadaCoder/ink-home/releases/latest) and install it.
2. Unfreeze it: **Apps → ≡ → App Management → App Freeze**, switch Ink Home to **OFF**. Boox freezes every newly installed app, and a frozen app can't open.
3. Go home the way you normally do. A box asks which app to use. Pick **Ink Home**, then **Always**.
4. Hold the black line at the bottom to add your name.

The [install guide](docs/install.md) has the long version, with a screenshot and what to do when a step doesn't go as described.

## Make it yours

Hold the black status line. You get a screen for your name, your title and one of twelve icons.

<p align="center">
  <img src="docs/personalize.png" width="420" alt="The personalize screen">
</p>

Want different tiles, another font, your own icon in the list, or a different app name? That takes a rebuild, which is one script and about ten seconds. See [customizing](docs/customize.md).

## Going back

Nothing here is permanent.

- Tap **Boox home** whenever you want the stock screen.
- To give the Home button back to Boox: **Apps → ≡ → App Management → App Info → Ink Home → Open by default → Clear default preferences**.
- Or just uninstall it. Home goes straight back to the stock screen.

## Rough edges

- The **Notes** tile sometimes opens the stock screen on whichever tab it was last showing instead of Notes. Roughly one time in four for me. Tap Notes in the sidebar when it happens.
- Quick notes are saved in the top level of Notes with names like `Quick note 28 Nov 13.44`.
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
