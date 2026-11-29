# Campus Store (Exo)

Multi-module Kotlin + Jetpack Compose Android campus marketplace featuring Buy & Sell swipe decks, Rooms, Bikes & Cars listings, offline Room cache, Hilt DI, and Supabase backend integration.

## Modules
- `app/` — Navigation shell, Hilt setup, adaptive launcher branding
- `core/domain/` — Domain models, INR money utilities, validators, repository contracts
- `core/data/`, `core/database/`, `core/network/` — Room offline cache, WorkManager upload, Supabase Postgrest/Auth/Storage/Realtime client
- `core/designsystem/`, `core/common/` — Theme tokens & shared UI primitives
- `feature/feed/`, `feature/listing/`, `feature/auth/`, `feature/profile/`, `feature/chat/` — Feature modules
- `supabase/` — SQL schema migrations, RLS policies, and seed data

## Configuration
Add your Supabase project credentials to `local.properties` (ignored by Git):
```properties
SUPABASE_URL=https://your-project.supabase.co
SUPABASE_ANON_KEY=your-anon-key
```
When unset, `SupabaseProvider` safely falls back to offline/guest demo mode.

## Build
```sh
./gradlew assembleDebug
```
