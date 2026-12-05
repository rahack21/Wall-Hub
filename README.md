# WallHub — 4K Wallpaper App (Android)

Kotlin · Jetpack Compose (Material 3) · Firebase Firestore · Coil · Room · Glance widget · WorkManager
Min SDK 29 (Android 10), target SDK 35.

## Features → where they live

| Feature | Code |
|---|---|
| Browse 4K wallpapers, staggered grid | `ui/home/HomeScreen.kt` |
| Categories (built automatically from the data) | `HomeScreen.kt` → `CategoryRow` |
| Search + filters (resolution: HD+/FHD+/2K+/4K, orientation: portrait/landscape) | `HomeViewModel.kt` → `applyFilters` |
| Favorites (Room, work offline, undo on remove) | `data/local/Favorites.kt`, `ui/favorites/` |
| Download original to *Pictures/WallHub* (offline) | `util/WallpaperActions.kt` → `download` |
| Set as home / lock / both | `WallpaperActions.setWallpaper` |
| Share one wallpaper or up to 10 favorites (real image files) | `WallpaperActions.shareIntent` |
| Daily featured wallpaper widget (refreshes after midnight) | `widget/FeaturedWidget.kt` |
| Dark mode (default) / light / follow system, saved | `data/prefs/SettingsStore.kt`, `ui/theme/` |
| Real-time updates from Firebase | `data/remote/WallpaperRemoteSource.kt` (snapshot listener) |
| Smooth animations | shared-element grid → preview, animated grid items, bouncing heart, sliding bars |
| Image caching | Coil: 25% RAM memory cache + 512 MB disk cache; Firestore offline cache; originals cached once for set/share/download |

## Setup (≈10 minutes)

1. **Open in Android Studio** (Ladybug or newer) → *Open* → this folder. Let Gradle sync.
   If Studio asks for the Gradle wrapper, accept — or run `gradle wrapper` once.
2. **Firebase project**
   - console.firebase.google.com → Add project → Add Android app with package `com.wallhub.app`.
   - Download `google-services.json` and put it in `app/`. (The build fails without it.)
   - Build → Firestore Database → Create database.
   - Rules tab → paste `firebase/firestore.rules` → Publish.
3. **Add wallpapers** — either:
   - Seed sample data: Project settings → Service accounts → Generate new private key, then
     ```bash
     cd firebase
     export GOOGLE_APPLICATION_CREDENTIALS=/path/to/key.json
     npm install && npm run seed
     ```
   - or add documents by hand in the console (schema below).
4. Run the app ▶. Add/edit a document in the console while the app is open — the grid updates live.

## Build the APK on GitHub (no Android Studio needed)

Workflow: `.github/workflows/build-apk.yml`

1. Push this project to a GitHub repo.
2. Repo → Settings → Secrets and variables → Actions → **New repository secret**:
   `GOOGLE_SERVICES_JSON` = the full text of your `google-services.json`.
3. Push to `main` (or Actions tab → *Build APK* → *Run workflow*).
4. Open the finished run → **Artifacts** → download `WallHub-apk` (zip containing `WallHub-debug.apk`).
5. For a public download link: `git tag v1.0.0 && git push --tags` → the APK appears under **Releases**.

Optional signed release APK (needed for Play Store / clean updates), add these secrets too:

```bash
keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias wallhub
base64 -w 0 release.jks   # copy the output into KEYSTORE_BASE64
```
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` (= wallhub), `KEY_PASSWORD`.
Keep `release.jks` safe — you need the same key for every future update.

## Firestore schema — collection `wallpapers`

| Field | Type | Notes |
|---|---|---|
| `title` | string | |
| `category` | string | becomes a category chip |
| `imageUrl` | string | full-resolution original (e.g. 3840×2160) |
| `thumbUrl` | string | small preview (~600 px) — keeps the grid fast |
| `width`, `height` | number | pixels of the original; drive the resolution/orientation filters |
| `tags` | array\<string\> | searchable |
| `author` | string | optional |
| `featuredDate` | string `yyyy-MM-dd` | optional — pins the widget/hero pick for that day |
| `createdAt` | timestamp | **required** for ordering (docs without it won't appear) |

Without a pinned `featuredDate`, the app picks a stable wallpaper of the day from the latest 100.

Hosting your own images: upload to Firebase Storage (or any CDN), store the download URLs in
`imageUrl`/`thumbUrl`. The sample data uses Lorem Picsum photos — replace them with your own.

## Notes
- Sharing works with any app (WhatsApp, Instagram, X, Telegram…) through the Android share sheet,
  sending the actual image plus a caption.
- Downloads use MediaStore, so no storage permission is needed on Android 10+.
- Release builds: `isMinifyEnabled` is off; turn it on after testing if you want a smaller APK.
