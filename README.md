# STUDY PLANNER

**Plan it. Lock in. Finish it.**

Created by **DIVYAM** · Customer Support: [rgoenka@gmail.com](mailto:rgoenka@gmail.com) · © 2026 STUDY PLANNER. All rights reserved.

STUDY PLANNER is an offline-first Android study planning and Focus Lock application built with Kotlin, Jetpack Compose (Material 3), and Room local storage, enhanced with Gemini AI features via Firebase AI Logic.

---

## How to Use

### 1. Make Your Profile (First Launch)
1. Tap **MAKE PROFILE** on the welcome screen.
2. Optionally upload a Display Picture (**DP**) using the zero-permission Android Photo Picker.
3. Enter your **Full Name**, **Phone Number**, **Gmail**, and **Country**.
4. Tap **Save Profile** to store your profile locally on the device and unlock all features immediately.

### 2. Persistent Authorised Session & Logout
- Once your profile is created, you stay **logged in permanently** across app restarts and navigation.
- You cannot log out while an active **Focus Lock** session is running.
- To log out, go to **Settings → Authorised Session → Logout (Authorised User Only)** and verify your identity using your registered **Gmail** or **Phone Number**.
- After logging out, your subjects, topics, planner slots, and session history remain safely saved on your device. You can log back in using your registered **Gmail** or **Phone Number**, or tap **MAKE NEW PROFILE**.

### 3. Home Dashboard
- View your profile avatar, name, country, study streak, weekly study minutes, completed topics, and today's planned slots.
- When you have at least one topic, open the **Focus Timer** directly from Home.

### 4. Topics (Unlocks the Timer)
- Add study topics directly with notes and estimated durations, paste a syllabus list, or upload a TXT/PDF/DOCX file to extract topics with AI.
- The **Focus Timer** stays locked until at least one topic is added; as soon as a topic exists, the **Focus Timer Enabled** card and **Start Timer** buttons unlock immediately.

### 5. Day & Hour Planner
- Schedule study slots by date and time window (`startMinute` to `endMinute`) linked to any topic.
- Enable reminders to receive notifications when a scheduled study block begins, or start Focus Lock directly from a slot.

### 6. Focus Timer & Screen-Off Lockout
- Once at least one topic exists, pick your topic and duration (`5–240` minutes) and tap **Start Timer & Lock Screen**.
- Immediately switches to a pitch-black **Screen-Off Lockout** display, hides system navigation/status bars, blocks Back navigation, tracks app-leave events, and automatically requests Android **Screen Pinning** (`startLockTask`) so the phone stays locked on the study timer.
- Plays a completion alarm when time finishes so you can log what you covered and mark the topic complete.
- **Emergency Exit**: Leaving a session early requires solving 3 puzzle questions generated from your covered material (with offline fallback questions if disconnected).

### 7. History & Analytics
- Review past completed and early-exited sessions, focus streaks, 7-day study minutes, and app-leave counts.
- Run a **Deep Study Coaching** diagnostic for an AI coaching breakdown based on your real session logs.

### 8. AI Helpline & Study Chatbot
Available from the floating helpline button once your profile is active, offering four modes:
- **Helpline & Study**: App guidance and study Q&A.
- **Deep Thinking**: Extended reasoning for complex study problems.
- **Web Grounded**: Search-grounded answers with source links.
- **Live Voice**: Real-time voice conversation (requires microphone permission).

### 9. Settings, Backup & Legal
- Update your profile details, DP, default timer duration, alarm sound toggle, and Light/Dark/System theme.
- Export all local study records as a **JSON backup** (`study_planner_backup.json`).
- View **Terms of Use**, **Privacy Policy**, or email support (`rgoenka@gmail.com`).
- **Delete All Data & Reset Profile** permanently wipes all local tables and your saved DP after authorised verification.

---

## Tech Stack & Architecture

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3, Navigation Compose
- **Architecture**: MVVM (`StudyViewModel`) + Repository (`StudyRepository`)
- **Local Storage**: Room (`StudyDatabase`, `StudyDao`) with SQLite persistence (`study_planner_local.db`)
- **AI & Security**: Firebase AI Logic (`Firebase.ai`) + Firebase App Check
- **Media**: Android Photo Picker (`ActivityResultContracts.PickVisualMedia`) saving scaled local avatars (`ProfilePhotoHelper`)

---

## Permissions

- `INTERNET`: Required for AI Helpline, syllabus extraction, puzzle generation, and deep diagnostics.
- `WAKE_LOCK`: Keeps the screen awake during Focus Lock sessions.
- `VIBRATE`: Completion alarm haptic feedback.
- `POST_NOTIFICATIONS` *(runtime, optional)*: Study slot reminders and session completion alerts.
- `RECORD_AUDIO` *(runtime, optional)*: Live Voice assistant in the Helpline sheet.
- No broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`) are requested.

---

## Build & Test

- **Debug APK**:
  ```bash
  ./gradlew :app:assembleDebug
  ```
- **Unit Tests**:
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
