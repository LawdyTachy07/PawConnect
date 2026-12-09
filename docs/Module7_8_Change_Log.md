# PawConnect – Module 7 & 8 Change Log

**Owner:** Lim Ting Wei. **Modules:** 7 – Service Listing Management, 8 – Appointment Booking Management, plus Unique Feature 4: Smart Appointment Scheduling.
**Requirements:** report section 2.1.4 (FR 7.1 – 7.5, FR 8.1 – 8.9), Data Dictionary Tables 3.10 (SERVICE) and 3.11 (APPOINTMENT).

Each entry explains **what** changed, **how** each function works, and **which APIs** it uses. Newest entries go at the bottom.

---

## How the pieces fit together

```
Screen (Jetpack Compose)  ->  ViewModel (StateFlow)  ->  Repository (supabase-kt)  ->  Supabase (PostgREST API)  ->  PostgreSQL
  BookServiceDialog            UserServiceViewModel        AppointmentRepository        /rest/v1/appointments          trigger prepare_appointment()
  PetServiceBusinessScreen     PetServiceBusinessViewModel ServiceRepository            /rest/v1/rpc/open_slots ...    functions + constraints
```

- **Screens** show data and send user actions to the ViewModel as events (e.g. `OnBookService`).
- **ViewModels** hold the screen state in a `StateFlow` and call the repositories inside `viewModelScope.launch { }`, which runs in the background so the screen doesn't freeze.
- **Repositories** are the only code that talks to Supabase. They use the **supabase-kt** library (`io.github.jan-tennert.supabase`, version 3.1.4, module `postgrest-kt`):
  - `client.from("table").select { filter { eq(...) } }` → HTTP `GET /rest/v1/table?...`
  - `.insert(dto) { select() }` → `POST`, and returns the saved row
  - `.update({ set("col", value) }) { filter {...} }` → `PATCH`
  - `client.postgrest.rpc("function_name", jsonParams)` → `POST /rest/v1/rpc/function_name` (calls a database function)
  - `.decodeList<T>()`, `.decodeSingle<T>()` and `.decodeAs<T>()` turn the JSON reply into Kotlin objects (kotlinx.serialization).
- **The database enforces every rule**, through check constraints, a trigger and functions. The app also checks on screen, but even a modified app can't break the rules. When the database refuses something, its message (for example "This time slot is fully booked.") reaches the user through `friendlyError()` in `SupabaseErrors.kt` (Postgres error code `P0001`).

---

## Change 1 – App code for FR 7.1 – 8.9 (2026-12-07)

### 1.1 Data classes (DTOs) – what a database row looks like in Kotlin
| File | Change | Why |
|---|---|---|
| `data/remote/dto/ServiceDto.kt` | Added `capacity`, `isActive`. `availableDays` is now a `List<String>` (was a `"Mon,Tue"` string) | Table 3.10: `capacity`, `is_active`, `available_days TEXT[]` |
| `data/remote/dto/AppointmentDto.kt` | Added `petName`, `bookedPrice`, `cancelledBy`, `updatedAt` | Table 3.11 / FR 8.1, 8.2, 8.6 |
| `data/remote/dto/OpenSlotDto.kt` (replaces `BookedSlotDto.kt`) | One time slot: start, end, booked, capacity, `isOpen`, and `placesLeft` | FR 8.1 / 8.8: the app shows open slots, not just taken ones |

**API:** `@Serializable` and `@SerialName` from kotlinx.serialization map Kotlin names to column names. Because the Supabase client uses `explicitNulls = false`, a `null` field is **left out** of the request. That is why `isActive = null` on an edit never re-activates a service, and why `appointmentId = null` lets the database create the `AP####` number.

### 1.2 `MalaysiaTime.kt` (new) – one clock for everyone
- **What:** helper functions such as `nowKey()` (for example `"2026-12-08 14:30"`), `today()`, `dayCode(date)` (`"Mon"`…`"Sun"`), `firstAvailableDate(days)` and `formatDays(days)`.
- **How:** dates and times are kept as `"yyyy-MM-dd HH:mm"` strings, so "is it past the start time?" is a plain string comparison.
- **Why:** FR 8.8 says "not in the past (Malaysia time)". The phone's own time zone must not matter.
- **APIs:** `java.util.Calendar`, `java.text.SimpleDateFormat` and `java.util.TimeZone.getTimeZone("Asia/Kuala_Lumpur")`. `java.time` wasn't used because the app supports Android 7 (minSdk 24).

### 1.3 Models and rules – `UserServiceAppointmentModel.kt`, `UserService.kt`, `BusinessService.kt`
- `ServiceAppointmentStatus` now has all six database values: Pending, Confirmed, **Rejected**, Completed, Cancelled, **No-Show**. `fromLabel()` converts the database text back into the enum.
- `UserServiceAppointment` gained `petName`, `cancelledBy` and these rule functions:
  - `isUpcoming()`: Pending or Confirmed and not finished yet. Used for the Upcoming/Past tabs (FR 8.4).
  - `canCancel()` and `canReschedule()`: Pending or Confirmed, before the start time (FR 8.5, 8.6).
  - `canConfirmOrReject()`: Pending, before the start time (FR 8.3).
  - `canMarkCompleted()`: Confirmed, after the end time. `canMarkNoShow()`: Confirmed, after the start time (FR 8.7).
  - `statusDescription`: for example "Cancelled by provider" or "Auto-cancelled (not confirmed in time)".
- The UI-state classes gained `upcomingAppointments()` and `pastAppointments()`, plus fields for the booking dialog (`isSubmittingBooking`, `bookingError`, `bookingConfirmation`) and for FR 7.4 (`bookingsOutsideSchedule`).
- **Why:** these functions decide which buttons appear. The database applies the same rules again when a button is pressed.

### 1.4 `ServiceValidator.kt` – FR 7.2 checks on the form
| Function | Rule |
|---|---|
| `validateFee` | Greater than RM 0.00, at most 2 decimals |
| `validateDuration` | 5 – 480 minutes (was 1 – 1440) |
| `validateCapacity` (new) | 1 – 20 |
| `validateDays` | At least one day |
| `validateTimeRange(start, end, duration)` | HH:MM format, closing after opening, **and closing − opening ≥ duration** (room for one full booking) |
| `validateCategory` | Only Grooming, Veterinary, Boarding, Training or Others, the same list the database allows. "Bathing" was removed because the database always rejected it |
| `validateName` / `validateDescription` | 2 – 100 characters / 10 – 1000 characters, matching Table 3.10 |

### 1.5 Repositories – talking to Supabase
**`ServiceRepository.kt` (Module 7)**
| Function | Supabase call | FR |
|---|---|---|
| `fetchServices()` | `from("services").select { filter { eq("is_active", true) } }` | 7.3 – users only see active services |
| `fetchMyServices()` | `select` filtered by `business_id` | 7.1 – the business sees all its services, including deactivated ones |
| `fetchServicesByIds()` | `select { filter { isIn("service_id", ids) } }` | 8.4 – names for old bookings of deactivated services |
| `addService()` | `insert(dto) { select() }` | 7.1 |
| `updateService()` | `update(dto) { select(); filter {...} }` | 7.4 |
| `fetchAppointmentsOutsideSchedule()` | `rpc("appointments_outside_schedule")` | 7.4 |
| `removeService()` | `rpc("remove_service")` → `"deleted"` or `"deactivated"` | 7.5 |

**`AppointmentRepository.kt` (Module 8)**
| Function | Supabase call | FR |
|---|---|---|
| `fetchOpenSlots(service, date, excludeId)` | `rpc("open_slots")` | 8.1, 8.8 |
| `bookAppointment()` | `insert` with id and status left empty, so the database sets `AP####`, Pending and the price | 8.1, 8.2 |
| `rescheduleAppointment()` | `update` of `appointment_date` and `start_time` only | 8.5 |
| `updateStatus()` / `cancelAppointment()` | `update` of `appointment_status`, which returns the saved row (including `cancelled_by`) | 8.3, 8.6, 8.7 |
| `expireUnconfirmedAppointments()` | `rpc("expire_pending_appointments")` before each load | 8.9 backup to pg_cron |
| `fetchMyAppointments()` / `fetchBusinessAppointments()` | `select`, sorted by date then time | 8.4 |

Every function returns `Result<T>` (success or failure with a readable message) and runs on `Dispatchers.IO` (a background thread), using `withContext`.

### 1.6 ViewModels
**`UserServiceViewModel.kt`**
- `loadData()`: uses `async { }` to load services, business names (`BusinessRepository.fetchBusinesses()`) and my appointments **at the same time**. Shows each provider's real name (FR 7.3). The 4 hard-coded sample services were removed.
- `bookService()`: refuses if no one is logged in (the old code silently used `U0001`), sends the booking, then shows the confirmation with the reference number, or keeps the dialog open with the error (FR 8.1, 8.2).
- `reschedule()` (new): FR 8.5. `cancelAppointment()`: FR 8.6.

**`PetServiceBusinessViewModel.kt`**
- `saveService()`: after an **edit**, calls `fetchAppointmentsOutsideSchedule()`. If any bookings no longer fit, the screen asks whether to cancel them (FR 7.4).
- `cancelBookingsOutsideSchedule()` (new): cancels each listed booking. Each customer then gets a "cancelled by provider" notification.
- `removeService()`: uses `remove_service`, then either drops the service from the list or marks it deactivated (FR 7.5).
- `updateAppointmentStatus()`: Confirm, Reject, Cancel, Completed or No-Show (FR 8.3, 8.6, 8.7).

**APIs:** `androidx.lifecycle.ViewModel`, `viewModelScope`, Kotlin coroutines (`launch`, `async`), and `MutableStateFlow` / `StateFlow.update { }`.

### 1.7 Screens (Jetpack Compose, Material 3)
| Screen | What changed | Compose APIs |
|---|---|---|
| `AddEditServiceScreen.kt` | Capacity field, **day chips** instead of typing "Mon,Tue", **time pickers** for opening and closing hours, a note that edits only affect new bookings | `FilterChip`, `FlowRow`, `TimePicker` + `rememberTimePickerState(is24Hour = true)` inside `AlertDialog`, `ExposedDropdownMenuBox` |
| `ServiceListingCard.kt` | Shows capacity, and a "Deactivated" label instead of Edit/Remove for removed services | `Surface`, `Card` |
| `PetServiceBusinessScreen.kt` | Services tab (active + deactivated). Bookings tab with **Upcoming/Past** chips. Buttons that appear only when allowed: Confirm, **Reject**, Cancel, Completed, **No-Show**. A second tap is required for Reject, Cancel and No-Show. FR 7.4 dialog. Shared `AppointmentStatusBadge` | `TabRow`, `FilterChip`, `AlertDialog`, `Scaffold` + `SnackbarHost` |
| `BookServiceDialog.kt` | **The date picker only allows today or later and only the service's open days.** Slots come from `open_slots` with "x left", "Full" or "Passed" labels. **Pet name is required.** Remarks are limited to 255 characters. The dialog stays open with a spinner until the database answers, and slots reload after a failed save. The same dialog handles **Reschedule**. New `BookingConfirmationDialog` shows the **reference number** | `DatePickerDialog` + `rememberDatePickerState(selectableDates = SelectableDates)`, `LaunchedEffect` (reload slots), `FlowRow`, `FilterChip`, `CircularProgressIndicator` |
| `UserServiceShopScreen.kt` | My Bookings has **Upcoming/Past** chips. Each card shows pet name, booked price, reference and who cancelled. **Reschedule** and Cancel buttons, with a confirmation before cancelling. Categories match the database | `LaunchedEffect`, `AlertDialog`, `FilterChip` |
| `UserServiceDetailDialog.kt` | Shows capacity per slot | – |

### 1.8 Notifications – `ServiceNotificationHelper.kt` (new)
- **User:** a phone notification for every status change made by the provider or the system: confirmed, rejected, cancelled by provider, auto-cancelled, completed or no-show (FR 8.3). This also covers bookings cancelled after a schedule change (FR 7.4).
- **Business:** new booking, booking rescheduled, booking cancelled by the customer.
- **How:** every time the bookings list loads, the helper compares each booking's status (and date/time) with what it saved last time. Anything different produces one notification. The first load only records the current state, so old bookings don't flood the phone.
- **APIs:** `NotificationCompat.Builder`, `NotificationManagerCompat.notify`, `NotificationChannel` (Android 8+), the `POST_NOTIFICATIONS` permission check (Android 13+), `PendingIntent` (tapping opens the app), and `SharedPreferences` for the saved statuses.
- The old new-booking-only function was **moved out** of `ShopNotificationHelper.kt` (a teammate's file); nothing else in that file changed.

### 1.9 Tests – `app/src/test/.../PetCareServiceRulesTest.kt` (new)
12 JUnit tests: the FR 7.2 limits (price, duration, capacity, days, hours, categories), the FR 8.4 – 8.7 time rules (upcoming/past, cancel/reschedule before start, confirm/reject, Completed after end, No-Show after start), status labels, and day codes. **Result: 12/12 passed.** `./gradlew assembleDebug` succeeded.

---

## Change 2 – Database changes applied to Supabase (2026-12-07)

**Script:** `supabase/module7_8_pet_care_services.sql` in the repo. A copy for you is at `Downloads\PawConnect_Module7_8_Supabase_Query.txt`.
**Applied:** through the Supabase Dashboard → SQL Editor, on project PawConnect. Part 1 ran as one transaction, so it all applied or nothing would have. Part 2 scheduled the auto-cancel job.

### 2.1 SERVICE table
| Change | Postgres feature | FR |
|---|---|---|
| New column `capacity int not null default 1`, check 1 – 20 | `ALTER TABLE … ADD COLUMN`, `CHECK` constraint | 7.1, 7.2 |
| New column `is_active boolean not null default true` | `ADD COLUMN` | 7.5 |
| `available_days` converted from text `"Mon,Tue"` to `TEXT[]` `{Mon,Tue}`. Check: 1 – 7 valid day codes, no duplicates | `ALTER COLUMN … TYPE text[] USING string_to_array(...)`, array operators `<@` and `cardinality()`, helper function `day_codes_unique()` | Table 3.10 |
| Check `end_time − start_time ≥ duration` | `CHECK` with `make_interval(mins => …)` | 7.2 |
| Trigger `services_guard_delete` refuses to delete a service that has bookings. Deleting a whole business still works, using `pg_trigger_depth()` to tell a cascade from a direct delete | `BEFORE DELETE` trigger, PL/pgSQL | 7.5 – the old setup erased booking history through `ON DELETE CASCADE` |

### 2.2 APPOINTMENT table
| Change | FR |
|---|---|
| New columns `pet_name` (1 – 50 chars), `booked_price` (> 0), `cancelled_by` ('User', 'Business' or 'System', required when Cancelled), `updated_at` | 8.1, 8.2, 8.6 |
| Status check now allows **Rejected** and **No-Show** | 8.3, 8.7 |
| `remarks` limited to 255 characters | Table 3.11 |

### 2.3 Database functions (callable through `POST /rest/v1/rpc/<name>`)
| Function | What it does | Notable Postgres features |
|---|---|---|
| `prepare_appointment()` (**trigger**, rewritten) | Runs before every insert or update of an appointment. **On insert:** refuses inactive services; forces status Pending; copies the current price into `booked_price`. **On reschedule:** customer only, Pending or Confirmed, before start; back to Pending. **On status change:** checks who may do it and when (table below) and fills in `cancelled_by`. **For every booking or reschedule (FR 8.8):** available day, ends by closing time, a valid slot, not in the past in Malaysia time, and overlapping Pending/Confirmed bookings below capacity | `BEFORE INSERT OR UPDATE` trigger, `pg_advisory_xact_lock()`, `now() at time zone 'Asia/Kuala_Lumpur'`, `my_user_id()` / `my_business_id()` (the project's existing login helpers) |
| `count_overlapping_bookings()` | Counts Pending and Confirmed bookings overlapping a time range | `SECURITY DEFINER`, so it can count other users' bookings that row-level security hides |
| `open_slots(service, date, exclude)` | Lists every slot with `booked`, `capacity` and `is_open` | `generate_series()` over timestamps, CTEs (`WITH …`) |
| `appointments_outside_schedule(service)` | Upcoming bookings that no longer fit the service's days or hours; owner business only | 7.4 |
| `remove_service(service)` | Blocked while upcoming bookings exist. Otherwise deactivates the service if it has history, or deletes it | `SELECT … FOR UPDATE` row lock; 7.5 |
| `expire_pending_appointments()` | Cancels Pending bookings that reached their start time, with `cancelled_by = 'System'` | 8.9 |
| `booked_slots()` | Old helper, kept; now ignores Rejected, Cancelled and No-Show bookings | – |

**Status rules enforced by the trigger**
| Change | Who | When |
|---|---|---|
| Pending → Confirmed / Rejected | Provider | Before start |
| Pending / Confirmed → Cancelled | Customer, provider, or system | Before start (system at any time) |
| Confirmed → Completed | Provider | After end time |
| Confirmed → No-Show | Provider | After start time |
| Date or time change (reschedule) | Customer | Before start; goes back to Pending |
| Anything else | – | Refused |

**Why "one uninterruptible step" (FR 8.8) holds:** the checks run inside the same database statement that saves the booking. `pg_advisory_xact_lock` makes a second booking for the same service wait until the first one finishes, so two people can never both take the last place.

### 2.4 Scheduled job (FR 8.9)
- Turned on the **pg_cron** extension and scheduled `pawconnect-expire-pending-appointments` to run `expire_pending_appointments()` every minute (`* * * * *`).
- The app also calls the function every time bookings load, as a backup.

### 2.5 Verified after applying
- New columns exist. `available_days` is now `ARRAY`. All 9 functions exist. The cron job is active.
- Service S0001 converted to `{Mon,Tue,Wed,Thu,Fri,Sat}`, capacity 1, active.
- `open_slots('S0001', 2026-12-08)` through the app's API returns 9 one-hour slots, 09:00 – 17:00, all open. The JSON shape matches `OpenSlotDto` and `ServiceDto`.

### Still to test on a phone
1. As a business, publish a service with capacity 2. Book the same slot as two different users: the second sees "1 left", and a third attempt is refused.
2. As the business, confirm one booking and reject the other; each user should get a notification.
3. As a user, reschedule the confirmed booking; it should go back to Pending.
4. As the business, edit the service's days so a booking no longer fits; the "Bookings outside the new schedule" prompt should appear.
5. Leave a booking Pending past its start time; within a minute it should become "Auto-cancelled".

---

## Change 3 – Matching the System Testing plan (2026-12-07)

Reference: `PawConnect_Test_Cases_M7_M8_Pet_Care_Service.docx` (TC-SL01–SL09, TC-AB01–AB10).

### 3.1 Time slots every 30 minutes (UF 4, TC-AB04 / AB08 / AB09 / AB10)
- **What:** slots used to start one service-duration apart (10:00, 11:30, 13:00 … for a 90-minute service). They now start every 30 minutes (10:00, 10:30, 11:00 … last 16:30), or every duration if the service is shorter than 30 minutes.
- **How:** in `supabase/module7_8_pet_care_services.sql` (source) and `supabase/module7_8_test_prep.sql` (applied):
  - `open_slots()` – the `generate_series(...)` step is now `make_interval(mins => least(s.duration_minutes, 30))`.
  - `prepare_appointment()` (BEFORE INSERT/UPDATE trigger) – the "is this a listed slot" check now uses `% least(s.duration_minutes, 30)`.
- Overlap protection is unchanged: `count_overlapping_bookings()` still counts every Pending/Confirmed booking that overlaps the new one, and refuses it once `capacity` is reached. So with capacity 1, a 10:00–11:30 booking blocks 09:00*, 09:30*, 10:00, 10:30 and 11:00 (*if inside hours).
- **APIs:** PostgreSQL `generate_series`, `least`, `make_interval`; Supabase PostgREST `POST /rest/v1/rpc/open_slots` (called by `AppointmentRepository.fetchOpenSlots` via `postgrest.rpc`). No app code change was needed.

### 3.2 Old test service S0001 deactivated
- `update public.services set is_active = false where service_id = 'S0001'` – "Full Pet Grooming & Shower" (B0007) had 2 Cancelled bookings (AP2770, AP3057), so it was kept as history instead of deleted. Users no longer see it.
- Because S0001 is taken, every service ID in the test plan is **one higher**: Full Grooming Package → S0002, Basic Health Check → S0003, Puppy Obedience Class → S0004. Appointment IDs start at AP0001 as planned. Live business IDs: Happy Paws = B0004, Furry Friends = B0005.

### 3.3 Sample data – `supabase/seed_module7_8_test_data.sql`
- Adds Basic Health Check (B0004, Veterinary, RM 50.00, 30 min, capacity 1, Mon–Fri 09:00–17:00) and Puppy Obedience Class (B0005, Training, RM 120.00, 60 min, capacity 6, Sat–Sun 09:00–13:00).
- Run it in the SQL Editor **right after TC-SL01**, so the IDs keep the plan's order. Safe to run twice (skips names that already exist).

### 3.4 Customer name on the business's booking cards (TC-AB06)
- `UserServiceAppointment` (`user/service/data/UserServiceAppointmentModel.kt`): new field `customerName`.
- `PetServiceBusinessViewModel`: new `UserRepository` dependency, a `customerNames` map (user_id → full name) and `loadCustomerNames(appointments)`, which fetches only names not loaded yet with one query. Called in `loadData()` and after an edit lists bookings outside the new schedule. `toBusinessAppointment()` fills `customerName` (falls back to "Customer U####").
- `PetServiceBusinessScreen.kt`: `BusinessAppointmentCard` shows a person icon with "Booked by <name>"; the "bookings outside the new schedule" list shows the name too.
- **APIs:** `UserRepository.fetchUsersByIds` → Supabase `client.from("users").select { filter { isIn("user_id", ids) } }.decodeList<UserDto>()` (same call the Orders module uses); Compose `Icons.Default.Person`.

### 3.5 Verified
- SQL Editor check after applying: S0001 `is_active = false`; `pg_get_functiondef` of both functions contains the 30-minute step.
- `gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests PetCareServiceRulesTest` – build OK, tests pass.

### Test-plan settings to remember
- In TC-SL01 set **Capacity: 1** for Full Grooming Package (TC-AB09 relies on a slot being full after one booking).
- TC-AB01 needs a **Pet Name** (e.g. Milo); the form has no photo field, so skip "Photo: grooming.jpg".

---

## Change 4 – Fixes from the master-branch code review (2026-12-09)

Review findings #2, #4, #5, #6, #7 and #8. Only #2 touches Modules 7 & 8 directly (it affects every screen), but all of them are logged here so the team can see what changed. Branch: `worktree-fix-review-findings`.

**Database part:** `supabase/account_order_safety.sql` was run on the live project on 2026-12-09 (see 4.8). On a database where it has not been run, the app falls back to its old behaviour for #5, #6, #7 and #8. #2 and #4 never needed it.

### 4.1 (#2) Each account gets its own ViewModels – `MainActivity.kt`
- **Problem:** the app has no NavHost, so every `viewModel()` call belonged to the Activity and lived until the app closed. Each ViewModel loads its data once (`init { loadData() }`), so after logging out and in as someone else, the new account still saw the previous account's cart, bookings, services and applications.
- **Fix:** new class `SessionScopeViewModel`, created once per Activity. Its `ownerFor(accountId)` returns a `ViewModelStoreOwner` whose `ViewModelStore` belongs to that account only; a different account gets a fresh, empty store and the old one is cleared (`ViewModelStore.clear()` calls each ViewModel's `onCleared()`). `clearSession()` runs on logout.
- `setContent` wraps `PawConnectMainShell` in `CompositionLocalProvider(LocalViewModelStoreOwner provides sessionOwner)`, so every `viewModel()` inside (including `PetServiceBusinessViewModel` and `UserServiceViewModel`) now lives per account. The store sits inside an Activity ViewModel, so it still survives screen rotation.
- **APIs:** AndroidX Lifecycle `ViewModel`, `ViewModelStore`, `ViewModelStoreOwner`; Compose `LocalViewModelStoreOwner`, `CompositionLocalProvider`, `remember(key)`, `LaunchedEffect`.

### 4.2 (#4) Users no longer get logged out after an hour – `UserSession.kt`, new `AuthTokenRefresher.kt`, `SupabaseClient.kt`
- **Problem:** a Supabase Auth access token expires after about 1 hour. The app kept only the access token, so after an hour every query failed and most screens showed empty lists.
- **Fix:** login and registration now also save `refresh_token` and `expires_in` (`UserSession.start(token, accountId, refreshToken, expiresIn)`). Before each table query the Supabase client calls `AuthTokenRefresher.validAccessToken()`. If the token expires within 60 seconds, it calls `POST /auth/v1/token?grant_type=refresh_token` and stores the new pair. A `Mutex` makes sure only one refresh runs at a time, because a refresh token can be used only once. If the user logged out meanwhile, the new token is ignored.
- `AuthRepository` no longer keeps its own copy of the token (`currentAccessToken` was removed); `UserSession` is the only place it is stored.
- **APIs:** Supabase Auth REST `POST /auth/v1/token?grant_type=refresh_token`; supabase-kt `accessToken` provider (a `suspend` function called per request); Ktor `HttpClient.post`; kotlinx.coroutines `Mutex.withLock`.

### 4.3 (#5) Deleting an account also deletes the login – `AuthRepository.deleteAccount`
- **Problem:** only the `users`/`businesses` and `accounts` rows were deleted. The Supabase Auth user stayed behind, so that email could never register again.
- **Fix:** new database function `delete_my_account()` (SECURITY DEFINER, because only the database owner may delete from `auth.users`). It deletes the caller's own rows (`auth.uid()`) and then the `auth.users` row, all in one transaction. If other data still points at the account (e.g. orders), everything is rolled back and the user sees the "linked to other data" message.
- **APIs:** `client.postgrest.rpc("delete_my_account")` → `POST /rest/v1/rpc/delete_my_account`; Postgres `auth.uid()`.

### 4.4 (#6) Phone rule also applies to profile edits; profile saved in one step – `AuthRepository.updateProfile`
- **Problem:** "one phone number = one account" was checked only at registration. Editing a profile could take another account's number. The `accounts` row and the `users`/`businesses` row were also saved separately, so one could succeed while the other failed.
- **Fix (app):** if the number changed, `isPhoneAlreadyRegistered(phone, excludeAccountId = own id)` runs first. Then `update_my_profile(...)` saves both rows in one transaction (SECURITY INVOKER, so the normal row-level security still decides what you may change).
- **Fix (database):** trigger `accounts_guard_phone` (BEFORE INSERT OR UPDATE OF phone_no) refuses a number that another account already uses, whichever path saves it (registration, profile edit, anything else). `phone_key()` reduces 012-345 6789, +60123456789 and 60123456789 to the same `0123456789`. `pg_advisory_xact_lock` stops two people saving the same number at the same moment.
- **APIs:** `postgrest.rpc("update_my_profile", ...)`; PostgreSQL trigger, `regexp_replace`, `pg_advisory_xact_lock`, `GET DIAGNOSTICS ... ROW_COUNT`.

### 4.5 (#7) No more reading every account – `AuthRepository.isPhoneAlreadyRegistered`
- **Problem:** after login, `preloadExistingPhones()` read the whole `accounts` table, and the phone check read full account rows (email included) of whoever owned a number.
- **Fix:** `preloadExistingPhones()` was removed. The check now calls `is_phone_registered(p_phone, p_exclude_account_id)`, which returns only `true`/`false` (SECURITY DEFINER, allowed for `anon` because it is needed before sign-up). The old lookups in `users`/`businesses` were dropped, because those tables have no `phone_no` column and the lookups always failed silently.
- **Still worth checking:** the row-level security policies on `accounts` (not in this repo). They should only let people read their own row.
- **APIs:** `postgrest.rpc("is_phone_registered", ...).decodeAs<Boolean>()`.

### 4.6 (#8) Checkout saves the whole order or nothing – `OrderRepository.placeOrder`
- **Problem:** the order and each item line were separate requests. If the app died partway through, a half-filled order was left behind.
- **Fix:** new function `place_order(name, phone, address, items jsonb)` inserts the order and every item line in one transaction and returns the saved order with its total. It is SECURITY INVOKER, so the existing order triggers still copy prices, check and take stock, and calculate totals. If any line fails, nothing is saved.
- **APIs:** `postgrest.rpc("place_order", ...)` with a JSON array built by kotlinx `buildJsonArray`, `.decodeAs<OrderDto>()`; PostgreSQL `jsonb_array_elements`, `INSERT ... RETURNING`.

### 4.7 Fallbacks and errors – `SupabaseErrors.kt`
- New `isMissingFunction(e)`: true for PostgREST code `PGRST202` / Postgres `42883` ("function does not exist"). #5, #6, #7 and #8 then use the old way, so the app works before the SQL is run.
- `friendlyError` removes the `PHONE_TAKEN:` prefix from database messages before showing them.

### 4.8 Verified
- `gradlew testDebugUnitTest`: build OK, all unit tests pass.
- **SQL applied to the live project (2026-12-09)** through the Supabase SQL Editor. Before running it, a read-only check confirmed that the columns it uses exist (`accounts.account_id` is `uuid`; order columns are `varchar`), that `my_user_id()` / `my_business_id()` exist, and that no two accounts share a phone number. The run finished with "Success. No rows returned". Afterwards: all 6 functions exist, trigger `accounts_guard_phone` exists, `phone_key('+6012-345 6789') = phone_key('0123456789')` is true, `anon` cannot call `delete_my_account()` but can call `is_phone_registered()`.
- Not yet tested on a phone: try (a) log out → log in as another account and check the cart and bookings are empty, (b) change your phone to another account's number (should be refused), (c) delete a test account and register again with the same email, (d) a checkout where one item is out of stock (no order should appear).
