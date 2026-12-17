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
| Email | `test@example.com` |
| Password | `password` |
| Username | `testUser` |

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

### Code logic: what the app decides itself

Rule of thumb: the backend owns the data and the status rules; the app only sorts the Home list, computes the
percentages and builds end times. Everything else below is either validation before sending or backend behaviour.

**Where is it in the code? (quick lookup)**
`.../` = `app/src/main/java/com/example/progr3ssapp/`. Search by the function/symbol name (line numbers drift), e.g.
`grep -rn "sortedBy" app/src/main`. Backend paths are relative to `../lab1/Progress---habit-tracker/src/`.

| Question | File | Function / symbol |
|----------|------|-------------------|
| Home list sorting (by start time) | `.../ui/home/HomeViewModel.kt` | `getScheduleByDay` (`sortedBy { it.startTime }`) |
| Which day Home shows, midnight/UTC fix | `.../ui/home/HomeViewModel.kt` (called from `.../ui/home/HomeFragment.kt` `setupUi`) | `getScheduleByDay`, `utcDays` |
| Home row content (title, time, category, status icon) | `.../ui/home/HomeScheduleAdapter.kt` | `ViewHolder.bind` |
| Home empty text, spinner, error toast, menu (+ / logout) | `.../ui/home/HomeFragment.kt` | `setupObservers`, `setupMenu` |
| Status icon/label, category icon, time range text | `.../utils/ScheduleUi.kt` | `statusIconRes`, `statusLabelRes`, `categoryIconRes`, `formatTimeRange` |
| Status values (Planned/Completed/Skipped) | `.../network/models/HabitAndScheduleModels.kt` | `object ScheduleStatus` |
| Who sets Skipped / Completed (backend) | `schedule/schedule.service.ts`, `schedule-cron/schedule-cron.service.ts`, `progress/progress.service.ts` | `markMissedSchedulesAsSkipped`, `handleCron`, `create` / `update` |
| Manual status change | `.../ui/schedule/EditScheduleFragment.kt`, `.../ui/schedule/EditScheduleViewModel.kt` | `statusForButton`, `buttonForStatus`, `onStatusChanged` |
| Schedule completion % (Details bar) | `.../ui/schedule/ScheduleDetailsViewModel.kt` | top-level `completionPercent` (shown in `ScheduleDetailsFragment.render`) |
| Habit completion % (Profile) | `.../ui/profile/ProfileViewModel.kt` | `load` (`HabitProgress`, `completed * 100 / schedules.size`) |
| Profile habit rows | `.../ui/profile/ProfileFragment.kt` | `setupObservers` (`item_profile_habit`) |
| Progress list order (newest first) | `.../ui/schedule/ScheduleDetailsFragment.kt` | `renderProgressList` |
| Add progress dialog + validation (0-1440 min) | `.../ui/schedule/ScheduleDetailsFragment.kt`, `.../ui/schedule/ScheduleDetailsViewModel.kt` | `showAddProgressDialog`, `addProgress` |
| Notes edit / clear | `.../ui/schedule/ScheduleDetailsFragment.kt`, `ScheduleDetailsViewModel.kt` | `setNotesEditing`, `saveNotes` |
| Delete schedule (confirm dialog) | `.../ui/schedule/ScheduleDetailsFragment.kt`, `ScheduleDetailsViewModel.kt` | `showDeleteDialog`, `delete` |
| Partner-only (read-only) view | `.../ui/schedule/ScheduleDetailsFragment.kt` | `isParticipantOnly` in `setupMenu`, `render`, `setNotesEditing` |
| Create schedule: repeat options, validation, defaults | `.../ui/schedule/CreateScheduleViewModel.kt` | `RepeatOption`, `createSchedule`, `MAX_*` constants |
| Create schedule: which endpoint is called | `.../ui/schedule/CreateScheduleViewModel.kt`, `.../repository/ScheduleRepository.kt`, `.../network/ApiService.kt` | `createSchedule`, `createCustomSchedule` / `createRecurringSchedule` / `createWeekdaySchedule` |
| Weekday chips (Mon=1 ... Sun=0) | `app/src/main/res/layout/fragment_create_schedule.xml`, `.../ui/schedule/CreateScheduleFragment.kt` | chip `android:tag`, `selectedDays` |
| Date / time pickers | `.../ui/schedule/CreateScheduleFragment.kt` | `showDatePicker`, `showTimePicker` |
| Edit schedule: start/duration/end linking, save | `.../ui/schedule/EditScheduleViewModel.kt` | `onStartChanged`, `onDurationChanged`, `onEndChanged`, `save` |
| Partners add/remove, "last partner" rule | `.../ui/schedule/EditScheduleViewModel.kt` | `addPartner`, `removePartner`, `hadPartnersInitially` |
| Add habit + validation | `.../ui/habit/AddHabitViewModel.kt`, `.../ui/habit/AddHabitFragment.kt` | `createHabit`, `onCategorySelected` |
| Habit comes back to Create Schedule | `.../ui/habit/AddHabitFragment.kt`, `.../ui/schedule/CreateScheduleFragment.kt` | `NEW_HABIT_ID_KEY`, `reloadHabits` |
| Login validation / request | `.../ui/auth/LoginViewModel.kt` | `validate`, `login`, `persistSession` |
| Register validation | `.../ui/auth/RegisterViewModel.kt` | `validate`, `register` |
| Password confirmation check | `.../ui/auth/RegisterFragment.kt` | `btnRegister` click listener (compares `etPassword` / `etPasswordConfirm`) |
| Auth HTTP calls, backend error text | `.../network/AuthRepository.kt`, `.../network/AuthApi.kt` | `login`, `register`, `refresh`, `parseErrorMessage` |
| Token added to requests | `.../network/AuthInterceptor.kt` | `intercept` |
| Retrofit/OkHttp setup, `BASE_URL`, JSON config, HTTP logging | `.../network/RetrofitClient.kt` | `BASE_URL`, `json`, `authApi`, `getInstance` |
| All endpoints | `.../network/ApiService.kt` | one `suspend fun` per endpoint |
| Error message shown to the user | `.../network/ApiErrorMessage.kt` | `Throwable.toUserMessage` |
| Splash, auto-login, start screen | `.../MainActivity.kt` | `onCreate`, `resolveStartDestination`, `setNavGraph` |
| Bottom nav, hidden on Login/Register | `.../MainActivity.kt` | `setupBottomNav` |
| Logout (Profile = server + local, Home menu = local) | `.../ui/profile/ProfileViewModel.kt`, `.../ui/home/HomeViewModel.kt` | `logout` |
| Stored session (tokens, user id, email, username) | `.../utils/SessionManager.kt` | `saveSession`, `clear`, `isLoggedIn` |
| UTC <-> local time conversion | `.../utils/LocalDateTimeAdapter.kt` | `deserialize`, `serialize` |
| Edit profile: username save, duplicate name | `.../ui/profile/EditProfileViewModel.kt` | `saveUsername` (HTTP 500 -> "foglalt") |
| Profile picture pick / resize / upload | `.../ui/profile/EditProfileFragment.kt`, `.../utils/ImageUtils.kt`, `EditProfileViewModel.kt` | `processPickedImage`, `downscaleToJpeg`, `uploadImage` |
| Profile picture display (base64 -> circle) | `.../utils/ImageUtils.kt` | `decodeBase64Bitmap`, `bindAvatar`, `makeCircular` |
| Navigation screens, arguments, actions | `app/src/main/res/navigation/nav_graph.xml`, `.../ui/FragmentNavigation.kt` | `navigateSafely` |
| UI texts (Hungarian) | `app/src/main/res/values/strings*.xml` | by feature (`strings_create`, `strings_details`, ...) |
| Which schedules a day query returns (backend) | `schedule/schedule.service.ts` | `findByDate` (matches `schedule.date`, includes partner schedules) |
| What recurring creation stores (backend) | `schedule/schedule.service.ts` | `createRecurring`, `createWeekdayRecurring`, `createCustom` |

**How is the Home list sorted?**
Ascending by `start_time`, on the client: `HomeViewModel.getScheduleByDay` does `response.sortedBy { it.startTime }`. The
backend does not sort (its queries have no `ORDER BY`). The sort is stable, so equal times keep the backend order, and a
schedule with no start time would sort first. There is no other sort or filter, and no grouping by time of day or by
category. Home shows only today's schedules (`LocalDate.now()` of the device), including ones where the user is only a
partner. Because the backend's `date` column is a UTC day, `HomeViewModel.getScheduleByDay` asks `GET /schedule/day` for
both UTC days that the local day touches (two requests, e.g. yesterday and today for a device at UTC+1/+2), merges them
without duplicates and keeps only schedules whose local `start_time` date is today. This is what makes a 00:30 schedule
appear on the right day. The list reloads every time the screen is (re)created, e.g. when coming back from Details or
Create Schedule; there is no pull-to-refresh. The spinner shows only on the first load. Row click -> Details.

**How are the other lists ordered?**
- Progress entries on Details: newest first, `sortedByDescending { createdAt }` (`ScheduleDetailsFragment.renderProgressList`).
- Profile habit list: no sorting, same order as `GET /habit/user/{id}`.
- Habit dropdown on Create Schedule and category list on Add Habit: no sorting, order as returned by the backend (no
  `ORDER BY` there either, so effectively database order).
- Partner candidates on Edit Schedule: order of `GET /users`, minus yourself and the partners already added. (The backend
  sorts only the profile list by username, and the app does not use that.)

**Where does a schedule's status (Planned / Completed / Skipped) come from?**
The status is a string from the backend (`ScheduleStatus` in `HabitAndScheduleModels.kt`). The app only displays it
(`ScheduleUi.statusIconRes/statusLabelRes`; anything unknown shows as Planned). It changes in these ways:
1. New schedules start as `Planned` (backend).
2. `POST /progress` with `is_completed = true` makes the backend set `Completed`. The app then reloads the schedule
   (`ScheduleDetailsViewModel.addProgress` -> `reload`).
3. The backend job `markMissedSchedulesAsSkipped` (daily cron at midnight, server time) sets `Skipped` on schedules whose
   `end_time` has passed, that are still `Planned` and have no completed progress entry.
4. The user can also set it by hand with the status toggle on Edit Schedule (sent in `PATCH /schedule/{id}`).

**How is the completion percentage calculated?**
There are two different numbers:
- **Schedule (Details progress bar)**, `completionPercent` in `ScheduleDetailsViewModel.kt`: if the status is `Completed`
  -> 100. Otherwise `min(100, sum(logged_time) * 100 / duration_minutes)` with integer division (rounds down); 0 when
  there is no duration. So logging 15 of 30 planned minutes shows 50%, and ticking "completed" shows 100% whatever the minutes.
- **Habit (Profile list)**, `ProfileViewModel.load`: `completed * 100 / total` (integer division) over all schedules of that
  habit from `GET /schedule` (any date, past or future), where `completed` = status `Completed`. Skipped and Planned count
  in the total. A habit with no schedules shows 0%.

**What happens when I save progress?**
The dialog asks for minutes (optional, 0-1440; empty -> not sent), a note (optional) and a "completed" checkbox. The date
is always today (`LocalDate.now()`). Several entries per schedule are allowed; there is no edit or delete for progress.
Only the schedule owner may add progress (the backend answers 403 "Not your schedule" otherwise, and the app hides the
button for partners).

**How does Create Schedule choose the endpoint, and what are the defaults and limits?**
- Repeat options (`RepeatOption`): Once -> `POST /schedule/custom`; Daily / Weekdays / Weekends -> `POST /schedule/recurring`
  (`repeatPattern` daily/weekdays/weekends); Custom days -> `POST /schedule/recurring/weekdays`. There is no weekly/monthly
  (the backend rejects it).
- Defaults: today, the next full hour (`now + 1h` truncated to the hour), repeat = Once.
- Limits (checked before sending): a habit must be chosen; duration 1-1440 min; repeat days 1-365 (daily/weekdays/weekends);
  custom days needs at least one day and 1-52 weeks; a Once schedule may not start in the past. Notes are optional (empty ->
  `null`, not sent).
- Recurring schedules always start from today on the server (`repeatDays` days from now); the app sends only the chosen
  hour and minute. Weekday chips carry tags Mon=1 ... Sat=6, Sun=0 (matches the backend, see quirks).
- The Once request sends `date` = the UTC day of the start, because the backend checks that `date` and `start_time` fall on
  the same UTC day. The backend stores `date` as a UTC day, so a schedule at e.g. 00:30 local (UTC+2) is stored under the
  previous date. Home therefore does not trust `date` alone, see "How is the Home list sorted?".

**How does Edit Schedule work?**
- Only the time of day can be changed, not the date (`date` is kept from the loaded schedule). Start, duration and end are
  linked: changing the start keeps the duration and moves the end; changing the duration moves the end; changing the end
  recalculates the duration and must be after the start ("A befejezés a kezdés után legyen").
- Save sends start, end, duration, status, notes and `participantIds` in one `PATCH`. Duration must be 1-1440.
- Partners: you cannot add yourself or the same user twice; if the schedule had partners you cannot remove all of them (the
  server would silently keep them, so the app blocks it). Partner names fall back to the schedule's participant data if the
  user is missing from `GET /users`, so saving never drops someone by accident.
- Notes can also be edited inline on Details. An empty text is sent as `""` to clear them.

**What can a partner (participant-only user) do?**
`ScheduleResponse.isParticipantOnly = true` (set by the backend) means you were added to somebody else's schedule. It shows
on your Home, and Details opens read-only: the edit/delete menu, the notes edit button and "add progress" are hidden, and
the partners row is hidden.

**What are the validation rules?**
| Screen | Rule |
|--------|------|
| Login | email non-empty and valid (`Patterns.EMAIL_ADDRESS`), password at least 6 characters |
| Register | username non-empty, same email rule, password at least 6, password confirmation must match (checked in `RegisterFragment`, not in the ViewModel); signup also logs you in |
| Add Habit | name non-blank, category chosen, goal non-blank; description optional (empty -> not sent); text is trimmed |
| Edit Profile | username non-empty after trim; duplicate username -> the backend's HTTP 500 is shown as "Ez a felhasználónév már foglalt" |
| Create/Edit Schedule, Add Progress | see above |

Backend error messages are shown as they come for auth (`AuthRepository.parseErrorMessage` reads `{statusCode, message}`,
falls back to the HTTP status text) and via `toUserMessage(fallback)` elsewhere; network errors show the exception text.

**How does the category icon work?**
The backend category has an `iconUrl` such as `/icons/run.svg`. `categoryIconRes` takes the file name and maps `gym`, `read`,
`code`, `water`, `write`, `run` to the local drawables (`ic_gym` ...); anything else shows `ic_other`. Categories themselves
come from `GET /habit/categories` (nothing is hard-coded except this mapping).

**How is the profile picture handled?**
Pick from the gallery -> `downscaleToJpeg`: decode with `inSampleSize`, scale so the longest side is at most 512 px, fix
the EXIF rotation, compress to JPEG quality 85 -> multipart upload (`POST /profile/upload-profile-image`). The backend
returns/stores it as base64; `bindAvatar` decodes it off the main thread (display size capped at 1024 px) and shows a
tinted profile icon when there is no image or it cannot be decoded.

**What are the recurring code patterns (so I recognise them)?**
- **One-shot events**: the ViewModel sets a Boolean/object LiveData (`saved`, `deleted`, `scheduleCreated`, `createdHabit`,
  `loggedOut`); the Fragment navigates and then calls the matching `onXHandled()` / `clear...()` so a rotation does not
  navigate twice.
- **Double-submit guard**: save functions start with `if (_isLoading.value == true) return`, and the buttons are disabled
  while loading.
- **Rotation safety**: selected values (habit, category, repeat option, date, time, partners) live in the ViewModel, not in
  the views; text fields get their initial value once (`consumeInitialNotes`, `initialUsername`).
- **Errors**: ViewModel catches, rethrows `CancellationException`, puts a message in `errorMessage`; the Fragment shows a
  Toast and clears it.
- **Data refresh**: Home, Details and Profile reload in `onViewCreated`, so they are fresh after returning from another screen.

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

## 5. Running the backend (Docker)

The NestJS backend lives in `../lab1/Progress---habit-tracker` and runs as three containers: `backend` (API, port
8080), `db` (Postgres 17, host port 5433) and `redis` (port 6379). Its config is in that folder's `.env`.

- **Start (normal case, containers already exist):**
  ```bash
  cd ../lab1/Progress---habit-tracker
  docker compose start          # or: docker start progress---habit-tracker-db-1 progress---habit-tracker-redis-1 progress---habit-tracker-backend-1
  ```
- **First time / containers deleted:** `docker compose up -d --build` in the same folder (builds the image, creates
  the containers and the `pgdata` volume).
- **Check it is up** (give it ~5–10 s after starting): `docker ps` shows all three as `Up`;
  `curl http://localhost:8080/health` returns 200; Swagger UI: `http://localhost:8080/api`.
- **Logs:** `docker logs -f progress---habit-tracker-backend-1`. The "Firebase disabled" warning is harmless
  (push notifications only).
- **Stop:** `docker compose stop` in the backend folder (or `docker stop` with the three names).
- **Careful:** `docker compose down -v` deletes the `pgdata` volume, i.e. the whole database including the demo
  account. Use `stop`, or `down` without `-v`.

## 6. Running the app on a real phone (Honor 90 5G)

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
   e.g. `"http://192.168.1.237:8080/"` (the value at the time of writing; keep the trailing slash). The IP changes between networks, so check it before
   every demo. If a firewall is on, allow port 8080.
6. **Start the backend:** see section 5 (`docker compose start` in `../lab1/Progress---habit-tracker`).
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
