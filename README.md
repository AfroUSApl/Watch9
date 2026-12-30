# Watch9

An Android companion app for the "Watch 9" smartwatch. No account, no ads, no cloud.

**[Download the newest version](../../releases/latest)** · [What's new](CHANGELOG.md)

| Home | Health | Reminders | Faces |
|---|---|---|---|
| ![Home](docs/home.png) | ![Health](docs/health.png) | ![Reminders](docs/watch.png) | ![Faces](docs/faces.png) |

*Screenshots show sample data.*

## Why I made it

My daughter has a "Watch 9", and its official app, MActivePro, would not run on her old, rooted Galaxy S5. So I made this app for her watch. It turned out that other people have similar watches, so I share it here for free.

## 🆕 Latest version: 0.41

- 📱 **More apps:** **Settings → About the app** lists my other free apps, and installs or updates them if you want.
- ❓ **Help:** a page in Settings with answers to common problems, and buttons that open the right place. It works without internet.
- ✅ **Permissions and setup:** one page in Settings shows every permission, whether it's allowed, and why Watch9 needs it.
- 🎯 **Centre the dial:** if a dial in a picture doesn't line up with the analog hands, drag a cross to its middle and the app moves the picture into place. Thanks to [mrfg2](https://github.com/mrfg2), whose test showed the problem.
- 📊 **Optional usage stats** (asked once, off unless you tap Yes): app version, Android version and phone model, sent once after installing and once after each update. See [Privacy](#-privacy).
- 📮 **Send a report:** found a problem? **Settings → About the app → Send a report**. No account needed, and you can read it first. See [what's in it](#send-a-report).
- 💾 **Storage page:** see how much space the faces, the log and the rest take, with an explanation of each, and delete what you don't need.
- 🌍 **11 languages:** English, Español, Português (Brasil), Français, Deutsch, Italiano, Polski, Русский, Українська, Türkçe, العربية.
- 🎨 **Themes:** light, dark or the same as the phone, in six colours.
- 🗂️ **Backup:** settings and faces in one file, to move to another phone.

📜 **All changes:** see the [changelog](CHANGELOG.md) or the [Releases](../../releases) page. Inside the app: **Settings → About the app → What's new**.

## Which watch
Made for the "Watch 9" with firmware `NJY-N4Q-1.1.7` and a 240 × 294 screen. Many different watches are sold under similar names, so check the firmware in the watch's About screen first. Other watches of the same family may work too.

**Other watches, reported by users**

| Watch | Firmware | Screen | Phone | Confirmed working |
|---|---|---|---|---|
| "Watch Ultra" (Microwear Ultra 5 family) | `NJ-K4J-1.1.3`, UI `U3Y_1.0` | 320 × 384 | Android 15 | Pairing, time, find watch, notifications, weather, heart rate, steps, sleep, own-layout faces, moving faces, analog hands |

Does it work on yours? Tell us in an [issue](../../issues) or in the [XDA thread](https://xdaforums.com/t/app-10-watch9-open-source-mactivepro-alternative-with-watch-face-editor.4814958/), with the watch's name and firmware. Please don't post its hardware code or Bluetooth address.

## Install
1. Download `Watch9.apk` from [Releases](../../releases/latest) and open it. Allow your browser or file app to install apps if Android asks. Needs Android 10 or newer.
2. Close or uninstall the watch's original app, because the watch talks to one app at a time.
3. Open Watch9, allow **Nearby devices** (Location on Android 10 and 11) and choose your watch.
4. Open **Settings → Permissions and setup**. Allow **Reading notifications** for messages and calls on the watch, and **Running in the background** so the connection stays when the screen is off. Lines marked *optional* are only for extra features.
5. If Android calls notification access a *restricted setting*, try to turn it on once, then open **App info**, tap the three dots at the top and choose **Allow restricted settings**. If that option is missing, see [below](#allow-restricted-settings-is-missing).

The app checks for updates here on GitHub and installs them when you agree.

## What it does
- **Readings:** steps, distance, calories, heart rate, blood oxygen and sleep, with charts for a day or a week
- **Phone on the watch:** messages from the apps you choose, incoming calls, rejecting a call, weather
- **Alarms:** up to four
- **Reminders**, on their own page under Watch: sedentary, drinking water, medication, and female health with the menstrual period
- **Tools:** find watch, find phone, take a photo from the watch
- **Watch settings:** raise to wake, step goal, 12 or 24-hour clock, units, all-day heart rate
- **Watch faces:** see below
- **Help:** answers to common problems, without internet
- **More apps:** install or update my [other apps](#my-other-apps)
- **Permissions and setup:** every permission on one page, with the reason and a button to allow it
- **Storage:** see how much space the faces, the log and the rest take on the phone, and delete all downloaded faces with one button
- **Languages:** English, Español, Português (Brasil), Français, Deutsch, Italiano, Polski, Русский, Українська, Türkçe, العربية. The texts are plain files in [app/src/main/assets/lang](app/src/main/assets/lang), and corrections are welcome
- **Theme:** light, dark or the same as the phone, in six colours
- **Backup:** settings and faces in one file, to move to another phone
- **Log:** see what the app and the watch say to each other, then copy, share or save it
- **Send a report:** tell the developer about a problem, without an account. See [below](#send-a-report)
- **Usage stats, only if you agree:** the app asks once. See [below](#-privacy)

Readings from this watch are estimates, not medical measurements. Don't rely on it alone for important medicine.

## Watch faces

| Download | Your own layout | Analog hands |
|---|---|---|
| ![Download faces](docs/download.png) | ![Own layout](docs/layout.png) | ![Analog hands](docs/analog.png) |

- **From a photo, GIF or video.** Drag and pinch to fit it. Faces can move.
- **My own layout.** Put live time, date, steps, battery, heart rate, calories, distance, seconds, weather and temperature anywhere on the picture.
- **Analog hands** in three styles, with your own colours and dial marks. **Centre the dial** lines a picture's dial up with them.
- **`.bin` files.** Faces made for this watch are sent as they are. From Wearfit faces, the app takes the picture or animation and you add the live parts.
- **Download faces from GitHub.** Shows the [`Faces`](Faces) folder of this page, and 1,000 Wearfit faces from [fbiego's collection](https://github.com/fbiego/watch-face-wearfit), which are read from there and not copied here.

- **Sent faces.** The app keeps every face it sends, with its settings, to send again or edit. The watch itself cannot give a face back.

### Add a face to this page
Upload a `.bin` file to the [`Faces`](Faces) folder. The file name becomes the title, and the app draws the picture from the file, so no screenshot is needed. Please add only faces that you made or are allowed to share.

## Tested on the real watch

| Works | Not confirmed yet |
|---|---|
| Connection and time | Analog hands (confirmed on the "Watch Ultra" above) |
| Find watch | Medication and menstrual period reminders |
| Test message | Watch camera, weather on a face |
| Photo faces, both clock places and clock colours | Raise to wake hours |
| Moving faces | Seconds, heart rate and calories on a face |
| Own layout with time, date, steps, distance and battery | Rejecting a real call |

Everything has also been run on a virtual phone with Android 13.

**Known limits**
- Faces of the newest kind can show coloured noise on firmware 1.1.7. The app warns before sending one.
- The watch turns analog hands around the middle of the screen, so they don't fit faces with a small clock at the side. If the main dial is a little off, use **Centre the dial** in the editor, under **Analog clock hands**.
- The app never changes the watch's firmware. This is on purpose, because a bad update could break the watch.

## 🔒 Privacy
Watch9 has no ads, no accounts and no tracking. Readings, reminders and faces stay on your phone and watch. Only these ever use the internet:

| What | When | What's sent |
|---|---|---|
| Update check | Automatically, to GitHub. You can turn it off | Nothing about you, it only downloads a small file, and the new version if you agree |
| Faces from GitHub | Only when you open that page | Nothing about you, it only downloads the faces |
| Weather | Only if you choose a town, to [open-meteo.com](https://open-meteo.com) | The town name you search for, then its rough position |
| 📊 Usage stats | Only if you tap **Yes, count me**, asked once on the Home page | App version, Android version and phone model, once after installing and once after each update, through Google Forms |
| 📮 Report | Only when you press **Send** in [Send a report](#send-a-report) | The app's log with personal things taken out, and what you write, through Google Forms |

The usage stats question reads: *"Help count Watch9 users? Sends the app version, Android version and phone model through Google Forms, once after installing and once after each update. No name, no ID, no location, no health readings."* The whole line looks like this: `update, 0.37, Android 13, samsung SM-N9860`. The form also records the time when it arrives. Change your answer any time in **Settings → About the app → Count me in usage stats**.

**Settings → Permissions and setup** lists every permission and what it is for. Watch9 never asks for your contacts, text messages, microphone or files.

The log stays on your phone unless you share or send it. The text of your messages and your cycle dates are kept out of the log. Look through a log before you share it: it does hold readings and the watch's Bluetooth messages.

## If something goes wrong
The app has these answers too, in **Settings → Help**.

- **The watch is not found:** close the original app, turn Bluetooth off and on, and keep the watch next to the phone.
- **Messages or calls don't reach the watch, or the connection drops:** open **Settings → Permissions and setup** and allow what is missing.
- **A face looks wrong:** hold the watch screen and pick another face.
- **A face will not send:** charge the watch to at least 30% and leave both devices alone until it is done.
- **An update hangs:** wait for **Try again** to appear.
- **Anything else:** [send a report](#send-a-report), open an [issue](../../issues), or ask in the [XDA thread](https://xdaforums.com/t/app-10-watch9-open-source-mactivepro-alternative-with-watch-face-editor.4814958/).

### "Allow restricted settings" is missing
Android 13 and newer can block notification access for apps that don't come from a store. The option in the ⋮ menu of **App info** appears only after Android has blocked you once, so try to turn the access on first. If the option is still missing, you can do it from a computer. Do this only on your own phone, or on one you look after.

1. Turn on **USB debugging** in the phone's Developer options and connect the phone to a computer with [adb](https://developer.android.com/tools/releases/platform-tools).
2. Run `adb devices` and accept the question on the phone.
3. Run these two commands. They normally print nothing:

```
adb shell cmd appops set com.afrousapl.watch9 ACCESS_RESTRICTED_SETTINGS allow
adb shell cmd notification allow_listener com.afrousapl.watch9/com.afrousapl.watch9.NoticeService
```

4. In Watch9, **Reading notifications** in **Permissions and setup** should now have a ✓. Turn USB debugging off again.

This changes only Watch9. It worked on a Galaxy S5 with Android 13 (LineageOS 20).

## Send a report
Go to **Settings → About the app → Send a report**. You can write what went wrong and tap **Read it first** to see the whole report. Nothing goes until you press **Send**, and you don't need an account.

| Included | Taken out |
|---|---|
| The app's log | Health readings, such as heart rate, steps and sleep |
| Phone model, Android version and app language | Text of messages, and names of apps and faces |
| The watch's firmware, battery level and features | Your town and its weather |
| What you write yourself, exactly as you typed it | The watch's Bluetooth address and hardware code |

Each report gets a number. If you also open an [issue](../../issues), mention it there so the two can be matched. Issues are public, reports are not.

## Extra: Watch9 EPROM Reader
A small separate app for the curious. You don't need it to use Watch9.

**[Download Watch9_EPROM_Reader.apk](https://github.com/AfroUSApl/Watch9/releases/download/v0.37-build38/Watch9_EPROM_Reader.apk)** (version 0.1, from the [v0.37 build 38](https://github.com/AfroUSApl/Watch9/releases/tag/v0.37-build38) release)

- Shows the watch's chip type, the versions of its firmware parts, and whether it keeps one or two copies of its firmware
- Only reads. It cannot change the watch, install firmware or copy the firmware out, and it has no internet permission
- Disconnect the watch in Watch9 before you use it

Tested on a "Watch 9" with firmware `NJY-N4Q-1.1.7`: it has one copy, so an interrupted firmware update could leave it unable to start. The code is in the [`reader`](https://github.com/AfroUSApl/Watch9/tree/reader) branch.

## For developers
Plain Java with no libraries, built by GitHub Actions. `./gradlew testDebugUnitTest assembleDebug` builds and tests it. Useful places to start:
- [`Proto.java`](app/src/main/java/com/afrousapl/watch9/Proto.java): the watch's Bluetooth messages
- [`NativeFace.java`](app/src/main/java/com/afrousapl/watch9/NativeFace.java) and [`NativeMaker.java`](app/src/main/java/com/afrousapl/watch9/NativeMaker.java): reading and building the watch's own face format
- [`FaceFile.java`](app/src/main/java/com/afrousapl/watch9/FaceFile.java): reading Wearfit faces

## My other apps
- [ChargeLog](https://github.com/AfroUSApl/ChargeLog): charging and battery monitor
- [Vacuum](https://github.com/AfroUSApl/Vacuum): remote for robot vacuums running Valetudo
- [Polperro 30L](https://github.com/AfroUSApl/Polperro30L): remote for the Polperro L30 dehumidifier

## Credits
- [Watchinese](https://github.com/The-Omid/Watchinese) (MIT) also documents the NJY / RuiYu protocol
- [watch-face-wearfit](https://github.com/fbiego/watch-face-wearfit) by Felix Biego (MIT)
- Weather data by [Open-Meteo](https://open-meteo.com)

## Licence
[MIT](LICENSE). It covers the code and the faces and pictures made for this app. It does not cover other faces in the Faces folder that were designed by the watch maker or other people; those belong to their designers.

Watch9 is an independent project, not connected with the maker of the watch or its app.
