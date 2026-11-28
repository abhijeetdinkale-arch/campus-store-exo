# Campus Marketplace Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a native Android (Kotlin + Jetpack Compose) hyperlocal campus marketplace supporting free Student P2P Buy/Sell/Rent and admin-verified paid Vendor listings (Rooms/PGs, Bikes, Cars, Services) backed by Supabase.

**Architecture:** Clean Architecture multi-module Android project (`:app`, `:core:domain`, `:core:data`, `:core:database`, `:core:network`, `:core:designsystem`, `:core:common`, `:feature:auth`, `:feature:feed`, `:feature:listing`, `:feature:chat`, `:feature:profile`) with unidirectional state (`StateFlow`), Hilt DI, Navigation 3 type-safe routes, Room offline caching, WorkManager image compression/upload, and Supabase PostgreSQL + Realtime + Storage + RLS.

**Tech Stack:** Kotlin 2.x, Jetpack Compose + Material 3, Navigation 3, Hilt, Room, WorkManager, Coil 3, `supabase-kt` + Ktor, Kotlinx Serialization, Coroutines/Flow + Turbine, JUnit4 + Robolectric + Compose UI Test.

**Spec:** `/Users/abhidinkale/.gemini/antigravity/brain/ef39c96f-a257-4d4f-b88a-da049ca75587/campus_marketplace_design.md`

## Global Constraints

- Native Android, Kotlin, Jetpack Compose, Material 3, Edge-to-Edge UI, `minSdk = 26`, `targetSdk = 35`.
- Target region India (`INR` / `UPI`); all monetary amounts stored as `Long` minor units (`pricePaise` / `price_paise`) and formatted as `₹`.
- Strictly auth-gated: no `anon` reads on `listings`, `profiles`, or `conversations`; feed queries scope to active `campusId`.
- Zero phone-number exposure: no phone number field in public `Profile`, `Listing`, or `Chat` DTOs; no `Call` action anywhere in UI.
- Support 6 verticals: `P2P_SELL`, `P2P_RENT`, `VENDOR_ROOM`, `VENDOR_BIKE`, `VENDOR_CAR`, `VENDOR_SERVICE`.
- Student listings (`P2P_SELL`, `P2P_RENT`) are `₹0` (publish immediately as `ACTIVE`); `P2P_RENT` uses pickup-only `RENTED_OUT` with 1-tap `Relist`.
- Vendor listings (`VENDOR_*`) stay `ACTIVE` across multiple student inquiries (never locked/hidden as `RESERVED`), require offline UPI UTR submission + `ADMIN` approval, support bundled `30D + 7D Boost` or post-activation boost, and revert to `PENDING_REVIEW` if title/price/photos are edited while `ACTIVE`.
- Auth v1 uses Email OTP + Google Sign-In (`DOMAIN_VERIFIED` for approved campus domains, `UNVERIFIED_V1` otherwise); Student ID OCR deferred to Phase 2.
- Distance filter uses self-reported `distanceMeters` from campus main gate (`≤ 500m`, `≤ 1 km`, `≤ 2 km`, `≤ 5 km`); no Google Maps SDK or PostGIS.
- Visual design matches reference UI tokens: Light (`#CFD6E4` canvas, `#FFFFFF` cards `24dp` radius, `#111318` primary pill, `#F6DA8B` butter-yellow CTA) + Dark (`#11141C` canvas, `#1B202C` cards, `#F2F4F8` primary pill, `#E8C975` CTA).

## Review Focus

- **Price & INR parsing boundary inputs:** Negative prices, zero prices, decimal paise (`"650.50"`), comma-formatted strings (`"₹1,200"`), and integer overflow must be rejected or parsed deterministically without rounding drift.
- **Competing offer race & vendor multi-inquiry isolation:** Accepting an offer on an already `RESERVED`/`SOLD` P2P listing must fail cleanly, and confirming a `VENDOR_*` inquiry must never transition `listing.status` away from `ACTIVE`.
- **Category-specific attribute validation:** Submitting `P2P_RENT` without a rental `PriceUnit` (`HOUR`/`DAY`/`WEEK`), or `VENDOR_ROOM` without `occupancy` and `gender` in `attributes`, must fail validation before any upload or RPC runs.
- **Zero phone-number leakage & auth/campus scoping:** Domain models, Room entities, and network DTOs must not expose phone numbers, and unauthenticated or cross-campus queries must be blocked in repository/RLS layers.
- **Offline upload resilience & expiry boundaries:** Large photos (>8 MB) must downscale to WebP (`max 1280px`) before upload, offline drafts must persist in Room and sync via WorkManager, and expired `RESERVED` (`reservedUntil < now`) listings must not accept handoffs.

---

### Task 1: Initialize Git Repo, Gradle Multi-Module Skeleton & Version Catalog

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `local.properties`
- Create: `gradle/libs.versions.toml`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
- Create: `core/domain/build.gradle.kts`, `core/data/build.gradle.kts`, `core/database/build.gradle.kts`, `core/network/build.gradle.kts`, `core/designsystem/build.gradle.kts`, `core/common/build.gradle.kts`
- Create: `feature/auth/build.gradle.kts`, `feature/feed/build.gradle.kts`, `feature/listing/build.gradle.kts`, `feature/chat/build.gradle.kts`, `feature/profile/build.gradle.kts`

**Interfaces:**
- Produces: Gradle project structure with modules `:app`, `:core:domain` (pure JVM Kotlin), `:core:data`, `:core:database`, `:core:network`, `:core:designsystem`, `:core:common`, `:feature:auth`, `:feature:feed`, `:feature:listing`, `:feature:chat`, `:feature:profile`, plus `BuildConfig.SUPABASE_URL` and `BuildConfig.SUPABASE_ANON_KEY` placeholders in `:core:network`.

- [ ] **Step 1: Initialize Git repo and Gradle wrapper**

Run:
```bash
git init && gradle wrapper --gradle-version 8.11.1 || true
```
(If `gradle` binary is absent globally, bootstrap wrapper or generate `gradle/wrapper/gradle-wrapper.properties` + use Android CLI / installed Gradle; verify `sdk.dir=/Users/abhidinkale/Library/Android/sdk` in `local.properties`.)

- [ ] **Step 2: Create `gradle/libs.versions.toml` and root/module build scripts**

Enforce module dependency rules from `android-architecture`:
- `:core:domain` uses `kotlin("jvm")` only (zero Android plugins).
- `:core:data` depends on `:core:domain`, `:core:database`, `:core:network`, `:core:common`.
- `:feature:*` depends on `:core:domain`, `:core:designsystem`, `:core:common` (never feature -> feature).
- `:app` depends on all `:feature:*` and `:core:data`.

- [ ] **Step 3: Add smoke test in `core/domain/src/test/kotlin/com/campus/exo/core/domain/SmokeTest.kt`**

```kotlin
package com.campus.exo.core.domain

import org.junit.Assert.assertTrue
import org.junit.Test

class SmokeTest {
    @Test fun module_compiles_and_runs_jvm_tests() {
        assertTrue(true)
    }
}
```

- [ ] **Step 4: Run Gradle build & smoke test**

Run: `./gradlew :core:domain:test :app:assembleDebug`
Expected: `BUILD SUCCESSFUL` with 1 passing test in `:core:domain:test` and debug APK built.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "chore: initialize multi-module Android project skeleton"
```

---

### Task 2: Supabase PostgreSQL Schema, RLS Policies, Atomic RPCs & Cron Jobs

**Files:**
- Create: `supabase/migrations/001_initial_schema.sql`
- Create: `supabase/migrations/002_rls_and_rpcs.sql`
- Create: `supabase/seed.sql`

**Interfaces:**
- Produces: PostgreSQL enums (`user_role`, `listing_type`, `listing_status`, `price_unit`, `id_verification_status`, `msg_type`, `offer_status`, `settlement_mode`, `transaction_kind`, `transaction_status`, `payment_review_status`), tables (`campuses`, `profiles`, `listings`, `listing_images`, `bookmarks`, `conversations`, `messages`, `offers`, `transactions`, `vendor_ad_payments`, `reviews`, `reports`, `app_config`), RLS policies, and RPCs:
  - `accept_offer(p_offer_id uuid) returns uuid`
  - `confirm_handoff(p_transaction_id uuid, p_code text) returns void`
  - `relist_listing(p_listing_id uuid) returns void`
  - `confirm_vendor_inquiry(p_offer_id uuid) returns uuid`
  - `review_vendor_payment(p_payment_id uuid, p_decision text, p_reason text default null) returns void`

- [ ] **Step 1: Write `supabase/migrations/001_initial_schema.sql`**

Include all 13 tables from the spec, check constraints (`price_paise > 0` for paid listings, `stars BETWEEN 1 AND 5`, `distance_meters >= 0`), indexes on `(campus_id, status, listing_type, is_boosted DESC, created_at DESC)`, and `UNIQUE(listing_id, buyer_id)` on `conversations`. Ensure `profiles` contains **no** phone number column.

- [ ] **Step 2: Write `supabase/migrations/002_rls_and_rpcs.sql`**

Enable RLS on every table with zero `anon` read policies:
- `listings`: `SELECT` requires `auth.uid() IS NOT NULL` AND (`status IN ('ACTIVE', 'RESERVED')` OR `owner_id = auth.uid()` OR `is_admin()`).
- `listings` `INSERT`: students can insert `P2P_SELL`/`P2P_RENT` with `status = 'ACTIVE'`; vendors can insert `VENDOR_*` only with `status = 'PENDING_REVIEW'`.
- `listings` `UPDATE`: trigger resets `ACTIVE` `VENDOR_*` listings to `PENDING_REVIEW` whenever `title`, `price_paise`, or `description` changes.
- Implement `accept_offer` (`FOR UPDATE` row lock, P2P-only guard, 24h `reserved_until`, random 4-digit `handoff_code`), `confirm_handoff` (rejects expired `reserved_until < now()`), `relist_listing`, `confirm_vendor_inquiry` (creates `VENDOR_INQUIRY` transaction without changing `listing.status`), and `review_vendor_payment` (`ADMIN`-only check, sets `expires_at = now() + interval '30 days'` and/or `boosted_until = now() + interval '7 days'`).
- Add `pg_cron` statements (guarded if extension enabled) for 24h reservation release (`RESERVED -> ACTIVE`) and 30-day expiry (`ACTIVE -> EXPIRED`).

- [ ] **Step 3: Write `supabase/seed.sql` and validate SQL syntax**

Include sample `campuses` (with `allowed_domains`) and `app_config` (`standard_30d_paise = 19900`, `boost_7d_paise = 9900`, `admin_upi_vpa`).
Run: `psql --version >/dev/null 2>&1 && echo "psql available" || python3 -c "import pathlib; assert 'accept_offer' in pathlib.Path('supabase/migrations/002_rls_and_rpcs.sql').read_text()"` (and run against local Postgres/Supabase CLI if installed).
Expected: Migration files pass syntax/content verification with all 5 RPCs and zero `anon` policies.

- [ ] **Step 4: Commit**

```bash
git add supabase/ && git commit -m "feat(db): add Supabase schema, strict RLS policies, and atomic RPCs"
```

---

### Task 3: `:core:domain` Models, Money/Validation Rules & Repository Contracts

**Files:**
- Create: `core/domain/src/main/kotlin/com/campus/exo/core/domain/model/UserModels.kt`
- Create: `core/domain/src/main/kotlin/com/campus/exo/core/domain/model/ListingModels.kt`
- Create: `core/domain/src/main/kotlin/com/campus/exo/core/domain/model/ChatAndTransactionModels.kt`
- Create: `core/domain/src/main/kotlin/com/campus/exo/core/domain/util/MoneyUtils.kt`
- Create: `core/domain/src/main/kotlin/com/campus/exo/core/domain/validation/ListingValidator.kt`
- Create: `core/domain/src/main/kotlin/com/campus/exo/core/domain/repository/Repositories.kt`
- Test: `core/domain/src/test/kotlin/com/campus/exo/core/domain/MoneyUtilsTest.kt`
- Test: `core/domain/src/test/kotlin/com/campus/exo/core/domain/ListingValidatorTest.kt`

**Interfaces:**
- Produces:
  - `enum class UserRole { STUDENT, VENDOR, ADMIN }`
  - `enum class ListingType { P2P_SELL, P2P_RENT, VENDOR_ROOM, VENDOR_BIKE, VENDOR_CAR, VENDOR_SERVICE }`
  - `enum class ListingStatus { DRAFT, PENDING_REVIEW, ACTIVE, RESERVED, SOLD, RENTED_OUT, EXPIRED, REJECTED }`
  - `enum class PriceUnit { ITEM, HOUR, DAY, WEEK, MONTH }`
  - `enum class SettlementMode { OFFLINE_MEETUP, IN_APP_ESCROW }`
  - `object MoneyUtils { fun parseInrToPaise(input: String): Long?; fun formatInr(paise: Long, unit: PriceUnit? = null): String }`
  - `object ListingValidator { fun validate(draft: CreateListingInput, role: UserRole): ValidationResult }`
  - Interfaces: `AuthRepository`, `ListingRepository`, `ChatRepository`, `PaymentRepository` (escrow-ready `initiateEscrow` / `confirmOfflineHandoff` + `submitVendorAdPayment`), `AdminRepository`.

- [ ] **Step 1: Write failing tests in `MoneyUtilsTest.kt` and `ListingValidatorTest.kt`**

Cover Review Focus edge cases:
```kotlin
@Test fun `parseInrToPaise handles valid, comma, decimal, negative, and overflow inputs`() {
    assertEquals(65000L, MoneyUtils.parseInrToPaise("650"))
    assertEquals(120050L, MoneyUtils.parseInrToPaise("₹1,200.50"))
    assertNull(MoneyUtils.parseInrToPaise("-10"))
    assertNull(MoneyUtils.parseInrToPaise("0"))
    assertNull(MoneyUtils.parseInrToPaise("999999999999999999"))
    assertNull(MoneyUtils.parseInrToPaise("12.345"))
}

@Test fun `validate rejects student posting vendor room and missing category attributes`() {
    val studentRoom = validInput(type = ListingType.VENDOR_ROOM)
    assertFalse(ListingValidator.validate(studentRoom, UserRole.STUDENT).isValid)

    val p2pRentHourlyMissing = validInput(type = ListingType.P2P_RENT, priceUnit = PriceUnit.ITEM)
    assertFalse(ListingValidator.validate(p2pRentHourlyMissing, UserRole.STUDENT).isValid)

    val roomMissingGender = validInput(type = ListingType.VENDOR_ROOM, attributes = mapOf("occupancy" to "Single"))
    assertFalse(ListingValidator.validate(roomMissingGender, UserRole.VENDOR).isValid)
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :core:domain:test`
Expected: FAIL with unresolved references (`MoneyUtils`, `ListingValidator`).

- [ ] **Step 3: Implement domain models, `MoneyUtils`, `ListingValidator`, and `Repositories.kt`**

Ensure `Profile` and `ListingSummary` contain zero phone number properties, `ListingValidator` enforces role-to-type permissions (`STUDENT` -> `P2P_*`, `VENDOR` -> `VENDOR_*`), required attributes per category (`VENDOR_ROOM`: `gender`, `occupancy`; `VENDOR_BIKE`/`CAR`: `vehicle_model`; `VENDOR_SERVICE`: `service_type`), and `priceUnit` rules (`P2P_RENT` requires `HOUR|DAY|WEEK`).

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :core:domain:test`
Expected: PASS (all `MoneyUtilsTest` and `ListingValidatorTest` cases green).

- [ ] **Step 5: Commit**

```bash
git add core/domain/ && git commit -m "feat(domain): add models, INR money utils, validator, and repository contracts"
```

---

### Task 4: `:core:designsystem` Editorial Theme & Shared UI Components

**Files:**
- Create: `core/designsystem/src/main/kotlin/com/campus/exo/core/designsystem/theme/Color.kt`
- Create: `core/designsystem/src/main/kotlin/com/campus/exo/core/designsystem/theme/Type.kt`
- Create: `core/designsystem/src/main/kotlin/com/campus/exo/core/designsystem/theme/Theme.kt`
- Create: `core/designsystem/src/main/kotlin/com/campus/exo/core/designsystem/components/CampusPills.kt`
- Create: `core/designsystem/src/main/kotlin/com/campus/exo/core/designsystem/components/ListingCard.kt`
- Create: `core/designsystem/src/main/kotlin/com/campus/exo/core/designsystem/components/FloatingNavBar.kt`
- Test: `core/designsystem/src/test/kotlin/com/campus/exo/core/designsystem/ListingCardTest.kt`

**Interfaces:**
- Produces:
  - `@Composable fun CampusTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit)`
  - `object CampusColors` (Light & Dark semantic tokens via `CompositionLocalProvider`)
  - `@Composable fun ModePillRow(selectedMode: FeedMode, onSelectMode: (FeedMode) -> Unit, modifier: Modifier = Modifier)` (`Rent | Buy | Sell`)
  - `@Composable fun SpecChip(text: String, modifier: Modifier = Modifier)`
  - `@Composable fun ListingCard(listing: ListingSummary, onDetailsClick: (String) -> Unit, modifier: Modifier = Modifier)`
  - `@Composable fun FloatingNavBar(currentTab: TopLevelTab, unreadChats: Int, onSelectTab: (TopLevelTab) -> Unit, modifier: Modifier = Modifier)`

- [ ] **Step 1: Write failing Robolectric + Compose UI test in `ListingCardTest.kt`**

Assert `ListingCard` renders title, location/distance label, up to 6 spec chips, trust badge (`2nd Yr · CSE` or `Verified Host`), formatted INR price, and `Details` CTA button triggers `onDetailsClick(listing.id)`.

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :core:designsystem:testDebugUnitTest`
Expected: FAIL with missing `CampusTheme` / `ListingCard`.

- [ ] **Step 3: Implement `Color.kt`, `Type.kt`, `Theme.kt`, `CampusPills.kt`, `ListingCard.kt`, `FloatingNavBar.kt`**

Match uploaded screenshot geometry: `24.dp` card corners, `#CFD6E4` light canvas / `#11141C` dark canvas, `#F6DA8B` butter-yellow `Details >` pill, `#EEF1F6` soft grey spec chips, floating pill bottom bar, and `@Preview`s for both Light and Dark mode.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :core:designsystem:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/designsystem/ && git commit -m "feat(ui): implement editorial design system, theme tokens, and shared cards"
```

---

### Task 5: `:core:database` Room Offline Cache & Draft Persistence

**Files:**
- Create: `core/database/src/main/kotlin/com/campus/exo/core/database/entity/Entities.kt`
- Create: `core/database/src/main/kotlin/com/campus/exo/core/database/dao/Daos.kt`
- Create: `core/database/src/main/kotlin/com/campus/exo/core/database/CampusDatabase.kt`
- Create: `core/database/src/main/kotlin/com/campus/exo/core/database/di/DatabaseModule.kt`
- Test: `core/database/src/test/kotlin/com/campus/exo/core/database/CampusDatabaseTest.kt`

**Interfaces:**
- Produces: `ListingEntity`, `DraftListingEntity`, `BookmarkEntity`, `CachedMessageEntity`, `ListingDao`, `DraftDao`, `BookmarkDao`, `ChatCacheDao`, `CampusDatabase`.

- [ ] **Step 1: Write failing Robolectric DAO test in `CampusDatabaseTest.kt`**

Verify:
1. Inserting and querying feed listings scoped by `campusId` and `listingType` returns `isBoosted = true` items first.
2. Saving an offline `DraftListingEntity` with local photo URIs survives DB re-open and updates upload state (`PENDING_UPLOAD` -> `SYNCED`).
3. Neither `ListingEntity` nor `CachedMessageEntity` exposes any phone number field.

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :core:database:testDebugUnitTest`
Expected: FAIL with missing `CampusDatabase`.

- [ ] **Step 3: Implement entities, DAOs, `CampusDatabase`, and Hilt `DatabaseModule`**

Use `@TypeConverters` for `Map<String, String>` attributes and `List<String>` image URLs via Kotlinx Serialization.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :core:database:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/database/ && git commit -m "feat(db): add Room offline cache, draft listings, and bookmarks"
```

---

### Task 6: `:core:network`, `:core:common` & `:core:data` Repositories + Upload Worker

**Files:**
- Create: `core/common/src/main/kotlin/com/campus/exo/core/common/ImageCompressor.kt`
- Create: `core/network/src/main/kotlin/com/campus/exo/core/network/SupabaseProvider.kt`
- Create: `core/network/src/main/kotlin/com/campus/exo/core/network/dto/NetworkDtos.kt`
- Create: `core/network/src/main/kotlin/com/campus/exo/core/network/di/NetworkModule.kt`
- Create: `core/data/src/main/kotlin/com/campus/exo/core/data/repository/AuthRepositoryImpl.kt`
- Create: `core/data/src/main/kotlin/com/campus/exo/core/data/repository/ListingRepositoryImpl.kt`
- Create: `core/data/src/main/kotlin/com/campus/exo/core/data/repository/ChatRepositoryImpl.kt`
- Create: `core/data/src/main/kotlin/com/campus/exo/core/data/repository/PaymentAndAdminRepositoryImpl.kt`
- Create: `core/data/src/main/kotlin/com/campus/exo/core/data/worker/ListingUploadWorker.kt`
- Create: `core/data/src/main/kotlin/com/campus/exo/core/data/di/DataModule.kt`
- Test: `core/common/src/test/kotlin/com/campus/exo/core/common/ImageCompressorTest.kt`
- Test: `core/data/src/test/kotlin/com/campus/exo/core/data/ListingRepositoryImplTest.kt`
- Test: `core/data/src/test/kotlin/com/campus/exo/core/data/ChatAndPaymentRepositoryTest.kt`

**Interfaces:**
- Consumes: `:core:domain` repository interfaces, `:core:database` DAOs.
- Produces: Hilt-bound implementations for `AuthRepository`, `ListingRepository`, `ChatRepository`, `PaymentRepository`, `AdminRepository`, plus `ImageCompressor.compressToWebp(uri, maxDimensionPx = 1280)` and `ListingUploadWorker`.

- [ ] **Step 1: Write failing tests for `ImageCompressor`, `ListingRepositoryImpl`, and `ChatAndPaymentRepositoryTest`**

Pin Review Focus cases:
1. `ImageCompressor` downscales an oversized bitmap (`3000x2000`) to `<= 1280px` max edge and outputs WebP bytes.
2. `ListingRepositoryImpl` syncs remote listings into Room, scopes queries to active `campusId`, and rejects unauthenticated feed reads.
3. `ChatAndPaymentRepositoryTest` verifies `acceptOffer` fails when listing is not `ACTIVE` or is a `VENDOR_*` listing, and `confirmVendorInquiry` creates a `VENDOR_INQUIRY` transaction without altering `listing.status`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :core:common:testDebugUnitTest :core:data:testDebugUnitTest`
Expected: FAIL.

- [ ] **Step 3: Implement `ImageCompressor`, Supabase DTOs/client, repository implementations, and `ListingUploadWorker`**

Ensure `NetworkDtos` omit any `private_phone` field, `ListingUploadWorker` uses `NetworkType.CONNECTED` constraints + exponential backoff to compress and upload draft images sequentially before inserting the listing row, and `PaymentRepositoryImpl` implements `SettlementMode.OFFLINE_MEETUP` while leaving `IN_APP_ESCROW` cleanly stubbed behind `PaymentGateway` interface.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :core:common:testDebugUnitTest :core:data:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/common/ core/network/ core/data/ && git commit -m "feat(data): implement Supabase data sources, repositories, and WorkManager upload"
```

---

### Task 7: `:feature:auth` Email OTP, Google Sign-In & Campus/Vendor Onboarding

**Files:**
- Create: `feature/auth/src/main/kotlin/com/campus/exo/feature/auth/AuthViewModel.kt`
- Create: `feature/auth/src/main/kotlin/com/campus/exo/feature/auth/LoginScreen.kt`
- Create: `feature/auth/src/main/kotlin/com/campus/exo/feature/auth/OnboardingScreen.kt`
- Test: `feature/auth/src/test/kotlin/com/campus/exo/feature/auth/AuthViewModelTest.kt`
- Test: `feature/auth/src/test/kotlin/com/campus/exo/feature/auth/OnboardingScreenTest.kt`

**Interfaces:**
- Consumes: `AuthRepository`.
- Produces: `@Composable fun LoginRoute(onAuthComplete: (needsOnboarding: Boolean) -> Unit)`, `@Composable fun OnboardingRoute(onOnboardingComplete: () -> Unit)` (isolated for future Footsy alignment).

- [ ] **Step 1: Write failing tests in `AuthViewModelTest.kt` and `OnboardingScreenTest.kt`**

Verify:
1. Submitting a valid email triggers Email OTP state (`OtpSent`); submitting `@vitstudent.ac.in` sets `domainVerifiedPreview = true`.
2. Switching role between `Student` and `Local Partner` in `OnboardingScreen` shows Department/Year/Hostel fields for students vs Business Name/Vendor Type/Area for partners, with zero phone-number input required.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :feature:auth:testDebugUnitTest`
Expected: FAIL.

- [ ] **Step 3: Implement `AuthViewModel`, `LoginScreen`, and `OnboardingScreen`**

Style with editorial `CampusTheme` tokens (`#CFD6E4` canvas, white rounded card, butter-yellow CTA pill, italic serif header).

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :feature:auth:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add feature/auth/ && git commit -m "feat(auth): add email OTP, Google sign-in, and Student/Vendor onboarding"
```

---

### Task 8: `:feature:feed` Home Feed, `Rent | Buy | Sell` Modes, Filters & Saved Tab

**Files:**
- Create: `feature/feed/src/main/kotlin/com/campus/exo/feature/feed/FeedViewModel.kt`
- Create: `feature/feed/src/main/kotlin/com/campus/exo/feature/feed/HomeFeedScreen.kt`
- Create: `feature/feed/src/main/kotlin/com/campus/exo/feature/feed/FilterSheet.kt`
- Create: `feature/feed/src/main/kotlin/com/campus/exo/feature/feed/SavedListingsScreen.kt`
- Test: `feature/feed/src/test/kotlin/com/campus/exo/feature/feed/FeedViewModelTest.kt`
- Test: `feature/feed/src/test/kotlin/com/campus/exo/feature/feed/HomeFeedScreenTest.kt`

**Interfaces:**
- Consumes: `ListingRepository`, `AuthRepository`, `:core:designsystem` (`ModePillRow`, `ListingCard`).
- Produces: `@Composable fun HomeFeedRoute(onNavigateToDetail: (String) -> Unit, onNavigateToSell: () -> Unit)`, `@Composable fun SavedListingsRoute(onNavigateToDetail: (String) -> Unit)`.

- [ ] **Step 1: Write failing tests in `FeedViewModelTest.kt` and `HomeFeedScreenTest.kt`**

Verify:
1. `Buy` mode filters to `P2P_SELL`; `Rent` mode includes `P2P_RENT` + `VENDOR_*`; selecting `Sell` pill emits `NavigateToCreateListing` one-shot effect without replacing feed filter state.
2. Changing distance radius (`≤ 500m`, `≤ 2 km`) or source filter (`Students` / `Local Partners`) re-queries repository for the active `campusId`.
3. `HomeFeedScreen` renders `Hey <Name>, Welcome here`, campus pill, mode pills, and empty/error states.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :feature:feed:testDebugUnitTest`
Expected: FAIL.

- [ ] **Step 3: Implement `FeedViewModel`, `HomeFeedScreen`, `FilterSheet`, and `SavedListingsScreen`**

Include pull-to-refresh, search bar, campus/distance selector bottom sheet, and offline banner when showing Room-cached listings.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :feature:feed:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add feature/feed/ && git commit -m "feat(feed): add editorial home feed, mode pills, distance/category filters, and saved tab"
```

---

### Task 9: `:feature:listing` Detail Screen, Dynamic 6-Vertical Create Form & Vendor UPI Checkout

**Files:**
- Create: `feature/listing/src/main/kotlin/com/campus/exo/feature/listing/detail/ListingDetailViewModel.kt`
- Create: `feature/listing/src/main/kotlin/com/campus/exo/feature/listing/detail/ListingDetailScreen.kt`
- Create: `feature/listing/src/main/kotlin/com/campus/exo/feature/listing/create/CreateListingViewModel.kt`
- Create: `feature/listing/src/main/kotlin/com/campus/exo/feature/listing/create/CreateListingScreen.kt`
- Create: `feature/listing/src/main/kotlin/com/campus/exo/feature/listing/create/VendorPaymentScreen.kt`
- Test: `feature/listing/src/test/kotlin/com/campus/exo/feature/listing/CreateListingViewModelTest.kt`
- Test: `feature/listing/src/test/kotlin/com/campus/exo/feature/listing/ListingDetailScreenTest.kt`

**Interfaces:**
- Consumes: `ListingRepository`, `ChatRepository`, `PaymentRepository`, `ListingValidator`, `WorkManager`.
- Produces: `@Composable fun ListingDetailRoute(listingId: String, onBack: () -> Unit, onOpenChat: (conversationId: String) -> Unit)`, `@Composable fun CreateListingRoute(editingListingId: String? = null, onCreated: () -> Unit, onBack: () -> Unit)`.

- [ ] **Step 1: Write failing tests in `CreateListingViewModelTest.kt` and `ListingDetailScreenTest.kt`**

Verify:
1. `ListingDetailScreen` shows `Chat` + `Bookmark` buttons (and **never** a `Call` button), renders `Make Offer` for `P2P_SELL`/`P2P_RENT` and `Request Visit / Book` for `VENDOR_*`.
2. `CreateListingViewModel` blocks invalid category attributes via `ListingValidator`, publishes student `P2P_*` listings immediately as `ACTIVE` (`₹0`), and routes `VENDOR_*` listings to `VendorPaymentScreen` calculating `₹199` (base) or `₹298` (`+7D Boost`) from `app_config`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :feature:listing:testDebugUnitTest`
Expected: FAIL.

- [ ] **Step 3: Implement `ListingDetailScreen`, `CreateListingScreen`, and `VendorPaymentScreen`**

Include horizontal gallery pager + thumbnail strip, `MakeOfferSheet` (amount + `Offline Meetup` / `Escrow Coming Soon` note), `VisitInquirySheet` (preferred date + note), Android Photo Picker multi-image selection, WorkManager draft enqueueing, and UPI UTR submission screen.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :feature:listing:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add feature/listing/ && git commit -m "feat(listing): add listing detail, 6-vertical create form, and vendor UPI checkout"
```

---

### Task 10: `:feature:chat` Realtime Inbox, Offer/Booking Cards & QR/OTP Handoff

**Files:**
- Create: `feature/chat/src/main/kotlin/com/campus/exo/feature/chat/InboxViewModel.kt`
- Create: `feature/chat/src/main/kotlin/com/campus/exo/feature/chat/InboxScreen.kt`
- Create: `feature/chat/src/main/kotlin/com/campus/exo/feature/chat/ChatThreadViewModel.kt`
- Create: `feature/chat/src/main/kotlin/com/campus/exo/feature/chat/ChatThreadScreen.kt`
- Create: `feature/chat/src/main/kotlin/com/campus/exo/feature/chat/HandoffAndRatingDialogs.kt`
- Test: `feature/chat/src/test/kotlin/com/campus/exo/feature/chat/ChatThreadViewModelTest.kt`

**Interfaces:**
- Consumes: `ChatRepository`, `PaymentRepository`.
- Produces: `@Composable fun InboxRoute(onOpenThread: (String) -> Unit)`, `@Composable fun ChatThreadRoute(conversationId: String, onBack: () -> Unit)`.

- [ ] **Step 1: Write failing tests in `ChatThreadViewModelTest.kt`**

Verify:
1. Seller tapping `Accept` on a P2P `OFFER` card transitions UI to `RESERVED` state displaying the 4-digit handoff code and countdown.
2. Entering an expired or wrong handoff code surfaces validation error without completing the transaction; valid code marks `COMPLETED` and opens `RatingDialog`.
3. Vendor tapping `Confirm Visit / Booking` on a `BOOKING_INQUIRY` card invokes `confirmVendorInquiry` and unlocks student rating without locking the listing.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :feature:chat:testDebugUnitTest`
Expected: FAIL.

- [ ] **Step 3: Implement `InboxScreen`, `ChatThreadViewModel`, `ChatThreadScreen`, and `HandoffAndRatingDialogs`**

Use Supabase Realtime `Flow` merged with Room cache, structured `OfferCard` and `BookingInquiryCard` composables, and 4-digit OTP entry + optional QR display.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :feature:chat:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add feature/chat/ && git commit -m "feat(chat): add realtime chat, structured offer/inquiry cards, and OTP handoff"
```

---

### Task 11: `:feature:profile`, Admin Payment Queue & `:app` Navigation 3 Wiring

**Files:**
- Create: `feature/profile/src/main/kotlin/com/campus/exo/feature/profile/ProfileViewModel.kt`
- Create: `feature/profile/src/main/kotlin/com/campus/exo/feature/profile/ProfileScreen.kt`
- Create: `feature/profile/src/main/kotlin/com/campus/exo/feature/profile/AdminQueueScreen.kt`
- Create: `app/src/main/kotlin/com/campus/exo/CampusApp.kt`
- Create: `app/src/main/kotlin/com/campus/exo/MainActivity.kt`
- Create: `app/src/main/kotlin/com/campus/exo/navigation/AppNavigation.kt`
- Create: `app/src/main/kotlin/com/campus/exo/notifications/NotificationHelper.kt`
- Test: `feature/profile/src/test/kotlin/com/campus/exo/feature/profile/ProfileAndAdminViewModelTest.kt`
- Test: `app/src/test/kotlin/com/campus/exo/navigation/AppNavigationTest.kt`

**Interfaces:**
- Consumes: all `:feature:*` routes, `AuthRepository`, `ListingRepository`, `AdminRepository`, `FloatingNavBar`.
- Produces: Complete runnable Android app with Navigation 3 `@Serializable` `NavKey`s (`LoginKey`, `OnboardingKey`, `HomeKey`, `SavedKey`, `CreateListingKey`, `ListingDetailKey`, `InboxKey`, `ChatThreadKey`, `ProfileKey`, `AdminQueueKey`), `enableEdgeToEdge()`, Light/Dark theme support, and local notification + FCM-ready `NotificationHelper` (applying `google-services` plugin only when `app/google-services.json` is present so local builds succeed immediately).

- [ ] **Step 1: Write failing tests in `ProfileAndAdminViewModelTest.kt` and `AppNavigationTest.kt`**

Verify:
1. `MyListings` shows `Relist` button only on `RENTED_OUT` `P2P_RENT` items and `Boost 7 Days` on `ACTIVE` `VENDOR_*` items; tapping `Relist` calls `relistListing`.
2. `AdminQueue` tab/button is visible **only** when `profile.role == UserRole.ADMIN`, and `Approve` / `Reject` actions call `AdminRepository.reviewVendorPayment`.
3. `AppNavigation` starts at `LoginKey` when unauthenticated and `HomeKey` when authenticated + onboarded.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :feature:profile:testDebugUnitTest :app:testDebugUnitTest`
Expected: FAIL.

- [ ] **Step 3: Implement `ProfileScreen`, `AdminQueueScreen`, `CampusApp`, `MainActivity`, and `AppNavigation`**

Wire Navigation 3 `rememberNavBackStack` + `NavDisplay` + `FloatingNavBar` on top-level tabs (`HomeKey`, `SavedKey`, `InboxKey`, `ProfileKey`, plus `CreateListingKey` action).

- [ ] **Step 4: Run full project verification**

Run: `./gradlew testDebugUnitTest assembleDebug`
Expected: `BUILD SUCCESSFUL` across all modules (`:core:*`, `:feature:*`, `:app`), zero failing unit/UI tests, debug APK generated at `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 5: Commit**

```bash
git add feature/profile/ app/ && git commit -m "feat(app): wire Navigation 3 shell, profile relist, and admin payment queue"
```
