## 0.41 (code 41)
- New: Settings, About the app, More apps. My other free apps, ChargeLog, Vacuum and Polperro 30L, with a button to install, update or open them. Android always asks you before it installs one

## 0.40 (code 40)
- New: Settings, Help. Answers to common problems, such as a watch that is not found, messages that do not arrive or a face that does not send, with buttons that open the right page. It works without internet
- It also shows what to do when "Allow restricted settings" is missing, with two commands to copy for a computer

## 0.39 (code 39)
- New: Settings, Permissions and setup. One page with every permission Watch9 uses, why it needs it, and whether it is allowed. A button next to each missing one takes you to the right place
- It also explains what to do when Android blocks notification access as a restricted setting
- Allowing Watch9 to run in the background now takes one tap

## 0.38 (code 38)
- New: Centre the dial, in the watch face editor under Analog clock hands. Drag a cross to the middle of the dial in the picture, and the app moves the picture so the hands sit right on it
- Thanks to mrfg2 on GitHub, whose test on a Watch Ultra showed that some dials did not line up with the hands

## 0.37 (code 37)
- New: the app asks once if it may count you. With a yes it sends the app version, Android version and phone model, once after installing and once after each update. No name, no ID, no location, no health readings
- With a no, nothing is sent and it does not ask again. You can change it in Settings, About the app

## 0.36 (code 36)
- Storage: the log has its own line, so you can see how much space it takes
- Send a report: repeated lines are joined, so more history fits, and the day's forecast is taken out

## 0.35 (code 35)
- Send a report: if the form refuses a long report, a shorter one is sent, and the phone and watch details always stay in it
- If it still fails, the app now shows the real reason

## 0.34 (code 34)
- New: Send a report, in Settings, About the app. It sends the log to the developer without an account. Health readings, messages, names, your town and the watch's address are taken out, and you can read the report before it goes

## 0.33 (code 33)
- Storage: every line now explains what it is and whether it is safe to delete

## 0.32 (code 32)
- New: Storage, in Settings. Shows how much space the downloaded faces, your other faces, the sent faces and temporary files take on the phone
- Buttons to delete all downloaded faces, all faces in the app, the sent faces or the temporary files. Faces on the watch stay there

## 0.31 (code 31)
- New languages: Spanish, Portuguese (Brazil), Italian, Ukrainian and Turkish. That makes eleven

## 0.30 (code 30)
- New: Language, in Settings. English, Russian, Polish, German, French and Arabic (right to left), or the same as the phone
- Faces with your own layout use the chosen language for the days and small words, such as STEPS
- The translations are plain text files in app/src/main/assets/lang. Corrections are welcome

## 0.29 (code 29)
- Watch face editor: the colour of the date, steps and other text is now right below the colours of the hands. It was at the very bottom and easy to miss

## 0.28 (code 28)
- New: Theme. Follow the phone, or always light or dark, with six colours: green, blue, purple, pink, orange and graphite
- New: Backup. Settings, the faces in the app and the sent faces in one file for another phone. Period dates only if you ask for them
- Settings are sorted into pages, and a card at the top shows what needs fixing, such as notification access that is off

## 0.27 (code 27)
- Watch settings have their own page, opened from Watch
- About the watch opens in a window, with the hardware code to copy

## 0.26 (code 26)
- Reminders have their own page, opened from Watch: sedentary, drinking water, medication, and female health with the menstrual period

## 0.25 (code 25)
- Large faces on slow phones: the app now waits as long as the phone really needs. A Galaxy S5 sends about 8 packets a second, a Note 20 Ultra about 40
- Late answers about an earlier face can no longer end the next one, and the wait at the end always has a limit
- Connecting: fixed a case where setup hung for 35 seconds, several times in a row

## 0.24 (code 24)
- Sending a face is steadier on slower phones: a faster Bluetooth link, the phone stays awake, lost packets are sent again the way the watch expects, and the app starts again by itself if the watch stops waiting
- If only the last answer from the watch is missing, the app says that the face may be there already and keeps it in Sent faces

## 0.23 (code 23)
- New: Sent faces. Every face that reaches the watch is kept with all its settings, so you can send it again or edit it. Back up all of them to one file, and restore them on another phone

## 0.22 (code 22)
- Analog hands rebuilt the way this watch draws them. The hands of 0.18 to 0.21 would not have worked
- New for My own layout: live weather picture and temperature
- Fixed: a medicine reminder set once or twice a day also rang at midnight. The app corrects it when the watch connects
- Fixed: the names of the moving speeds were the wrong way round

## 0.21 (code 21)
- About the watch now shows the hardware code, with a Copy button

## 0.20 (code 20)
- New: medicine reminder, up to 3 times a day on the days you choose
- New: cycle reminder. The dates stay on the phone and the watch, and are kept out of the log
- New: watch camera. Press the camera button on the watch to take a photo with the phone
- Raise to wake can now work only between certain hours

## 0.19 (code 19)
- Fixed: an update could hang on "Installing" until the app was closed. Watch9 now follows the install itself, clears stuck ones and offers Try again
- Updates need one tap less where Android allows it

## 0.18 (code 18)
- New, please test: analog clock hands on any picture, with their own colours, three styles, an optional second hand and dial marks (lines or numbers)

## 0.17 (code 17)
- New: 1,000 more faces to download, from fbiego's public collection. Choose a collection at the top of Download faces from GitHub

## 0.16 (code 16)
- New: Download faces from GitHub. The app shows every .bin file in the Faces folder with its picture and a Download button

## 0.15 (code 15)
- Fixed: faces with My own layout showed coloured noise on the watch. Their pictures are now stored the way this watch understands
- A warning before sending a downloaded face of the newest kind, which this watch may not show properly

## 0.14 (code 14)
- My own layout: heart rate, calories, distance and seconds, besides time, date, steps and battery
- Smoother moving faces with My own layout: up to 12 pictures, and a speed setting
- The ready-made moving faces are smoother (delete the old ones and add them again)
- Opens every kind of face made for this watch seen so far, also those without a fixed background, with better previews

## 0.13 (code 13)
- My own layout (new, still being tested): drag the time, date, steps and battery to any place on your picture, also on moving ones
- Three sizes for the time, and every part can be switched off
- Opens more faces made for this watch: with clock hands, steps and battery

## 0.12 (code 12)
- Opens complete faces made for this watch (.bin files downloaded for it), with their own clock and smooth animation
- They are checked from start to end, shown moving in the preview, and sent to the watch unchanged

## 0.11 (code 11)
- Make a moving face from your own GIF or video: choose which part to use, the watch gets 5 pictures of it
- Six ready-made moving faces: Snowy cottage, Christmas tree, Hearts, Fireworks, Under the sea and Butterfly
- Moving faces are confirmed working on the watch

## 0.10 (code 10)
- Moving faces: animated Wearfit faces can now move on the watch too (new, still being tested). Up to 5 pictures, shown moving in the preview
- Steadier sending of large faces

## 0.9 (code 9)
- Analog Wearfit faces open too. The preview sketches the hands, the watch adds its own digital clock
- A ":" painted into the background is removed, so it is not left over next to the watch's clock
- Battery and sleep look right in previews

## 0.8 (code 8)
- Opens many more Wearfit faces: with weather, steps, heart rate, battery, month and AM/PM, and faces built from several pieces
- Previews show those parts with sample values
- The clock preview at Top right now matches the real watch
- If a face file is still refused, the log says why

## 0.7 (code 7)
- Watch faces: the preview now shows the clock and date about where the watch really puts them
- Clock positions have their real names: Top right and Bottom left. No clock appears only if the watch supports it
- New button: Flip picture left to right, to move the picture out from under the clock

## 0.6 (code 6)
- Update window: shows the download progress, the file check and the install, with Cancel and Try again
- Fixed: Check for updates did nothing if the app was already checking by itself
- Clear messages when something goes wrong, instead of small notes at the bottom
- "What's new" after each update
- Moving (animated) Wearfit faces now open, and you can choose which of their pictures to use

## 0.5 (code 5)
- New Faces tab: keeps your watch faces and shows how they look
- Opens Wearfit .bin faces, takes the picture out and sends it as a photo face
- Files the app does not recognise are refused, to protect the watch

## 0.4 (code 4)
- New look: menu buttons with icons, rounder cards and buttons, a step ring
- New app icon: the pink and gold watch
- More graphs: steps by hour on Home, and a 7-day view for steps, heart rate, blood oxygen and sleep
- Photo watch faces (new, still being tested)

## 0.3 (code 3)
- New layout with four tabs: Home, Health, Watch and Settings
- Weather on the watch for a town you choose
- Daily charts for steps, heart rate, blood oxygen and sleep, kept on the phone
- Alarms, sit and drink reminders, raise to wake, step goal, 12/24-hour clock and units
- Reject a phone call from the watch (optional)

## 0.2 (code 2)
- Log reader: filter, search, copy, share or save. The log now survives restarts and records crashes
- Updates inside the app: checks GitHub, downloads and installs the new version
- Reconnects to the watch after the app updates

## 0.1 (code 1)
- First test version
