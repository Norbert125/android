# Progr3ss Spec Completion Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement every missing non-optional requirement of `app/docs/project_specification.pdf` in the existing Fragment-based Progr3ss app.

**Architecture:** Extend the existing layers: Retrofit endpoints in `network/ApiService.kt` / `network/AuthApi.kt`, suspend repositories in `repository/` that throw on error, one Fragment + ViewModel (LiveData) per screen in `ui/<feature>/` with a `…ViewModelFactory` declared in the Fragment file (pattern of `ui/home/HomeFragment.kt:29-41`), destinations in `res/navigation/nav_graph.xml`.

**Tech Stack:** Kotlin, Fragments + XML + ViewBinding, Navigation Component, ViewModel/LiveData, Retrofit + kotlinx.serialization, Material3 components, java.time (desugared).

**Spec:** `docs/superpowers/specs/2026-11-26-progr3ss-spec-completion-design.md` (read it; this plan only adds names, files and order).

## Global Constraints

- NEVER run `emulator`, `adb`, `avdmanager`, `installDebug`, `connectedAndroidTest`, `connectedCheck`. Verification = `./gradlew assembleDebug` (and `lintDebug` in Task 9) from `/home/norbert/Desktop/projects/android/lab4-5`.
- No new Gradle dependencies. No tests (the user removed test sources/deps on purpose). No git commits.
- UI text in Hungarian, in string resources. Code comments in Hungarian, only for the "why".
- Shared resource files (`values/strings.xml`, `values/colors.xml`, `nav_graph.xml`, `ApiService.kt`, models) are edited **only in Task 1**. Tasks 2–8 put their strings in their own file `res/values/strings_<task>.xml` (names given per task) and do not touch other tasks' files.
- Package root: `app/src/main/java/com/example/progr3ssapp/` (written `PKG/` below). Resources: `app/src/main/res/` (`RES/`).
- Repositories throw on error; ViewModels catch and map with `Throwable.toUserMessage(fallback)` (`PKG/network/ApiErrorMessage.kt`). Endpoints returning `Response<Unit>` must throw `HttpException(response)` when `!isSuccessful`.
- Backend quirks to respect: weekdays endpoint gets Sunday as `0` and no `is_custom`; PATCH ignores nulls (clear notes with `""`); last partner can't be removed; `PATCH /profile` duplicate username → HTTP 500.
- Observe LiveData with `viewLifecycleOwner`; null `_binding` in `onDestroyView` (existing pattern). Disable the save button / show progress while a request runs.

## Review Focus

1. Backend unreachable or token rejected at startup → app lands on Login within the network timeout; splash never hangs, no crash (Task 2: check every refresh outcome path ends in `setGraph`).
2. Schedule with null `start_time` / `end_time` / `duration_minutes` / `habit` → Home, Details and Edit render fallbacks ("Nincs időpont", "–"), no `!!` crash (Tasks 4, 6, 7).
3. Participant-only schedule (`isParticipantOnly == true`) → Details shows no edit/delete/notes-edit/add-progress/partners UI (Task 6).
4. User leaves a screen while a request is in flight → no binding access after `onDestroyView` (all UI tasks: observers bound to `viewLifecycleOwner` only).
5. Photo picker cancelled (null Uri) or a huge photo chosen → nothing happens / downscaled ≤512 px JPEG is uploaded, no OOM (Task 8: decode with `inSampleSize`).

---

### Task 1: Foundation – network, repositories, shared helpers, navigation

**Files:**
- Modify: `PKG/network/models/HabitAndScheduleModels.kt`, `PKG/network/ApiService.kt`, `PKG/network/AuthApi.kt`, `PKG/network/AuthRepository.kt`, `PKG/repository/ScheduleRepository.kt`, `PKG/repository/HabitRepository.kt`, `PKG/ui/home/HomeScheduleAdapter.kt` (only: replace `iconFor`/`formatTime` with the new utils), `RES/navigation/nav_graph.xml`, `RES/values/strings.xml`, `RES/values/colors.xml`
- Create: `PKG/network/models/UpdateProfileRequest.kt`, `PKG/repository/ProfileRepository.kt`, `PKG/utils/ScheduleUi.kt`, `RES/drawable/ic_status_completed.xml`, `RES/drawable/ic_status_planned.xml`, `RES/drawable/ic_status_skipped.xml`

**Interfaces – Produces (exact names every later task uses):**
- Models (in `HabitAndScheduleModels.kt`, `@Serializable`, snake_case via `@SerialName` like existing ones):
  - `UpdateScheduleRequest(startTime: LocalDateTime? = null ["start_time"], endTime: LocalDateTime? = null ["end_time"], durationMinutes: Int? = null ["duration_minutes"], status: String? = null, participantIds: List<Long>? = null, notes: String? = null)`
  - `CreateWeekdayScheduleRequest(habitId: Long, startTime: LocalDateTime ["start_time"], durationMinutes: Int? = null ["duration_minutes"], daysOfWeek: List<Int>, numberOfWeeks: Int, notes: String? = null)` — no `is_custom`, no `participantIds`.
  - `CreateProgressRequest(scheduleId: Long, date: String, loggedTime: Int? = null ["logged_time"], notes: String? = null, isCompleted: Boolean? = null ["is_completed"])`
  - `object ScheduleStatus { const val PLANNED = "Planned"; const val COMPLETED = "Completed"; const val SKIPPED = "Skipped" }`
  - `UpdateProfileRequest(username: String)` (own file).
- `ApiService` (suspend): `getSchedule(@Path("id") id: Long): ScheduleResponse` `GET schedule/{id}`; `updateSchedule(id: Long, @Body request: UpdateScheduleRequest): ScheduleResponse` `PATCH schedule/{id}`; `deleteSchedule(id: Long): Response<Unit>` `DELETE schedule/{id}`; `createWeekdaySchedule(@Body request: CreateWeekdayScheduleRequest): List<ScheduleResponse>` `POST schedule/recurring/weekdays`; `getAllSchedules(): List<ScheduleResponse>` `GET schedule`; `createProgress(@Body request: CreateProgressRequest): ProgressResponseDto` `POST progress`; `getHabitsByUser(@Path("userId") userId: Long): List<HabitResponse>` `GET habit/user/{userId}`; `getProfile(): ProfileDto` `GET profile`; `updateProfile(@Body request: UpdateProfileRequest): Response<Unit>` `PATCH profile`; `@Multipart uploadProfileImage(@Part profileImage: MultipartBody.Part): ProfileDto` `POST profile/upload-profile-image`; `getUsers(): List<UserDto>` `GET users`; `logout(): Response<Unit>` `POST auth/local/logout`.
- `AuthApi`: `refresh(@Header("Authorization") authorization: String): Response<TokensDto>` `POST auth/local/refresh`.
- `AuthRepository.refresh(refreshToken: String): Result<TokensDto>` — sends `"Bearer $refreshToken"`; failure when not successful or either token is null/blank (generalise the private `requireBody` to `Response<T>` if needed).
- `ScheduleRepository`: `getSchedule(id: Long): ScheduleResponse`, `updateSchedule(id: Long, request: UpdateScheduleRequest): ScheduleResponse`, `deleteSchedule(id: Long)`, `createWeekdaySchedule(request: CreateWeekdayScheduleRequest): List<ScheduleResponse>`, `getAllSchedules(): List<ScheduleResponse>`, `createProgress(request: CreateProgressRequest): ProgressResponseDto`.
- `HabitRepository.getHabitsByUser(userId: Long): List<HabitResponse>`.
- `ProfileRepository(context: Context)` (same construction as `HabitRepository`): `getProfile(): ProfileDto`, `updateUsername(username: String)`, `uploadProfileImage(jpegBytes: ByteArray): ProfileDto` (part name `profileImage`, filename `profile.jpg`, media type `image/jpeg`), `getUsers(): List<UserDto>`, `logout()`.
- `PKG/utils/ScheduleUi.kt` (top-level functions):
  - `@DrawableRes fun categoryIconRes(category: HabitCategory?): Int` — moved verbatim from `HomeScheduleAdapter.iconFor`.
  - `fun formatTimeRange(start: LocalDateTime?, end: LocalDateTime?, durationMinutes: Int?): String?` — moved from `HomeScheduleAdapter.formatTime` logic ("HH:mm – HH:mm", end falls back to start + duration, null when no start).
  - `@DrawableRes fun statusIconRes(status: String?): Int` → `ic_status_completed` / `ic_status_skipped` / `ic_status_planned` (default).
  - `@StringRes fun statusLabelRes(status: String?): Int` → `R.string.status_completed` / `status_skipped` / `status_planned`.
- Strings in `strings.xml`: `title_schedule_details` "Ütemezés részletei", `title_edit_schedule` "Ütemezés szerkesztése", `title_edit_profile` "Profil szerkesztése", `status_planned` "Tervezett", `status_completed` "Teljesítve", `status_skipped` "Kihagyva".
- Colors: `status_completed` `#2E7D32`, `status_skipped` `#C62828`, `status_planned` `#9E9E9E` (used as vector tints).
- `nav_graph.xml` (no `tools:layout`, classes are created by later tasks):
  - `scheduleDetailsFragment` → `com.example.progr3ssapp.ui.schedule.ScheduleDetailsFragment`, label `@string/title_schedule_details`, argument `scheduleId` (`long`), action `action_scheduleDetailsFragment_to_editScheduleFragment`.
  - `editScheduleFragment` → `com.example.progr3ssapp.ui.schedule.EditScheduleFragment`, label `@string/title_edit_schedule`, argument `scheduleId` (`long`).
  - `editProfileFragment` → `com.example.progr3ssapp.ui.profile.EditProfileFragment`, label `@string/title_edit_profile`.
  - Actions: `action_homeFragment_to_scheduleDetailsFragment`, `action_createScheduleFragment_to_addHabitFragment`, `action_profileFragment_to_addHabitFragment`, `action_profileFragment_to_editProfileFragment`, `action_profileFragment_to_loginFragment` (popUpTo `@id/nav_graph` inclusive, launchSingleTop — same as the existing home→login action).

- [ ] **Step 1:** Add the models, endpoints and repository functions above.
- [ ] **Step 2:** Create `ScheduleUi.kt`, the three status vector drawables (24dp, tinted with the new colors), strings, colors; make `HomeScheduleAdapter` call `categoryIconRes`/`formatTimeRange` instead of its private copies (no other Home changes).
- [ ] **Step 3:** Add the nav destinations/actions above.
- [ ] **Step 4:** Run `./gradlew assembleDebug` → `BUILD SUCCESSFUL`.

---

### Task 2: Splash auto-login with token refresh

**Files:** Modify `PKG/MainActivity.kt` (only).
**Consumes:** `AuthRepository.refresh`, `SessionManager.saveSession/clear/refreshToken/userId/email/username`.

- [ ] **Step 1:** Cold start (`savedInstanceState == null`): keep `isLoading = true` (splash stays), launch in `lifecycleScope`: no refresh token → `clear()` → start `loginFragment`; else `refresh()` → success: `saveSession(new access, new refresh, userId, email, username)` → start `homeFragment`; failure → `clear()` → start `loginFragment`. Then `setGraph` with that start destination and set `isLoading = false`. Remove `delay(1500L)`.
- [ ] **Step 2:** Recreation (`savedInstanceState != null`): keep today's synchronous `isLoggedIn` start-destination logic. Make sure nothing reads `navController.graph` before `setGraph` ran (bottom-nav/action-bar setup only registers listeners).
- [ ] **Step 3:** `./gradlew assembleDebug` → success.

---

### Task 3: Register password confirmation

**Files:** Modify `RES/layout/fragment_register.xml`, `PKG/ui/auth/RegisterFragment.kt`, `PKG/ui/auth/RegisterViewModel.kt` (only if needed). Create `RES/values/strings_auth.xml`.

- [ ] **Step 1:** Add `til_password_confirm` / `et_password_confirm` under the password field (hint `hint_password_confirm` "Jelszó megerősítése", `password_toggle`, same style).
- [ ] **Step 2:** On register click, if password ≠ confirmation: set `tilPassword.error` and `tilPasswordConfirm.error` to `error_password_mismatch` "A jelszavak nem egyeznek" (red border + text), do not call `register()`. Clear both errors in `doAfterTextChanged` of either field.
- [ ] **Step 3:** `./gradlew assembleDebug` → success.

---

### Task 4: Home – status icon and open details

**Files:** Modify `RES/layout/item_home_schedule.xml`, `PKG/ui/home/HomeScheduleAdapter.kt`, `PKG/ui/home/HomeFragment.kt`. Create `RES/values/strings_home.xml` (only if a new string is needed).
**Consumes:** `statusIconRes`, `statusLabelRes`, `action_homeFragment_to_scheduleDetailsFragment`.

- [ ] **Step 1:** Add `ivStatus` (24dp ImageView, end of row); bind `statusIconRes(item.status)` and `contentDescription = getString(statusLabelRes(item.status))`.
- [ ] **Step 2:** Constructor `HomeScheduleAdapter(private val onItemClick: (ScheduleResponse) -> Unit)`; row click calls it. `HomeFragment` navigates with `navigateSafely(R.id.action_homeFragment_to_scheduleDetailsFragment, bundleOf("scheduleId" to item.id))`.
- [ ] **Step 3:** `./gradlew assembleDebug` → success.

---

### Task 5: Create Schedule (new habit, cancel, custom weekdays) + Add Habit (icon chips, return result)

**Files:** Modify `RES/layout/fragment_create_schedule.xml`, `PKG/ui/schedule/CreateScheduleFragment.kt`, `PKG/ui/schedule/CreateScheduleViewModel.kt`, `RES/layout/fragment_add_habit.xml`, `PKG/ui/habit/AddHabitFragment.kt`, `PKG/ui/habit/AddHabitViewModel.kt` (only if needed). Create `RES/values/strings_create.xml`.
**Consumes:** `CreateWeekdayScheduleRequest`, `ScheduleRepository.createWeekdaySchedule`, `categoryIconRes`, `action_createScheduleFragment_to_addHabitFragment`.
**Produces:** `AddHabitFragment.NEW_HABIT_ID_KEY = "newHabitId"` (companion const).

- [ ] **Step 1 (new habit):** `btnNewHabit` (TextButton "Új szokás létrehozása") under `tilHabit` → `navigateSafely(action_createScheduleFragment_to_addHabitFragment)`. CreateSchedule observes `findNavController().currentBackStackEntry?.savedStateHandle?.getLiveData<Long>(NEW_HABIT_ID_KEY)` → `viewModel.reloadHabits(selectHabitId: Long)` (reloads `GET /habit`, preselects that id), then removes the key.
- [ ] **Step 2 (Add Habit return):** on habit created: if `previousBackStackEntry?.destination?.id == R.id.createScheduleFragment` → put id into `previousBackStackEntry.savedStateHandle[NEW_HABIT_ID_KEY]` and `popBackStack()`; otherwise keep today's navigation to Create Schedule.
- [ ] **Step 3 (cancel):** `btnCancel` "Mégse" next to the save button → `findNavController().navigateUp()`.
- [ ] **Step 4 (custom weekdays):** `RepeatOption.CUSTOM_DAYS` (label "Egyéni napok", pattern `null`). When selected: show `cgDays` (multi-select FilterChips H, K, Sze, Cs, P, Szo, V → values 1, 2, 3, 4, 5, 6, **0**) and `tilWeeks`/`etWeeks` (number, default 4); hide date and repeat-days fields. `createSchedule(...)` gains the selected days + weeks text; validation: no day → "Válassz legalább egy napot"; weeks ∉ 1..52 → "A hetek száma 1 és 52 között legyen". Request: `CreateWeekdayScheduleRequest(habitId, LocalDateTime.of(LocalDate.now(), time), duration, days, weeks, notes)`. Empty response list → error "A választott napokra nem jött létre ütemezés".
- [ ] **Step 5 (category icons):** replace the category dropdown in Add Habit with `cgCategories` (ChipGroup, `singleSelection`, `selectionRequired`); one Chip per category from `GET /habit/categories`: text = name, `chipIcon` = `categoryIconRes(category)`; checking a chip calls `onCategorySelected(category)`.
- [ ] **Step 6:** `./gradlew assembleDebug` → success.

---

### Task 6: Schedule Details + Add Progress + Edit Notes + Delete

**Files:** Create `PKG/ui/schedule/ScheduleDetailsFragment.kt` (with `ScheduleDetailsViewModelFactory`), `PKG/ui/schedule/ScheduleDetailsViewModel.kt`, `RES/layout/fragment_schedule_details.xml`, `RES/layout/dialog_add_progress.xml`, `RES/menu/schedule_details_menu.xml`, `RES/values/strings_details.xml` (+ a row layout if a RecyclerView is used).
**Consumes:** `ScheduleRepository.getSchedule/updateSchedule/deleteSchedule/createProgress`, `UpdateScheduleRequest`, `CreateProgressRequest`, `categoryIconRes`, `formatTimeRange`, `statusIconRes`, `statusLabelRes`, `ScheduleStatus`, `action_scheduleDetailsFragment_to_editScheduleFragment`, nav arg `scheduleId`.

- [ ] **Step 1 (VM):** `ScheduleDetailsViewModel(repository: ScheduleRepository, scheduleId: Long)`; LiveData `schedule: LiveData<ScheduleResponse?>`, `isLoading`, `errorMessage: LiveData<String?>`, `deleted: LiveData<Boolean>`; functions `load()`, `saveNotes(text: String)` (PATCH `UpdateScheduleRequest(notes = text)`, `""` allowed, then reload), `addProgress(loggedMinutes: Int?, notes: String?, completed: Boolean)` (POST with `date = LocalDate.now().toString()`, then reload), `delete()`. Top-level `fun completionPercent(schedule: ScheduleResponse): Int` = 100 if status `Completed`; else if `durationMinutes` > 0 → `min(100, Σ loggedTime * 100 / durationMinutes)`; else 0.
- [ ] **Step 2 (layout/binding):** per spec §6: header card (icon, habit name, `formatTimeRange`, status label+icon), info rows (duration "%d perc", repeat from `type`: `custom` → "Egyszeri", else "Ismétlődő", partners = participant names joined, description, goal; rows with no value hidden), `LinearProgressIndicator` + "%d%%", notes card, `btnAddProgress` "Haladás rögzítése", "Legutóbbi aktivitás" list (progress sorted by `createdAt` desc: date-time "yyyy.MM.dd HH:mm", "%d perc", completed/not icon, note; empty → "Még nincs rögzített haladás"). Load on `onViewCreated`.
- [ ] **Step 3 (edit notes):** `btnEditNotes` "Jegyzet szerkesztése" switches the notes card to `tilNotesEdit` + `btnSaveNotes` "Mentés" / `btnCancelNotes` "Mégse"; save → `saveNotes`, cancel → back to text.
- [ ] **Step 4 (add progress):** `MaterialAlertDialogBuilder` with `dialog_add_progress.xml` (`etLoggedMinutes` number, `etProgressNotes` maxLength 255, `cbCompleted` "Teljesítve"); "Mentés" → minutes blank → null, else must be 0..1440 (Toast "Az idő 0 és 1440 perc között legyen") → `addProgress`.
- [ ] **Step 5 (menu + delete):** `MenuProvider` with `schedule_details_menu.xml`: `action_edit_schedule` "Szerkesztés" → `navigateSafely(action_scheduleDetailsFragment_to_editScheduleFragment, bundleOf("scheduleId" to id))`; `action_delete_schedule` "Törlés" → dialog title "Ütemezés törlése", message "Biztosan törlöd ezt az ütemezést? A művelet nem vonható vissza.", "Mégse" / "Törlés" → `delete()` → on `deleted` Toast "Ütemezés törölve" + `navigateUp()`.
- [ ] **Step 6 (participant-only):** when `isParticipantOnly`: hide both menu items (`invalidateMenu` after load), `btnEditNotes`, `btnAddProgress`, partners row.
- [ ] **Step 7:** `./gradlew assembleDebug` → success.

---

### Task 7: Edit Schedule (time/duration/status/partners/notes)

**Files:** Create `PKG/ui/schedule/EditScheduleFragment.kt` (with `EditScheduleViewModelFactory`), `PKG/ui/schedule/EditScheduleViewModel.kt`, `RES/layout/fragment_edit_schedule.xml`, `RES/values/strings_edit_schedule.xml`.
**Consumes:** `ScheduleRepository.getSchedule/updateSchedule`, `ProfileRepository.getUsers`, `SessionManager.userId`, `UpdateScheduleRequest`, `ScheduleStatus`, nav arg `scheduleId`.

- [ ] **Step 1 (VM):** `EditScheduleViewModel(scheduleRepository, profileRepository, scheduleId: Long, currentUserId: Long)`. Loads schedule + users (excluding `currentUserId`). Holds `date: LocalDate` (= schedule `startTime.toLocalDate()`, fallback `LocalDate.now()`), `start: LocalTime`, `durationMinutes: Int` (fallback: minutes between start and end, else 30), `status`, `partners: List<UserDto>` (initial = users whose id is in `participants`), `hadPartnersInitially: Boolean`. Derived `end = start + duration`. `onStartChanged(t)` keeps duration; `onDurationChanged(text)` moves end; `onEndChanged(t)` → duration = minutes(start→t), error "A befejezés a kezdés után legyen" if ≤ 0.
- [ ] **Step 2 (save):** `save(durationText: String, notes: String)`: duration ∈ 1..1440 else "Az időtartam 1 és 1440 perc között legyen"; `hadPartnersInitially && partners.isEmpty()` → "Legalább egy partnernek maradnia kell (a szerver nem engedi mindet eltávolítani)". Request: `UpdateScheduleRequest(startTime = date.atTime(start), endTime = date.atTime(start).plusMinutes(duration), durationMinutes = duration, status = status, participantIds = partners.mapNotNull { it.id }.ifEmpty { null }, notes = notes)`. Success → `saved` LiveData → Toast "Ütemezés mentve" + `navigateUp()`.
- [ ] **Step 3 (UI):** time fields open `MaterialTimePicker` (24h, like Create Schedule); duration field; `MaterialButtonToggleGroup` (singleSelection, selectionRequired) Tervezett/Kihagyva/Teljesítve ↔ `ScheduleStatus`; partner `MaterialAutoCompleteTextView` (items "username (email)", picking adds) + `ChipGroup` of chosen partners with close icon (removes); notes field; `btnSave` "Mentés".
- [ ] **Step 4:** `./gradlew assembleDebug` → success.

---

### Task 8: Profile rework + Edit Profile

**Files:** Modify `PKG/ui/profile/ProfileFragment.kt`, `PKG/ui/profile/ProfileViewModel.kt`, `RES/layout/fragment_profile.xml`. Create `PKG/ui/profile/EditProfileFragment.kt` (with factory), `PKG/ui/profile/EditProfileViewModel.kt`, `RES/layout/fragment_edit_profile.xml`, `PKG/utils/ImageUtils.kt`, `RES/values/strings_profile.xml` (+ habit row layout if a RecyclerView is used).
**Consumes:** `ProfileRepository.*`, `HabitRepository.getHabitsByUser`, `ScheduleRepository.getAllSchedules`, `SessionManager`, `categoryIconRes`, `ScheduleStatus`, actions `action_profileFragment_to_addHabitFragment/_to_editProfileFragment/_to_loginFragment`.

- [ ] **Step 1 (`ImageUtils.kt`):** `fun decodeBase64Bitmap(base64: String?): Bitmap?` (null on blank/invalid); `fun downscaleToJpeg(bytes: ByteArray, maxSize: Int = 512): ByteArray` (bounds-decode, `inSampleSize`, scale longest side to ≤ `maxSize`, JPEG quality 85).
- [ ] **Step 2 (Profile VM):** switch to the factory pattern: `ProfileViewModel(profileRepository, habitRepository, scheduleRepository, sessionManager)`. `data class HabitProgress(val habit: HabitResponse, val percent: Int)`. `load()`: `getProfile()`, `getHabitsByUser(sessionManager.userId)`, `getAllSchedules()`; percent per habit = completed schedules × 100 / schedules of that habit (0 if none). `logout()`: `profileRepository.logout()` in try/catch (ignored), `sessionManager.clear()`, emit `loggedOut`. Fallback to session username/email if profile load fails.
- [ ] **Step 3 (Profile UI):** per spec §11: avatar (`decodeBase64Bitmap`, else `ic_profile`), username, email, `btnEditProfile` "Profil szerkesztése"; "Szokásaim" list (icon, name, `LinearProgressIndicator`, "%d%%"; empty → "Még nincs szokásod"); `btnAddHabit` "+ Új szokás"; `btnLogout` "Kijelentkezés" → dialog "Kijelentkezés" / "Biztosan ki szeretnél jelentkezni?" / "Mégse" / "Kijelentkezés" → `logout()` → `navigateSafely(action_profileFragment_to_loginFragment)`. Keep `btn_back_home`. Make the layout scrollable.
- [ ] **Step 4 (Edit Profile VM):** `EditProfileViewModel(profileRepository, sessionManager)`: `load()`; `saveUsername(name: String)`: blank → "Add meg a felhasználónevet"; `updateUsername`; `HttpException` with code 500 → "Ez a felhasználónév már foglalt"; success → `saveSession(access, refresh, userId, email, name)` → `saved`. `uploadImage(jpegBytes: ByteArray)` → updates `profile` LiveData.
- [ ] **Step 5 (Edit Profile UI):** avatar, email (read-only text), `tilUsername` prefilled, `btnPickImage` "Kép kiválasztása" → `registerForActivityResult(PickVisualMedia())` with `ImageOnly`; null Uri → nothing; else read bytes via `contentResolver` on `Dispatchers.IO`, `downscaleToJpeg`, `uploadImage`. `btnSave` "Mentés" → `saveUsername` → on `saved` `navigateUp()`.
- [ ] **Step 6:** `./gradlew assembleDebug` → success.

---

### Task 9: Integration build, lint, review, fixes

- [ ] **Step 1:** `./gradlew assembleDebug lintDebug` → `BUILD SUCCESSFUL`; fix errors and new lint errors (warnings only if they are real bugs).
- [ ] **Step 2:** Opus `thinker` review of the whole change against the spec PDF, the design doc and the backend source (defects only, `path:line`).
- [ ] **Step 3:** Fix confirmed defects (Sonnet `coder`), rebuild → success.

---

### Task 10: PROJECT_GUIDE.md

**Files:** Create `PROJECT_GUIDE.md` (project root), referenced from `CLAUDE.md`.

- [ ] **Step 1:** Short code map (where each screen, ViewModel, repository, network file, util, resource lives) and FAQ: architecture (single Activity + Fragments + Navigation, MVVM with ViewModel/LiveData, Repository, Retrofit/OkHttp/kotlinx.serialization), where data comes from (NestJS REST backend, `BASE_URL` in `RetrofitClient.kt`; Postgres behind it) and where it lives on the phone (only tokens + user basics in SharedPreferences `login_session`), auth/token flow, how navigation works, how to build, which spec items are done/skipped, backend quirks, the agent setup in `.claude/`.
- [ ] **Step 2:** Every path in it exists (`ls` check).
