# FinChirp

Minimal two-person text chat for Android. One person creates a room and gets an 8-character code, the other enters it on their phone, and they can talk. Text only. Messages live on the server (Supabase); each phone keeps a small local cache and an outbox so nothing you type is lost on bad internet.

- Kotlin, Jetpack Compose, Material 3 (dark), no DI framework, no navigation library
- Supabase: anonymous auth, Postgres + Row Level Security, Realtime
- Room (local cache + outbox), WorkManager (retry after process death / reboot)

## Status: read this first

| Part | State |
|---|---|
| `supabase/migrations/0001_init.sql` | **Tested** against a real Postgres 16 with simulated users (see below) |
| Android app | **Written but never compiled.** The authoring sandbox had no access to Maven/Google repos. Expect to fix a few compile errors on first build, most likely in supabase-kt API names |
| Automated tests | One unit test (failure classification). Not run. No integration or UI tests |
| Push notifications | **Not implemented.** You only get messages while the app is open, or when you next open it |
| End-to-end encryption | **Not implemented.** The server (you, as project owner) can read messages |

### What the SQL tests covered
Room creation; one room per user; join with wrong, expired and reused codes; rate limit (10 wrong codes per 10 minutes); third person cannot join; non-member cannot read rooms, members or messages, or insert messages; cannot spoof `sender_id`; cannot set `created_at`; body length limit; duplicate message id is ignored (retry-safe); anonymous (not logged in) role cannot call the functions; leaving a room deletes it with its messages.

## Setup

### 1. Supabase (free tier)
1. Create a project at supabase.com.
2. Authentication > Providers > enable **Anonymous sign-ins**.
3. SQL editor: paste and run `supabase/migrations/0001_init.sql`.
4. Project Settings > API: copy the **Project URL** and the **anon public** key. Never put the `service_role` key in the app.

### 2. Android
1. Open this folder in Android Studio (JDK 17).
2. Copy `local.properties.example` to `local.properties` and fill in the URL and anon key.
3. Sync Gradle, fix whatever the compiler complains about, run on two devices (or one device + one emulator).
4. Phone A: enter a name, **Create a room**, share the code. Phone B: enter a name and the code, **Join with code**.

Versions in `gradle/libs.versions.toml` are conservative. Bump them in Android Studio if it offers newer stable ones.

## How it works

**Sending:** type, press send. The message is written to Room as `PENDING` immediately and shows with a `…`. The app tries to upload; on success it becomes `✓`. If the upload fails (no network, timeout, app killed), it stays `PENDING`, and WorkManager retries with exponential backoff (starting at 30s) once a network is available. The message id is generated on the phone and the insert ignores duplicates, so retries can never create duplicates.

**Receiving:** while the app is open, a Realtime subscription triggers a cursor-based pull. A pull also runs on app start, on network return, and right after subscribing. The cursor re-reads the last 2 minutes on every pull so a slow server transaction cannot cause a missed message.

**Failures:** if the server permanently refuses a message (for example the room was ended), it shows "Failed. Tap to retry".

**Pairing security:** codes are 8 characters from a 32-letter alphabet (~40 bits), single use, expire after 24h, and joining is rate limited per account. That is adequate for sharing a code with one person over a messaging app. It is not designed to withstand someone running many accounts against it. Two-member limit and membership are enforced in the database, not the app.

## Known limitations (deliberate or unavoidable)

- **Anonymous accounts.** There is no email or password. If you clear app data or reinstall, the identity is gone and that chat can't be recovered from the phone. The app tells you instead of silently creating a new account. Fix later: link an email or OAuth identity.
- **"End chat" ends it for both people** and deletes all messages on the server. Needs internet.
- **If the other person ends the chat**, you only find out next time the app opens or comes to the foreground.
- **No push notifications.** Adding FCM means a Firebase project plus a Supabase Edge Function; it's the natural next step.
- **Not end-to-end encrypted.** TLS protects transit and RLS protects against other users, not against whoever administers the Supabase project.
- **Last 500 messages** are shown; older ones remain in the local DB but there is no paging UI yet.
- Release builds have R8 minification off. Turn it on only after testing on a device.

## Layout

```
supabase/migrations/0001_init.sql      schema, RLS, create/join/leave functions
app/src/main/java/com/finchirp/app/
  data/Local.kt                        Room entity/DAO, small prefs
  data/Repo.kt                         Supabase calls, outbox flush, cursor pull
  MainViewModel.kt                     screen state, realtime, sync triggers
  SyncWorker.kt                        persistent retry
  ui/                                  theme + the four screens
```
