# Watch9

A small Android companion app for the "Watch 9" smartwatch (firmware `NJY-N4Q`). No account, no ads, no cloud. The internet is used only for app updates and faces (GitHub) and, if you choose a town, weather (open-meteo.com).

**Test version:** connect and reconnect, time sync, battery, today's readings, phone notifications, call alerts and reject, weather, daily charts, alarms, reminders, find watch, find phone, log reader, updates inside the app.

Watch faces are sent as pictures only. The watch draws its own clock, top right or bottom left. Not included on purpose: firmware writes.

## Faces
Put `.bin` face files in the [`Faces`](Faces) folder. The app lists them under Faces, Download faces from GitHub, draws the picture from the file itself and uses the file name as the title. Uploading a face does not make a new app version.

The same screen also browses the Wearfit faces in [fbiego/watch-face-wearfit](https://github.com/fbiego/watch-face-wearfit) (MIT). They are read from there, not copied here.

## Install
Download `Watch9.apk` from [Releases](../../releases/latest). Needs Android 10 or newer.

## Credits
Written from scratch. The NJY / RuiYu protocol is also documented by [Watchinese](https://github.com/The-Omid/Watchinese) (MIT).
