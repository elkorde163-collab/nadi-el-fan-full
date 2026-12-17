# NADI EL FAN — Clean Rebuild

This branch is the isolated clean-rebuild workspace. The existing `main` and `firebase-rest-no-admin` branches are preserved and are not modified by this rebuild.

## Product direction

A premium Arabic-first social voice community app. The interface uses a refined dark-indigo base, warm champagne-gold accents, generous spacing, readable typography, clear touch targets, and complete RTL support. English is supported through a language switch.

## Rebuild principles

- Keep one source of truth for navigation and session state.
- Separate UI, domain logic, and data access.
- Use repository interfaces so screens do not call Firebase or Agora directly.
- Represent loading, empty, success, and error states explicitly; never leave an endless spinner.
- Request microphone permission only when the user deliberately starts or joins a voice action.
- Make microphone state visible and reversible; do not silently publish audio.
- Keep credentials and Agora certificates server-side. Never commit private keys, service-account files, or production tokens.
- Add unit tests for state transitions and UI tests for key navigation.
- Build and run on an Android emulator before producing a release APK.

## Main navigation

1. Discover — featured rooms, categories, search, and recommended rooms.
2. Live Rooms — room details, speaker seats, raise-hand requests, host controls, and in-room chat.
3. Messages — friends list, private chats, and group conversations.
4. Notifications — friend requests and room/social events.
5. Profile — public profile, avatar, bio, level, settings, and privacy controls.

## Core flows

- Sign in with Google through Firebase Authentication; restore an existing session.
- Create or join a public/private room.
- Join as listener; request speaker access; host approves or declines.
- Start/stop microphone with runtime permission and clear local state.
- Real-time voice through Agora with server-issued short-lived tokens.
- Room chat and friend-only direct messaging through Firestore.
- Profile editing and public ID display; never expose internal Firebase UIDs in the UI.
- Report/block controls and owner/admin moderation.
- Arabic/English language selection and dark/light appearance settings.

## Delivery stages

### Stage 1 — Foundation
Clean Compose app shell, theme, navigation, screen states, app manifest, and CI build.

### Stage 2 — Identity and profile
Firebase session restoration, Google sign-in, profile repository, profile loading/error/retry states.

### Stage 3 — Rooms and voice
Room repository, room list/detail, speaker seats, permission flow, Agora token integration, and voice-state tests.

### Stage 4 — Social and messaging
Friend requests, notifications, direct/group messages, and moderation.

### Stage 5 — Hardening
Emulator UI tests, crash/ANR review, accessibility checks, security/rules tests, signed release build.

## Acceptance criteria

- No screen remains in a loading state indefinitely.
- Every network-backed screen has loading, empty, retryable error, and success states.
- Back navigation and bottom navigation work consistently.
- No microphone capture starts without a deliberate user action and granted permission.
- The app launches cleanly on the configured Android emulator.
- Unit tests and Android UI smoke tests pass before release artifacts are published.

## Important limitation

A passing CI build is not proof that Google sign-in, Firestore rules, or real multi-device Agora audio work in production. Those flows require configured services and real-device verification.
