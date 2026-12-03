# Customizing

There are two levels. The first needs nothing but your finger. The second means changing a line of code and running the build script, which is less scary than it sounds.

## On the device

- **Hold the date and time** for personalize: app icons (1-bit, crisp on e-ink) or the original letters, and the size of everything. **Save** applies it, **Cancel** leaves things alone.
- **Volume keys**: in personalize, tap a slot (up or down, press or hold) and pick what it does. Out of the box they change the size in 10% steps from 70% to 150%. They only act on the home screen; other apps get normal volume.
- **Tap "favorites"**, then **edit**, to pick apps and their order. **Tap "reading"** for add, reorder and remove.

## In the code

Set up the build first ([building](building.md)), then change what you want and run `./build.sh install`.

One thing to know before you start: an APK you build yourself is signed with your own key, so it can't be installed on top of a release from this repo. Uninstall the release first, then do the unfreeze and Home button steps from the [install guide](install.md) once more.

### The tiles

They're near the top of `buildUi()` in [`HomeActivity.java`](../src/dev/inkhome/HomeActivity.java). A big tile is an icon, a title, a line of small print and what to do when tapped:

```java
primary(Glyph.Kind.BOOKS, "Library", "books and PDFs",
        () -> open(new Intent("com.onyx.action.LIBRARY"))),
```

To point a tile at some other app, launch it by package name:

```java
primary(Glyph.Kind.BOOK, "KOReader", "where I left off",
        () -> open(getPackageManager().getLaunchIntentForPackage("org.koreader.launcher"))),
```

The small tiles work the same way through `secondary(...)`.

### The title presets

`TITLES` at the top of [`PersonalizeActivity.java`](../src/dev/inkhome/PersonalizeActivity.java). Add, remove or reorder. Six or so fit on one row.

### Adding an icon to the picker

Icons live in [`Glyph.java`](../src/dev/inkhome/Glyph.java). Each one is a few lines drawn on a 24 by 24 grid. To add your own:

1. Add a name to the `Kind` enum.
2. Write a method that draws it, and add a `case` for it in `draw()`.
3. Add it to `MARKS` so the picker shows it.

A plain heart, for example:

```java
private void heart(Canvas c) {
    path.moveTo(12, 20);
    path.cubicTo(2, 13, 4, 4.5f, 12, 8.5f);
    path.cubicTo(20, 4.5f, 22, 13, 12, 20);
    path.close();
    c.drawPath(path, line);
}
```

Keep to lines rather than filled shapes and stay a couple of units inside the edges. Thin outlines are what look good on this screen.

### The app's name

`android:label="Ink Home"` in [`AndroidManifest.xml`](../AndroidManifest.xml). This is what the stock Apps tab and the Home button box call it.

### The app's icon

Two files:

- [`res/drawable/ic_launcher_foreground.xml`](../res/drawable/ic_launcher_foreground.xml) is the drawing, as a vector on a 108 unit canvas. Android crops the edges, so keep anything important inside the middle 66 units.
- [`res/values/colors.xml`](../res/values/colors.xml) is the background colour.

Any tool that exports Android vector drawables will do. So will editing the path by hand, it's four lines.

### The fonts

Drop the `.ttf` files in `assets/fonts/` and change the names in [`Fonts.java`](../src/dev/inkhome/Fonts.java). The layout was tuned for Literata and JetBrains Mono, so with other fonts expect to nudge a few sizes in `HomeActivity.java`.
