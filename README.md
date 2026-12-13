# TextSpectrum – Standalone Android App

Encrypted messaging app built around the original TextSpectrum UI (all icons, colour tones, stickers, custom keyboard, and panels preserved).

## What changed from V1 (IME keyboard)

- **Standalone app** (no longer a system Input Method / keyboard service).
- **Header stays at the top** of the screen.
- **Custom keyboard is hidden on open** – tap the message input to show it; tap outside or Send to hide.
- **Supabase** for sending & receiving messages with **client-side AES-GCM encryption**.

## Build

1. Open the `TextSpectrum-Android` folder in Android Studio (Giraffe+ / AGP 8.2).
2. Sync Gradle, then Run on a device or emulator (minSdk 24).
3. Or from CLI (with Android SDK + Gradle wrapper):

```bash
./gradlew assembleDebug
```

APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

## Supabase setup (encrypted messaging)

1. Create a free project at [supabase.com](https://supabase.com).
2. In the SQL Editor run:

```sql
create table if not exists public.messages (
  id uuid primary key default gen_random_uuid(),
  room_id text not null default 'global',
  sender text not null,
  ciphertext text not null,
  iv text not null,
  hex text,
  tone text,
  created_at timestamptz default now()
);

alter table public.messages enable row level security;

-- Demo policy (replace with real auth + tighter RLS for production)
create policy "allow all for anon" on public.messages
  for all using (true) with check (true);
```

3. Enable **Realtime** for the `messages` table (Database → Replication).
4. Copy Project URL and `anon` public key from Settings → API.
5. In the app (or via WebView console / localStorage):

```js
localStorage.setItem('ts_supabase_url', 'https://YOUR_PROJECT.supabase.co');
localStorage.setItem('ts_supabase_key', 'YOUR_ANON_KEY');
localStorage.setItem('ts_room', 'global');          // optional shared room
localStorage.setItem('ts_sender', 'YourName');      // display name
localStorage.setItem('ts_passphrase', 'shared-secret-change-me'); // encryption passphrase
location.reload();
```

Messages are encrypted with AES-GCM (key derived via PBKDF2 from the passphrase) before they leave the device. Only clients that know the same passphrase can decrypt.

## Features retained

- Colour tone matrix + long-press mood variants  
- Prism messaging bar, stickers, emoji, tools, clipboard, settings panels  
- Theme toggle (light/dark)  
- Side search by colour  
- All original PNG icons and stickers in `assets/`

## Package

- Application ID: `com.textspectrum.app`  
- Version: 2.0.0  

© TextSpectrum – design preserved from original project.

## GitHub Actions (mobile-friendly)

Push to `main` / `master` (or run workflow manually). Artifacts produced:

| Artifact | Use |
|----------|-----|
| **TextSpectrum-debug-APK** | Install on your phone for testing |
| **TextSpectrum-release-AAB** | Upload to Play Console |
| **TextSpectrum-release-APK** | Signed release APK (only if keystore secrets are set) |

### Optional: signed release

In GitHub repo → **Settings → Secrets and variables → Actions**, add:

- `ANDROID_KEYSTORE_BASE64` – base64 of your `.jks` / `.keystore` file  
- `ANDROID_KEYSTORE_PASSWORD`  
- `ANDROID_KEY_ALIAS`  
- `ANDROID_KEY_PASSWORD`  

Without these secrets the workflow still builds an **unsigned** AAB and a **debug APK**.
