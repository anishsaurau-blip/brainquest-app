# Brain Quest (Android app)

Daily learning quests for a child: 5 tasks a day (Maths, Science, Technology, Reading, Body & Heart),
stars, a 7-day record, writing about each task and a photo for each task. A parent code opens the
progress view and task editing. Data is saved online, so the parent sees progress from any phone.

- The app screen is `app/src/main/assets/index.html` (the same page as thekwire.com/brainquest.html).
- Every push to `main` builds `BrainQuest.apk` (Actions tab → latest run → Artifacts, or the `apk-builds` branch).
- To update the app on the phone: raise `VERSION_CODE` / `VERSION_NAME` in `gradle.properties`, push, install the new APK over the old one.
