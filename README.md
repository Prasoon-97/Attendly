# Attendly

An Android app for tracking attendance at any recurring activity, such as swimming, gym or music class. It has a dark liquid-glass design.
Kotlin + Jetpack Compose · Android 8.0+ · no internet, no account. Everything stays on the phone.

## Get the APK

**Option A: Android Studio (easiest)**
1. Install Android Studio (Ladybug or newer).
2. *File → Open*, then pick this `Attendly` folder. Wait for Gradle sync to finish.
3. Plug in your phone with USB debugging on, then press ▶ Run.
   Or use *Build → Build App Bundle(s) / APK(s) → Build APK(s)*. The APK appears in `app/build/outputs/apk/`.

**Option B: GitHub (no Android Studio needed)**
1. Create a GitHub repository and push this folder to it.
2. The **Build APK** workflow (in `.github/workflows`) runs automatically.
3. Open *Actions → Build APK → latest run → Artifacts* and download **Attendly-apk**. Unzip it and install the APK on your phone. Allow "install unknown apps" if Android asks.

**Option C: command line** (with the Android SDK installed): `./gradlew assembleRelease`

## Features

| Where | What |
|---|---|
| Home | Glass cards for each event, with this-month and total counts plus a 14-day strip. Use **Create event** for a new one. The ⋮ menu has **Edit** and **Delete**. |
| Delete | A pop-up asks you to confirm: **Cancel** or **Delete**. |
| Calendar | Shows the real calendar from Jan 2026 to Dec 2036, with the year and month at the top. Swipe between months, use the chevrons, or tap the month name to open the scroll-wheel month/year picker. |
| Tap a date | Marks it with a blue liquid-glass highlight. |
| Double-tap | On a date with no note, it opens the note editor. On a date with a note, it opens or closes the chat bubble. A red dot marks dates that have a note. Tap the bubble to edit the note. |
| Tap & hold | Opens options: *Remove marking* / *Remove note* (or *Mark* / *Add note*). |
| Under calendar | Shows the attended count for the month, chips for each attended date, and the year total. |
| Create report | Pick a From/To month range (presets available) to make an A4 PDF with a summary, a mini calendar for each month and a table of dates and notes. Then **Download** (to Download/Attendly), **Share** or **Open**. |
| Docs | Add photos from the gallery or camera, or any file. Files are kept privately in the app's storage on the phone. Tap to view (images open in a zoomable viewer). Tap & hold for **Save / Share / Delete / Cancel**. |

## Where data lives
- Attendance and notes: `files/attendly.json` inside the app's private storage
- Docs: `files/docs/<event-id>/`
- Uninstalling the app deletes this data. Android's own device backup may keep a copy of it.

## Project map
```
app/src/main/java/com/attendly/app/
  MainActivity.kt          navigation + app shell
  data/                    models + JSON repository
  ui/glass/                liquid-glass design system, wheel picker
  ui/home/                 events list, create/edit, 2-step delete
  ui/event/                calendar, note bubble, report dialogs
  ui/docs/                 docs grid, image viewer
  report/PdfReport.kt      PDF generation (android.graphics.pdf)
  util/FileUtils.kt        import/export/share helpers, thumbnails
```
