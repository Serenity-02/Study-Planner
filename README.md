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
- Check your on-device ML **Focus Completion Prediction** and recommended duration, or launch a study session directly.

### 4. Subjects & Topics
- Add subjects with custom color tags and create study topics with notes and estimated durations.
- Paste syllabus text or pick a document to automatically extract structured topic drafts using AI, then review and save selected topics.

### 5. Day & Hour Planner
- Schedule study slots by date and time window (`startMinute` to `endMinute`) linked to any topic.
- Enable reminders to receive notifications when a scheduled study block begins, or start Focus Lock directly from a slot.

### 6. Focus Lock & Emergency Exit Puzzles
- Start a timed **Focus Lock** session (`5–240` minutes) for any topic.
- Keeps your screen awake during study, supports Android **Screen Pinning** (`startLockTask`), records quick study notes, and tracks app-leave events.
- Plays a completion alarm when time finishes so you can log what you covered and mark the topic complete.
- **Emergency Exit**: Leaving a session early requires solving puzzle questions generated from your covered material (with offline fallback questions if disconnected).

### 7. History, Analytics & On-Device ML
- Review past completed and early-exited sessions, focus streaks, and distraction counts.
- Uses an on-device **Logistic Regression** model (`FocusLogisticRegression`) updated via online SGD after sessions to estimate completion probability and recommend session lengths.
- Run a **Deep Study Diagnostic** for an AI coaching breakdown based on your real metrics.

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
- **On-Device ML**: Custom `FocusLogisticRegression` trained incrementally on device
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
