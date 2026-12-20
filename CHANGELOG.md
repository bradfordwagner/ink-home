# Changelog

## 1.4.0

- Apps are a grid of tiles: icon on top, name underneath. Three across on the
  Palma, five on the 10" tablets.
- Icons are drawn pure black on white, one bit per pixel at the exact size shown.
  Apps' monochrome (themed) icons are used when they have one; otherwise the
  icon is thresholded. "letters" on the personalize screen brings back the old look.
- "edit" above the grid opens a favorites editor. Tap apps to tick them; the
  number on each tick is its place on the home screen. "reorder" shows just the
  favorites: tap one, tap another, they swap. Nothing changes until Done.
- Reading row above the apps: shortcuts straight to a book. "add" takes a
  Kindle book (paste its Amazon link) or a file on the device (EPUB, PDF, TXT,
  picked once; access survives reboots). Hold one to rename, remove or move it
  to the front.
- Covers on the reading row, prepared for e-ink: greyscale, contrast stretched,
  dithered to the panel's 16 grey levels at the exact size shown. Kindle covers
  and titles are fetched once by ASIN and kept on the device; EPUB covers and
  titles come out of the file, PDFs show their first page. Needs the INTERNET
  permission, used only for that one Kindle fetch.
- Leave the title blank and the real one fills in. A title you type or rename
  is never overwritten.
- Reading progress on file shortcuts, from Boox's library database when the
  firmware shares it. Kindle doesn't share its position, so Kindle tiles have none.
- Registers as a home app, so it can be picked under Settings > Default apps >
  Desktop on firmware that allows it (Palma 3). The Home-button router stays for
  older firmware that doesn't.
- Files, Library and Settings are one row at the end, below the apps. Reading
  and favorites come first; scroll down for the rest. Notes, Quick note,
  Boox home and the year bar are gone.
- Volume keys are yours to set, on the home screen: a press and a double
  press for each key (the Palma's keys report press and release together,
  so a hold can't be detected). Choose from front light on/off, Boox's brightness panel, bigger,
  smaller, clean refresh, open the book you last opened, open any app, find, scroll
  down or up, plain volume, or nothing. Out of the box up and down still make
  everything bigger and smaller (70% to 150%); the size sticks, and personalize
  has − and + too. Inside other apps the keys stay volume.
- Reorder the reading row: "reorder" above the books, tap one, tap another,
  they swap; "done" to finish. Saved as you go.
- The black status line at the bottom is gone, with the name, Wi-Fi mark and
  uptime. Battery sits under the time. Hold the date and time to personalize.
- Personalize is down to how things look: app icons or letters, and size.
- "find" above the apps: type to filter every app as you go. Matching is
  fuzzy: the letters just have to appear in order, so "kdl" finds Kindle.
  The best match is framed, and Enter opens it. While finding, the reading
  row steps aside so the results sit above the keyboard.
- Section options are tucked away: tap "reading" for add, reorder and remove, tap
  "favorites" for find, edit and all apps. Tap the title again, or press
  Home, to tuck them away.
- The header sits at the very top when the status bar is hidden: the home
  screen now draws edge to edge and only makes room for bars that are showing.
  On the Palma there's less space above it, and a slightly smaller day name.
- Clean refresh: coming back home from another app flashes the screen black
  for a moment, which clears e-ink ghosting. On by default; switch it off in
  personalize.
- Front light on/off drives the light through the Boox firmware's own light
  controller, the way Boox's SDK does. Newer Android (the Palma 3) hides that
  controller from apps, so builds bundle HiddenApiBypass (LSPosed,
  Apache-2.0) to reach it. The first press asks you to let Ink Home modify
  system settings. If the light still won't switch, a report shows what the
  firmware answered, with a button for Boox's brightness panel.
- The time no longer gets cut off when it gets longer (9:59 AM to 10:12 AM):
  it now has all the room right of the day name.
- A thin sun beside the battery while the front light is on; nothing when it's
  off. Checked when you come home and after the light key.
- The home screen fills the screen and never scrolls. Reading and favorites
  share the height in whole rows: each starts with one, and spare rows go to
  whichever has more left over. Rows stretch a little to use up what's left,
  so there's no gap between the sections. What doesn't fit goes on further pages: swipe
  sideways in that section, or tap its page dots. Home goes back to page one.
- Drag the line between reading and favorites to give either one more rows.
  It snaps to whole rows and is remembered; double-tap it to share
  automatically again.
- Files, Library and Settings are a slim bar along the bottom.
- Ink Home hides the status bar itself, so the space Android kept for it is
  used. Swipe down from the top to see it.
- The "scroll down/up" volume key actions are now "next/previous page".
- Home when locked: when the screen turns off, Ink Home comes to the front,
  so waking the device starts on the home screen. On by default; switch it
  off in personalize.
- Audio, at the end of the bottom bar: a box with a row per kind of sound
  (media, notifications, alarms, system; ringtone and calls on devices that
  can call). One box per volume step: tap or slide along a row to set it, tap the
  icon to mute and again to restore.
- New volume key action: invert colours, which flips Android's colour
  inversion for the whole device. Needs a one-time permission granted from a
  computer (`adb shell pm grant dev.inkhome android.permission.WRITE_SECURE_SETTINGS`);
  without it, pressing the key opens Android's colour inversion screen,
  one switch from there.
- Find has an "Update apps" line at the top that opens the Play Store's
  Manage apps screen, with how many updates are waiting. The count comes from
  the Play Store's own notification, so it needs notification access ("show
  count" asks for it) and is blank when Play doesn't post one.
- Builds no longer publish a release on every push; run the workflow by hand.

## 1.2.0

- Favorites. Hold an app and choose Add to favorites; once anything is pinned the
  home screen lists only your pins. "all apps ›" above the list shows everything
  (pinned apps in bold), and pressing Home goes back to favorites.
- Holding an app now opens a small menu (favorites, App info) instead of jumping
  straight to App info.

## 1.1.0

- Fits phone-sized panels like the Palma 3 (824 x 1648). Below 600dp wide the home
  screen switches to smaller type, tighter margins and two app columns; the status
  line ellipsizes a long name instead of pushing the battery off the edge.
- Personalize screen scrolls, so it works on short panels and with the keyboard up.
  The title chips slide sideways when they don't fit.
- The 10" layout is unchanged.

## 1.0.0

First public release.

- Home screen: date and time, Notes / Library / Quick note, Files / Settings / Boox home, app list, year bar, status line.
- Takes over the Home button on firmware 4.2 without root.
- Quick note opens a blank page instead of the last used template.
- Personalize screen for name, title and one of twelve icons. Hold the status line to open it.
- App icon.

Tested on a Go 10.3 (Gen II) Lumi, firmware 4.2.
