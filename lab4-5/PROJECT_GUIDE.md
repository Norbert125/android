# Progr3ss - project guide

## 1. Overview

Progr3ss is a habit planner and tracker for Android (package `com.example.progr3ssapp`), written in Kotlin with
Fragments and XML layouts (ViewBinding). Users register or sign in, define habits, schedule them (once, daily,
weekdays, weekends or on chosen weekdays), log progress, and manage their profile. It is a thin client for a NestJS
REST backend (`../lab1/Progress---habit-tracker`). UI text and code comments are Hungarian. Requirements:
`app/docs/project_specification.pdf` (slides: `app/docs/Progr3ss.pptx.pdf`); design decisions:
`docs/superpowers/specs/2026-11-26-progr3ss-spec-completion-design.md`.

### Demo account (local backend only)

| Field | Value |
|-------|-------|
| Email | `claude.test@example.com` |
| Password | `Teszt12345` |
| Username | `claude_test` |

- It is the only user in the local Docker Postgres. It starts empty (no habits, schedules or avatar), so a demo can
  show the whole flow: log in → add habit → schedule it → open details → log progress → edit → profile/avatar.
- Start the backend before the demo, in this order:
  `docker start progress---habit-tracker-db-1 progress---habit-tracker-redis-1 progress---habit-tracker-backend-1`.
  Stop them afterwards with `docker stop` and the same names.
- The phone must reach the laptop: `BASE_URL` in `network/RetrofitClient.kt` has to be the laptop's current LAN IP,
  port 8080.
- This password only exists in this local test database. Never reuse it for a real account.

## 2. Code map

Root: `app/src/main/java/com/example/progr3ssapp/` (below shown as `.../`).

| Path | What it does |
|------|--------------|
| `.../MainActivity.kt` | Single Activity. Splash screen + startup token refresh, picks the start destination, bottom nav, window insets, local-network permission (API 37+) |
| `network/RetrofitClient.kt` | `BASE_URL`, shared `Json` config, OkHttp client, `authApi` (no auth) and `getInstance(context)` (authenticated `ApiService`) |
| `network/ApiService.kt` | Retrofit interface for all endpoints that need the access token |
| `network/AuthApi.kt` | signin, signup (multipart), refresh (refresh token passed as `Authorization` header) |
| `network/AuthInterceptor.kt` | Adds `Authorization: Bearer <accessToken>` to every `ApiService` request |
| `network/AuthRepository.kt` | `login`, `register`, `refresh` returning `Result<...>` |
| `network/ApiErrorMessage.kt` | `Throwable.toUserMessage(fallback)`: reads the backend `{statusCode, message}` error body |
| `network/models/` | `@Serializable` DTOs: `LoginRequest/Response`, `UserDto`, `TokensDto`, `ProfileDto`, `UpdateProfileRequest`, `ApiError`, `HabitAndScheduleModels.kt` (habit, category, schedule, progress, participant, create/update requests, status) |
| `repository/HabitRepository.kt` | habits, categories, create habit, habits by user |
| `repository/ScheduleRepository.kt` | schedules by day, all, by id, create (custom, recurring, weekdays), update, delete, create progress |
| `repository/ProfileRepository.kt` | profile, update username, upload image, list users, logout |
| `ui/FragmentNavigation.kt` | `Fragment.navigateSafely(actionId, args)` (ignores double taps) |
| `utils/SessionManager.kt` | SharedPreferences session (see FAQ) |
| `utils/LocalDateTimeAdapter.kt` | kotlinx.serialization adapter, UTC (backend) <-> local `LocalDateTime` |
| `utils/ScheduleUi.kt` | category iconUrl -> drawable, time-range text, status icon/label helpers |
| `utils/ImageUtils.kt` | base64 -> Bitmap, downscale to JPEG (max 512 px) for upload, circular avatar binding |

Screens (`ui/<feature>/`). ViewModels expose LiveData, except Login and Register (StateFlow).

| Feature | Fragment | ViewModel | Layout(s) |
|---------|----------|-----------|-----------|
| auth | `ui/auth/LoginFragment` | `LoginViewModel` | `fragment_login` |
| auth | `ui/auth/RegisterFragment` | `RegisterViewModel` | `fragment_register` |
| home | `ui/home/HomeFragment` (+ `HomeScheduleAdapter`) | `HomeViewModel` | `fragment_home`, `item_home_schedule`, menu `home_menu` |
| habit | `ui/habit/AddHabitFragment` | `AddHabitViewModel` | `fragment_add_habit` |
| schedule | `ui/schedule/CreateScheduleFragment` | `CreateScheduleViewModel` | `fragment_create_schedule` |
| schedule | `ui/schedule/ScheduleDetailsFragment` | `ScheduleDetailsViewModel` | `fragment_schedule_details`, `item_progress_entry`, `dialog_add_progress`, menu `schedule_details_menu` |
| schedule | `ui/schedule/EditScheduleFragment` | `EditScheduleViewModel` | `fragment_edit_schedule` |
| profile | `ui/profile/ProfileFragment` | `ProfileViewModel` | `fragment_profile`, `item_profile_habit` |
| profile | `ui/profile/EditProfileFragment` | `EditProfileViewModel` | `fragment_edit_profile` |

Resources (`app/src/main/res/`):
- `navigation/nav_graph.xml` - all destinations, arguments and actions.
- `menu/bottom_nav_menu.xml` - Home and Profile tabs (item ids equal destination ids).
- `layout/activity_main.xml` - toolbar, `nav_host_fragment`, `bottom_nav`.
- `values/` - `strings.xml` plus per-feature `strings_auth`, `strings_create`, `strings_details`, `strings_edit_schedule`,
  `strings_profile`; `colors.xml`, `themes.xml`.
- `drawable/` - category icons (`ic_gym`, `ic_run`, ...), status icons (`ic_status_completed/planned/skipped`), nav icons.

## 3. Spec screens -> implementation -> endpoints

| Spec screen / feature | Implemented in | Backend endpoints |
|-----------------------|----------------|-------------------|
| Splash + auto-login | `MainActivity.resolveStartDestination`, `AuthRepository.refresh` | `POST /auth/local/refresh` |
| Register (password confirmation) | `RegisterFragment/ViewModel` | `POST /auth/local/signup` |
| Login | `LoginFragment/ViewModel` | `POST /auth/local/signin` |
| Home (today, sorted, status icons) | `HomeFragment/ViewModel/HomeScheduleAdapter` | `GET /schedule/day?date=YYYY-MM-DD` |
| Create Schedule | `CreateScheduleFragment/ViewModel` | `GET /habit`, `POST /schedule/custom`, `POST /schedule/recurring`, `POST /schedule/recurring/weekdays` |
| Add Habit (category by icon) | `AddHabitFragment/ViewModel` | `GET /habit/categories`, `POST /habit` |
| Add Progress | dialog in `ScheduleDetailsFragment` (`dialog_add_progress`) | `POST /progress` |
| Schedule Details | `ScheduleDetailsFragment/ViewModel` | `GET /schedule/{id}` |
| Edit Schedule (incl. partners) | `EditScheduleFragment/ViewModel` | `GET /schedule/{id}`, `GET /users`, `PATCH /schedule/{id}` |
| Edit Notes | inline on Schedule Details | `PATCH /schedule/{id}` (only `notes`) |
| Delete Schedule | Details toolbar menu + confirm dialog | `DELETE /schedule/{id}` |
| Profile (habits with %, logout) | `ProfileFragment/ViewModel` | `GET /profile`, `GET /habit/user/{userId}`, `GET /schedule`, `POST /auth/local/logout` |
| Edit Profile | `EditProfileFragment/ViewModel` | `PATCH /profile`, `GET /profile`, `POST /profile/upload-profile-image` |

Skipped optional items (out of scope per spec and design doc): Google authentication, Reset/Forgot password screen and
link, AI assistant screen, partners on Create Schedule (partners exist only on Edit Schedule). Also skipped: mockup
extras (reminders toggle, time-of-day grouping), restyling to the mockup look, mid-session refresh on 401.

## 4. FAQ

**What architecture is it built on?**
Single Activity (`MainActivity`) + Fragments + Navigation Component. MVVM: Fragment -> ViewModel (LiveData; StateFlow in
Login/Register) -> Repository -> Retrofit/OkHttp with kotlinx.serialization. Each Fragment file also declares its
`ViewModelProvider.Factory` (e.g. `HomeViewModelFactory` in `ui/home/HomeFragment.kt`); Login/Register use
`AndroidViewModel` with the default factory. Repositories are plain classes that throw on error; ViewModels catch and use
`toUserMessage`.

**Where does the data come from?**
The NestJS REST backend, source in `../lab1/Progress---habit-tracker` (Postgres behind it, Swagger UI at `/api`,
Docker container on port 8080). The base URL is the constant `BASE_URL` in
`app/src/main/java/com/example/progr3ssapp/network/RetrofitClient.kt` (currently a LAN IP; use
`http://10.0.2.2:8080/` for an emulator, with a trailing slash). Cleartext HTTP is allowed in `AndroidManifest.xml` for
development only. When the DTOs differ from the PDF, trust the backend source.

**Where does data live on the phone?**
Only in SharedPreferences `login_session` (`utils/SessionManager.kt`): access token, refresh token, user id, email,
username. Everything else is fetched live on screen load; there is no local database and no cache.

**How does login/auth work?**
- Login/Register call `POST /auth/local/signin` / `signup` through `AuthRepository`; the ViewModel stores the response in
  `SessionManager.saveSession`.
- `AuthInterceptor` adds the Bearer access token to all `ApiService` calls (read per request).
- Splash: on a cold start `MainActivity` keeps the splash visible, calls `POST /auth/local/refresh` with the stored
  refresh token, saves the new token pair (the server rotates it) and starts at Home; any failure or a missing token
  clears the session and starts at Login. After rotation/recreation the graph is set synchronously from `isLoggedIn`.
- Logout: Profile calls `POST /auth/local/logout` (best effort) then clears the session; the Home overflow "logout" only
  clears the session locally. Both navigate to Login and pop the whole `nav_graph`.
- There is no refresh-on-401: access tokens last 7 days.

**How does navigation work?**
- `res/navigation/nav_graph.xml`; the XML start is Login, but `MainActivity.setNavGraph` overrides it (Home if the refresh
  succeeded).
- Bottom nav (Home, Profile) is wired in `MainActivity.setupBottomNav` and hidden on Login/Register.
- Use `navigateSafely(R.id.action_...)` from `ui/FragmentNavigation.kt` to avoid double-tap crashes.
- Arguments: `scheduleId: long` (Details, Edit Schedule), `habitId: long` (Create Schedule, default -1).
- Add Habit opened from Create Schedule returns with `popBackStack` and passes the new habit id through
  `previousBackStackEntry.savedStateHandle` (key `NEW_HABIT_ID_KEY` in `AddHabitFragment`); Create Schedule preselects it.
  From Home/Profile, saving goes to Create Schedule with `habitId`.

**How are dates/times handled?**
Backend times are UTC ISO strings. `utils/LocalDateTimeAdapter.kt` converts UTC -> device local on read and local -> UTC
(`...Z`) on write; the app works with `java.time.LocalDateTime`. `isCoreLibraryDesugaringEnabled` in
`app/build.gradle.kts` provides `java.time` on minSdk 24. Home requests the day as `YYYY-MM-DD`. JSON config:
`ignoreUnknownKeys = true`, `explicitNulls = false` (null fields are not sent, handy for PATCH).

**How do I build it / how is it verified?**
From the project root: `./gradlew assembleDebug`, optionally `./gradlew lintDebug`. There are no tests on purpose (test
sources and dependencies were removed). The owner forbids running the app on an emulator or device (it crashes the
laptop): never use `emulator`, `adb`, `installDebug` or `connected*` tasks. Docker for the backend is fine. Stack:
AGP 9.4.1, Kotlin 2.2.10, compileSdk/targetSdk 37, minSdk 24, Java 11 (`gradle/libs.versions.toml`).

**Known backend quirks the app works around**
- Weekdays endpoint: the DTO says 1=Mon..7=Sun, but the service uses JS `getDay()`, so Sunday is sent as 0 (Mon-Sat 1-6);
  the weekdays request has no `is_custom` field (would be a 400).
- `PATCH /schedule/{id}`: empty or absent `participantIds` leaves partners unchanged, so the last partner cannot be removed;
  Edit Schedule blocks removing all partners with a message.
- Duplicate username on `PATCH /profile` returns HTTP 500 with a raw Postgres message; the app shows "Ez a felhasználónév
  már foglalt". `PATCH /profile` returns a raw entity, so the app ignores the body and re-fetches `GET /profile`.
- Notes cannot be cleared with null (nulls are dropped), so clearing sends `""`.
- `DELETE /schedule/{id}` returns 200 with an empty body (Swagger says 204): declared as `Response<Unit>`.
- Backend whitelists request fields (`forbidNonWhitelisted`): do not send extra fields.
- Refresh and logout: refresh needs the refresh token as Bearer, logout needs the access token.
- `POST /progress` with `is_completed = true` flips the schedule to Completed; progress has no GET (it comes inside
  `GET /schedule/{id}`). `GET /users` includes every user's base64 image, so it can be large.

**Where are strings, and how do I add a screen?**
Strings live in `app/src/main/res/values/strings.xml` and the `strings_*.xml` files, in Hungarian. To add a screen:
1. Add `fragment_x.xml` in `res/layout/` and strings in `res/values/`.
2. Add `XFragment` + `XViewModel` (with a factory in the Fragment file) under `ui/<feature>/`; use `RetrofitClient.getInstance(context)` and a
   repository in `repository/`.
3. Add endpoints to `network/ApiService.kt` and DTOs to `network/models/`.
4. Add the destination, arguments and actions to `res/navigation/nav_graph.xml`; navigate with `navigateSafely`.
5. If it is a top-level tab, add it to `menu/bottom_nav_menu.xml` and to the `AppBarConfiguration` in `MainActivity`.
6. Run `./gradlew assembleDebug`.

**How is Claude Code set up for this project?**
- `.claude/agents/`: `thinker` = Opus (architecture, plans, root-cause debugging, review; read-only),
  `coder` = Sonnet (implements one well-scoped task, builds with Gradle only), `reader` = Haiku (read-only research of code,
  docs, backend, Swagger).
- `CLAUDE.md` holds the routing table (main session orchestrates and delegates), project conventions, and the hard
  no-emulator rule.
- `.claude/settings.json` denies `emulator`, `avdmanager`, `adb`, `installDebug`, `installRelease`, `connectedAndroidTest`,
  `connectedDebugAndroidTest` and `connectedCheck`, and enables the `ponytail@ponytail` plugin.

## 5. Running the app on a real phone (Honor 90 5G)

Never use the emulator (it crashes the dev laptop); test on the phone instead.

1. **Turn on developer mode:** Settings → About phone → tap **Build number** 7 times → enter your PIN.
2. **Turn on USB debugging:** Settings → System & updates → **Developer options** → enable **USB debugging**
   (if the path differs on your MagicOS version, search "Developer options" in Settings). Optional: also enable
   **"Allow ADB debugging in charge only mode"** so it works in any USB mode.
3. **Connect:** plug the phone into the laptop with a USB-C *data* cable. On the phone pick **File transfer** mode,
   then accept **"Allow USB debugging?"** (tick "Always allow from this computer").
4. **Check Android Studio sees it:** the device dropdown in the top toolbar shows the Honor phone. If it says
   "unauthorized", unplug, replug and accept the prompt again. If it says "no permissions" on Linux, add yourself to
   the `plugdev` group and log out/in.
5. **Point the app at your laptop:** phone and laptop on the **same Wi-Fi**. Get the laptop IP with `hostname -I`
   (first address) and put it in `BASE_URL` in `app/src/main/java/com/example/progr3ssapp/network/RetrofitClient.kt`,
   e.g. `"http://10.0.57.41:8080/"` (keep the trailing slash). The IP changes between networks, so check it before
   every demo. If a firewall is on, allow port 8080.
6. **Start the backend:** `docker start progress---habit-tracker-db-1 progress---habit-tracker-redis-1 progress---habit-tracker-backend-1`.
   Quick check from the phone's browser: `http://<laptop-ip>:8080/api` should open Swagger.
7. **Install and run:** select the **app** run configuration and the phone, press **Run ▶**. Android Studio builds the
   debug APK, installs it and opens it. If the phone asks to confirm the install, tap **Install**.
   (Alternative without Studio: `./gradlew assembleDebug`, then `adb install -r app/build/outputs/apk/debug/app-debug.apk`.)
8. **Test:** log in with the demo account above and walk through the flow. Watch **Logcat** in Android Studio
   (filter `package:com.example.progr3ssapp`); OkHttp logs every request and response there. If the app drops back to
   Login right after the splash, or shows network errors, the phone cannot reach the backend: recheck steps 5–6.

**Wireless instead of a cable (optional):** Developer options → enable **Wireless debugging**, then in Android Studio
open the device dropdown → **Pair Devices Using Wi-Fi** and scan the QR code with the phone (same Wi-Fi network).

**Remove the app:** long-press its icon → Uninstall, or `adb uninstall com.example.progr3ssapp`.
