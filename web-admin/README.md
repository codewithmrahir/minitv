# MiniTV Web Admin Panel (Firebase Cloud Sync)

The MiniTV Android app and Web Admin Panel both sync in real time directly with **Firebase Cloud Firestore** (Project `gen-lang-client-0259048153`, Database `ai-studio-android-notworki-af1a577f-55e8-4e9d-b14e-18891b9cf957`).

- **No Server URL or IP Configuration Needed:** Android phones on 4G/5G or Wi-Fi sign in directly with Google via Jetpack Credential Manager and connect straight to Firebase.
- **No IP Tracking:** Only registered user details (Name, Email, Phone Name, Device ID, App Version, and Plan status) are stored.
- **Real-Time Admin Sync:** Playlists, Notices, Player Settings, App Updates, Subscription Approvals, and Security Shield bans update live on all connected Android devices.

## Running the Admin Panel Locally
Requires Node.js 18+:
```bash
node web-admin/server.js
```
Open `http://localhost:8080` in your browser and sign in with your authorized Admin Google account.

## Hosting the Admin Panel Online
You can deploy `web-admin/` to any static host (Firebase Hosting, Vercel, Netlify, Render, etc.). Add your live domain under **Firebase Console -> Authentication -> Settings -> Authorized domains** for project `gen-lang-client-0259048153`.
