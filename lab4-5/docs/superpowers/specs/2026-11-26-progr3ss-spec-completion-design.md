# Progr3ss – finish all non-optional spec requirements (design)

Date: 2026-11-26 · Project: `lab4-5` (Android, Kotlin, Fragments + XML)

## Intent
University lab project. `app/docs/project_specification.pdf` (+ slides `Progr3ss.pptx.pdf`) is what gets graded. Implement every **non-optional** requirement that is still missing, on top of the existing lab4–lab7 code, without running the app (build/lint only).

## Goals
- Every non-optional screen/feature of the spec works against the real NestJS backend (`../lab1/Progress---habit-tracker`).
- New code follows the existing structure: `network/` (Retrofit + models), `repository/`, `ui/<feature>/` (Fragment + ViewModel), `utils/`, `nav_graph.xml`.
- A short `PROJECT_GUIDE.md` (code map + FAQ) at the end.

## Non-goals (explicitly out)
- Optional items: Google auth, Reset/Forgot password screen + link, AI assistant screen, partners on **Create** Schedule.
- Mockup extras not in the spec: Reminders toggle, Morning/Afternoon/Night grouping, Assistant bottom-nav tab.
- App-wide restyle to the mockups' dark navy/purple look (user chose "structure only").
- Mid-session token refresh on 401 (startup refresh only).
- Tests (the user removed test sources and test dependencies on purpose).
- Git commits.

## Anti-goals
- Running the emulator/device in any form (`emulator`, `adb`, `installDebug`, `connected*`). Crashes the user's laptop.
- Breaking existing lab flows (login → home, add habit → create schedule, bottom nav).
- Sending fields the backend does not whitelist (`forbidNonWhitelisted` → 400).

## Constraints
- UI text + code comments in Hungarian; strings in resources.
- Current theme stays (`Theme.Material3.DayNight.NoActionBar`); new screens follow the mockups' **structure** (cards, status icons, progress bars, element order).
- No new libraries unless unavoidable (Photo Picker comes from androidx.activity, already on the classpath via appcompat; images decoded with `BitmapFactory`).
- kotlinx.serialization with `explicitNulls = false` → null fields are omitted from requests (good for PATCH).
- `LocalDateTimeAdapter`: responses UTC → local; requests local → UTC `...Z`.

## Approaches
1. **Extend the existing layered pattern (chosen).** One Fragment + ViewModel per screen, repositories wrap Retrofit, new nav destinations/actions. Consistent with lab code; graders see the same architecture everywhere.
2. Shared activity-scoped ViewModel for schedule state between Details/Edit — fewer re-fetches, but breaks the per-screen pattern used in all labs. Dropped.
3. OkHttp `Authenticator` refreshing tokens on any 401 — more robust, more code; spec only describes startup auto-login, tokens live 7 days. Dropped.

## Backend facts that shape the design (verified in backend source)
- No global prefix; all routes need `Authorization: Bearer <accessToken>` except signin/signup/refresh.
- `POST /auth/local/refresh`: header `Authorization: Bearer <refreshToken>`, returns bare `{ accessToken, refreshToken }` and stores the new refresh hash (always save the new pair; old tokens may keep working because bcrypt only compares 72 bytes). Access 7d, refresh 30d.
- `POST /auth/local/logout`: needs **access** token, nulls the stored refresh hash.
- `GET /schedule/{id}`: owner or participant; returns habit (+category), `progress[]`, `participants[] {id,name,email,profile_image}`, `notes`, `type` (`custom|recurring`), `is_participant_only`. For a participant-only viewer the backend filters `participants[]` down to the viewer only.
- `PATCH /schedule/{id}` recalculates nothing (start/end/duration are stored as sent). Null fields are dropped by our JSON config, so a field can't be cleared with null: clearing notes = send `""`.
- `PATCH /schedule/{id}` (owner only): optional `start_time, end_time, duration_minutes, status ('Planned'|'Completed'|'Skipped'), date, is_custom, participantIds (user ids), notes`. **Empty/absent `participantIds` leaves participants unchanged** → the last partner cannot be removed.
- `DELETE /schedule/{id}` (owner only): actually returns 200 with empty body (Swagger says 204). Use `Response<Unit>`.
- `POST /schedule/recurring/weekdays`: `habitId, start_time, daysOfWeek, numberOfWeeks (>=1, default 4)`, optional `duration_minutes, end_time, participantIds, notes`. **No `is_custom` field** (would 400). DTO docs say 1=Mon..7=Sun, but the service matches with JS `getDay()` (0=Sun..6=Sat, `schedule.service.ts:408-409`) → send Mon..Sat as 1..6 and **Sunday as 0**. Backend is not changed.
- `POST /progress` (schedule owner only): `scheduleId, date` required; optional `logged_time (int >=0), notes (<=255), is_completed`. `is_completed=true` sets schedule status to `Completed`. No GET for progress (it comes inside `GET /schedule/{id}`).
- `GET /schedule`: all schedules of the user (with habit + progress) — used for profile percentages.
- `GET /habit/user/{userId}`: habits of a user (userId = `SessionManager.userId`, the **user** id).
- `GET /profile`: `{ id, email, username, description, profileImageUrl, profileImageBase64, ... }`. The image is stored as bytes; `profileImageBase64` is how to show it.
- `PATCH /profile` `{ username }`: returns a raw entity (not the DTO) → ignore body, re-fetch with `GET /profile`. `username` is unique; a taken name gives HTTP 500 with a raw Postgres message.
- `POST /profile/upload-profile-image`: multipart field `profileImage`; returns profile DTO; no size limit server-side.
- `GET /users`: all users `{ id, email, auth_provider, profile { username, ... } }` — partner picker source. Includes every user's `profileImageBase64`, so the response can be large (accepted).

## Design per feature

### 0. Foundation (network, repositories, navigation, shared helpers)
- `ApiService` (authenticated client) additions:
  `GET schedule/{id}`, `PATCH schedule/{id}`, `DELETE schedule/{id}` (`Response<Unit>`), `POST schedule/recurring/weekdays`, `GET schedule`, `POST progress`, `GET habit/user/{userId}`, `GET profile`, `PATCH profile` (`Response<Unit>`), multipart `POST profile/upload-profile-image`, `GET users`, `POST auth/local/logout` (`Response<Unit>`).
- `AuthApi` (no interceptor): `POST auth/local/refresh` with `@Header("Authorization")` → `Response<TokensDto>`.
- New request models: `UpdateScheduleRequest` (all nullable), `CreateWeekdayScheduleRequest`, `CreateProgressRequest`, `UpdateProfileRequest(username)`. Reuse existing `ScheduleResponse`, `ProgressResponseDto`, `ParticipantDto`, `HabitResponse`, `ProfileDto`, `UserDto`, `TokensDto`.
- Repositories (same style as now: suspend, throw on error, callers use `toUserMessage`):
  `ScheduleRepository` + `getSchedule, updateSchedule, deleteSchedule, createWeekdaySchedule, getAllSchedules, createProgress`; `HabitRepository` + `getHabitsByUser`; new `ProfileRepository` (`getProfile, updateUsername, uploadProfileImage, getUsers, logout`); `AuthRepository` + `refresh(refreshToken): Result<TokensDto>`.
- `utils/ScheduleUi.kt` (`categoryIconRes`, plus `formatTimeRange`, `statusIconRes`, `statusLabelRes`): move the iconUrl → drawable mapping out of `HomeScheduleAdapter` so Home, Details, Profile, AddHabit share it.
- Status drawables: done (green check), planned (empty circle), skipped (red X).
- `nav_graph.xml`: destinations `scheduleDetailsFragment` (arg `scheduleId: long`), `editScheduleFragment` (arg `scheduleId: long`), `editProfileFragment`; actions home→details, details→editSchedule, createSchedule→addHabit, profile→addHabit, profile→editProfile, profile→login (popUpTo `nav_graph` inclusive). Bottom nav stays visible on new screens (current default).

### 1. Splash / auto-login
On cold start keep the existing splash animation until the auth check finishes. If a refresh token is stored → `refresh` → on success save the new token pair (rotation!) and start at Home; on any failure (401/403/network) clear the session and start at Login. No refresh token → Login. On recreation (`savedInstanceState != null`) keep today's synchronous start-destination logic. Replaces the `delay(1500L)` placeholder.

### 2. Register – password confirmation
Add a "Jelszó megerősítése" field. On mismatch both password fields get `TextInputLayout.error` (red border + hint text "A jelszavak nem egyeznek"); errors clear when the user edits either field. Registration is not sent while they differ. Rest of the flow unchanged (success → Home).

### 3. Home – status + open details
Each row shows a status icon at the end (Completed / Planned / Skipped). Tapping a row opens Schedule Details with its id. List still loads on view creation, so returning from Details/Edit/Delete refreshes it.

### 4. Create Schedule
- "Új szokás létrehozása" button under the habit picker → Add Habit. When Add Habit was opened from Create Schedule, after saving it returns (`popBackStack`) and hands the new habit id back via `previousBackStackEntry.savedStateHandle`; Create Schedule reloads habits and preselects it. Add Habit opened from Home/Profile keeps today's behaviour (save → Create Schedule with `habitId`).
- "Mégse" button → `navigateUp()` (discard).
- New repeat option "Egyéni napok": day-of-week chips (H, K, Sze, Cs, P, Szo → 1..6, V → 0, see backend facts) + number of weeks (default 4, 1..52) → `POST /schedule/recurring/weekdays` (no `is_custom`). Needs ≥1 day selected. Date field hidden like other repeating options.

### 5. Add Habit – category by icon
Category choice shows icons: single-selection chips (icon + name) built from `GET /habit/categories`, using `categoryIconRes` (utils/ScheduleUi.kt). Validation/flow otherwise unchanged.

### 6. Schedule Details (new: `ui/schedule/ScheduleDetailsFragment` + `ScheduleDetailsViewModel`)
Loads `GET /schedule/{id}`. Top to bottom:
- Header card: category icon, habit name, time "HH:mm – HH:mm" (end = `end_time` or start + duration), status label.
- Info rows: duration (perc), repeat (`custom` → Egyszeri, `recurring` → Ismétlődő), partners (names, read-only; hidden when empty or when `is_participant_only`), habit description and goal.
- Progress bar + %: `Completed` → 100%; otherwise `min(100, Σ logged_time / duration_minutes)`; no duration → 0%.
- Notes card with "Jegyzet szerkesztése" (Edit Notes, §8).
- "Haladás rögzítése" button → Add Progress dialog (§7).
- "Legutóbbi aktivitás": progress entries, newest first (date, logged minutes, completed/not icon, note).
- Options menu (toolbar): "Szerkesztés" → Edit Schedule; "Törlés" → Delete (§9).
- If `is_participant_only`: hide edit/delete menu items, notes edit and add-progress (backend rejects non-owners).

### 7. Add Progress (dialog on Schedule Details)
Material dialog with: logged minutes (number, optional, ≥0), notes (optional, max 255), "Teljesítve" checkbox. Save → `POST /progress` (`date` = today `YYYY-MM-DD`) → reload details (status may flip to Completed).

### 8. Edit Notes (inline on Schedule Details)
Notes text ↔ edit mode (text field + "Mentés"/"Mégse"). Save → `PATCH /schedule/{id}` with only `notes` (empty text is sent as `""` so a note can be cleared) → update view.

### 9. Delete Schedule
Options menu "Törlés" → confirm dialog ("Biztosan törlöd ezt az ütemezést? A művelet nem vonható vissza.", Mégse / Törlés) → `DELETE /schedule/{id}` → Toast → back to Home.

### 10. Edit Schedule (new: `ui/schedule/EditScheduleFragment` + `EditScheduleViewModel`)
Loads `GET /schedule/{id}`, pre-fills:
- Start time, end time, duration (perc, 1..1440) are kept consistent: end = start + duration. Changing start or duration moves end; changing end recalculates duration (end must be after start, same day). Keep the schedule's own date. PATCH always sends `start_time`, `end_time` and `duration_minutes` together.
- Status: three-way toggle Tervezett / Kihagyva / Teljesítve → `Planned / Skipped / Completed`.
- Partners: search field over `GET /users` (exclude self; show username + email); chosen partners as removable chips. Because of the backend limit, removing **all** partners from a schedule that had some is blocked with a clear message.
- Notes.
- "Mentés" → `PATCH /schedule/{id}` with the edited fields → back to Details.

### 11. Profile (rework `ui/profile/ProfileFragment` + `ProfileViewModel`)
- Card: avatar (`profileImageBase64` → Bitmap, else placeholder), username, email, "Profil szerkesztése" → Edit Profile.
- "Szokásaim": `GET /habit/user/{userId}` + `GET /schedule`; per habit: icon, name, progress bar, % = completed schedules / all schedules of that habit (0% if none).
- "+ Új szokás" → Add Habit.
- "Kijelentkezés" → confirm dialog → `POST /auth/local/logout` (best effort, failure ignored) → clear session → Login with cleared back stack.
- Existing "Vissza a főoldalra" button and Home's overflow logout stay as they are.

### 12. Edit Profile (new: `ui/profile/EditProfileFragment` + `EditProfileViewModel`)
- Shows avatar, email (read-only), username (editable, required).
- "Kép kiválasztása" → Photo Picker (images only) → downscale to max 512 px JPEG (keeps the base64 profile payload small) → upload immediately → show the new image.
- "Mentés" → `PATCH /profile { username }` → update `SessionManager` username → back to Profile. HTTP 500 here → Hungarian "Ez a felhasználónév már foglalt" instead of the raw server text.

## Decided by the user
- Partners only on Edit Schedule (Details shows them read-only; Create has none).
- New screens: mockup structure on the current theme, no restyle.
- Forgot password link + Reset Password screen skipped (treated as optional).

## Calls made by me (check while reading)
- Other optional items skipped (Google auth, AI assistant, partners on Create).
- Add Progress is a dialog, not a separate screen.
- Profile % = completed / all schedules per habit (no stats endpoint exists).
- Startup-only token refresh; refresh failure of any kind → Login.
- Category picker becomes icon chips (spec: "choosing an icon").
- Profile image downscaled before upload.
- Sunday sent as 0 to the weekdays endpoint (matches the real backend logic).
- Edit Schedule keeps end = start + duration.
- Home FAB keeps opening Add Habit; Create Schedule stays in the Home menu (existing lab behaviour).
- No tests, no commits.

## Left to the builder
- Exact layouts/view ids, whether recent-activity rows use RecyclerView or inflated rows, dialog implementation details, string wording beyond the ones above.
- Verification: `./gradlew assembleDebug` and `./gradlew lintDebug` only.
