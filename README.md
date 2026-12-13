# FinChirp

Minimal two-person text chat for Android. One person creates a room and gets an 8-character code, the other enters it on their phone, and they can talk. Text only. Messages live on the server (Supabase); each phone keeps a small local cache and an outbox so nothing you type is lost on bad internet.

- Kotlin, Jetpack Compose, Material 3 (dark), no DI framework, no navigation library
- Supabase: anonymous auth, Postgres + Row Level Security, Realtime
- Room (local cache + outbox), WorkManager (retry after process death / reboot)

## Status: read this first

| Part | State |
|---|---|
| `supabase/migrations/0001_init.sql`, `0002_push_tokens.sql` | **Tested** against a real Postgres 16 with simulated users (see below) |
| `supabase/functions/notify` (push sender) | Logic **tested under Node with a mocked Firebase and Supabase** (9 tests). **Never deployed or run against real Firebase.** The Deno entrypoint `index.ts` was not executed |
| Android app | **Written but never compiled.** The authoring sandbox had no access to Maven/Google repos. Expect to fix a few compile errors on first build, most likely in supabase-kt API names |
| Automated tests | One unit test (failure classification). Not run. No integration or UI tests |
| Push notifications (Android side) | Written, **never compiled or run on a device.** Optional: the app works without Firebase configured |
| End-to-end encryption | **Not implemented.** The server (you, as project owner) can read messages |

### What the SQL tests covered
Push tokens: clients cannot read or write the table; a token re-registered under a new identity removes the old identity's row; anonymous callers rejected.

Room creation; one room per user; join with wrong, expired and reused codes; rate limit (10 wrong codes per 10 minutes); third person cannot join; non-member cannot read rooms, members or messages, or insert messages; cannot spoof `sender_id`; cannot set `created_at`; body length limit; duplicate message id is ignored (retry-safe); anonymous (not logged in) role cannot call the functions; leaving a room deletes it with its messages.

## Setup

### 1. Supabase (free tier)
1. Create a project at supabase.com.
2. Authentication > Providers > enable **Anonymous sign-ins**.
3. SQL editor: paste and run `supabase/migrations/0001_init.sql`.
4. Project Settings > API: copy the **Project URL** and the **anon public** key. Never put the `service_role` key in the app.

### 2. Android

**No Android Studio? Build in GitHub instead.** In your GitHub repo: Settings > Secrets and variables > Actions > *New repository secret*, add `SUPABASE_URL` and `SUPABASE_ANON_KEY` (Supabase > Project Settings > API; use the legacy `anon` key). Then Actions tab > *Build debug APK* > *Run workflow*. When it finishes, download `finchirp-debug-apk` from the run page, unzip, and install `app-debug.apk` on both phones (allow "install unknown apps"). If the build fails, the red step's log is what to paste back for a fix.

**With Android Studio:**
1. Open this folder in Android Studio (JDK 17).
2. Copy `local.properties.example` to `local.properties` and fill in the URL and anon key.
3. Sync Gradle, fix whatever the compiler complains about, run on two devices (or one device + one emulator).
4. Phone A: enter a name, **Create a room**, share the code. Phone B: enter a name and the code, **Join with code**.

Versions in `gradle/libs.versions.toml` are conservative. Bump them in Android Studio if it offers newer stable ones.

## Push notifications (optional, free)

Without this the app still works, but you only see new messages while it is open or the next time you open it.

**How it works:** when a message is inserted, a Supabase Database Webhook calls the `notify` Edge Function. It looks up the *other* person's device token and asks Firebase Cloud Messaging to wake their phone. The push contains **no message text**. The phone shows "You have a new message", downloads the message from Supabase, and you read it in the app.

1. **Firebase:** create a project at console.firebase.google.com (free Spark plan is enough). Add an Android app with package name `com.finchirp.app`. Download `google-services.json` into `app/` (it is git-ignored). Rebuild.
2. **Service account:** Firebase console > Project settings > Service accounts > *Generate new private key*. Keep that JSON file out of git.
3. **Run migration** `supabase/migrations/0002_push_tokens.sql` in the Supabase SQL editor.
4. **Deploy the function** (needs the [Supabase CLI](https://supabase.com/docs/guides/cli)):
   ```
   supabase login
   supabase link --project-ref YOUR-PROJECT-REF
   export WEBHOOK_SECRET="$(openssl rand -hex 32)"
   echo "$WEBHOOK_SECRET"        # copy this: you paste it into the webhook in step 5
   supabase secrets set WEBHOOK_SECRET="$WEBHOOK_SECRET" FIREBASE_SERVICE_ACCOUNT="$(cat path/to/service-account.json)"
   supabase functions deploy notify --no-verify-jwt
   ```
   `--no-verify-jwt` is required because the webhook doesn't carry a user login; the function authenticates callers with the secret header instead.
5. **Create the webhook:** Supabase dashboard > Database > Webhooks > *Create*. Table `messages`, event **Insert**, type *Supabase Edge Functions*, function `notify`, method POST. Add an HTTP header `x-webhook-secret` with the same value as `WEBHOOK_SECRET`.
6. Install the app on both phones, accept the notification permission when asked, put one phone in the background, send a message from the other.

Test the function logic locally (no network needed): `node --experimental-strip-types --test supabase/functions/notify/handler.test.mjs`

**Limits to expect:** delivery is best-effort. Android battery savers (especially on Xiaomi, Oppo, Vivo, Samsung "deep sleep") can delay or drop pushes for apps they consider idle, and force-stopped apps receive none until opened again. If a push is lost, the message is still on the server and appears the next time the app opens.

## How it works

**Sending:** type, press send. The message is written to Room as `PENDING` immediately and shows with a `…`. The app tries to upload; on success it becomes `✓`. If the upload fails (no network, timeout, app killed), it stays `PENDING`, and WorkManager retries with exponential backoff (starting at 30s) once a network is available. The message id is generated on the phone and the insert ignores duplicates, so retries can never create duplicates.

**Receiving:** while the app is open, a Realtime subscription triggers a cursor-based pull. A pull also runs on app start, on network return, and right after subscribing. The cursor re-reads the last 2 minutes on every pull so a slow server transaction cannot cause a missed message.

**Failures:** if the server permanently refuses a message (for example the room was ended), it shows "Failed. Tap to retry".

**Pairing security:** codes are 8 characters from a 32-letter alphabet (~40 bits), single use, expire after 24h, and joining is rate limited per account. That is adequate for sharing a code with one person over a messaging app. It is not designed to withstand someone running many accounts against it. Two-member limit and membership are enforced in the database, not the app.

## Known limitations (deliberate or unavoidable)

- **Anonymous accounts.** There is no email or password. If you clear app data or reinstall, the identity is gone and that chat can't be recovered from the phone. The app tells you instead of silently creating a new account. Fix later: link an email or OAuth identity.
- **"End chat" ends it for both people** and deletes all messages on the server. Needs internet.
- **If the other person ends the chat**, you only find out next time the app opens or comes to the foreground.
- **Push is generic by design:** no sender name or text in the notification, so nothing leaks on the lock screen.
- **Not end-to-end encrypted.** TLS protects transit and RLS protects against other users, not against whoever administers the Supabase project.
- **Last 500 messages** are shown; older ones remain in the local DB but there is no paging UI yet.
- Release builds have R8 minification off. Turn it on only after testing on a device.

## Layout

```
supabase/migrations/0001_init.sql      schema, RLS, create/join/leave functions
supabase/migrations/0002_push_tokens.sql  device tokens + register_push_token()
supabase/functions/notify/             webhook -> Firebase push sender (+ tests)
app/src/main/java/com/finchirp/app/
  data/Local.kt                        Room entity/DAO, small prefs
  data/Repo.kt                         Supabase calls, outbox flush, cursor pull
  MainViewModel.kt                     screen state, realtime, sync triggers
  SyncWorker.kt                        persistent retry
  push/Push.kt                         FCM service, token registration, generic notification
  ui/                                  theme + the four screens
```
