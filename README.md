# NADI EL FAN (نادي الفن)

A bilingual (Arabic RTL & English LTR) luxury social voice platform built with **Kotlin + Jetpack Compose**, **Firebase Authentication (Google Sign-In)**, **Cloud Firestore**, and **Agora RTC Voice SDK** (with a local hardware audio capture fallback when Agora credentials are omitted), alongside a **Node.js + TypeScript** backend service in `/backend`.

## Implemented Features
- **Authentication**: Google Sign-In via Jetpack `CredentialManager` with persistent session restoration and zero anonymous/placeholder auth.
- **Home & Discover**: Live featured voice room hero card, popular & recommended rooms, category filters, searchable directory by username or unique Public ID (`NFxxxxxx`), and live leaderboard.
- **Real-Time Voice Rooms**: Create public/private or passcode-protected rooms (`2–12` seats), host/admin moderation (approve speaker requests, mute/remove speakers, assign admins, ban users, edit title/announcement/privacy), live speaker seats with speaking indicators, audio routing (speaker/earpiece), live room chat, and animated gift bursts.
- **Friends & Social Graph**: Unique Public IDs, send/accept/decline/cancel friend requests, follow/unfollow, block/unblock, report users/rooms, and profile customization (`PickVisualMedia` avatar picker, bio, age, visibility).
- **Private & Group Messaging**: Real-time 1:1 chats (friends-only, blocked-aware) and multi-member group chats supporting text, photo attachments (`PickVisualMedia`), voice notes (`VoiceRecorderManager`), read receipts, and message deletion.
- **Test Wallet & Virtual Gifts**: `12,500` test coins starting balance, animated virtual gift catalog, transaction history, and clear test-mode notice for top-ups.
- **Localization & Theme**: Instant **Arabic (RTL)** / **English (LTR)** toggle, Dark Luxury & Light Champagne themes persisted via DataStore and synced to Firestore.

## Configuration & Secrets
In Google AI Studio's **Secrets panel** (mapped to `BuildConfig` via `.env.example` / Secrets Gradle Plugin), configure the backend's Render environment separately with `FIREBASE_PROJECT_ID`, `FIRESTORE_DATABASE_ID`, `FIREBASE_WEB_API_KEY`, `AGORA_APP_ID`, and `AGORA_APP_CERTIFICATE`. The backend must use the same Firestore database ID configured in `app/src/main/res/values/firebase_applet_config.xml`.
- `AGORA_APP_ID` *(Optional for local preview; required for multi-device Agora RTC audio channels)*: Your Agora Project App ID from [console.agora.io](https://console.agora.io).
- `AGORA_TOKEN_SERVER_URL` *(Optional)*: Base URL of the deployed `/backend` service for production Agora token generation.

> **Security Notice**: Any client-side secret compiled into `BuildConfig` can potentially be extracted from an APK. Keep `AGORA_APP_CERTIFICATE` strictly on the server (`/backend/.env`) and never place it in the Android app.

## External / Paid Services Note
- **Firebase**: Firestore & Authentication provisioned in project `gen-lang-client-0008267057` (`ai-studio-android-nadielfa-c3248476-24be-486c-b534-6fdf48efe20b`). Deploying Cloud Functions or Cloud Run requires a Firebase Blaze plan if exceeding free quotas.
- **Agora RTC**: Free monthly voice minutes tier available; production scaling requires an Agora account and project App ID / App Certificate.

## Backend Quickstart (`/backend`)
```bash
cd backend
cp .env.example .env
npm install
npm run dev
```
