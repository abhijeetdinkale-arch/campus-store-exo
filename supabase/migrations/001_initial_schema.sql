-- 001_initial_schema.sql
-- Campus Marketplace (India / INR / UPI) — Core PostgreSQL Schema
-- Zero phone-number columns on profiles; all monetary values stored in BIGINT paise.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ============================================================================
-- Enums
-- ============================================================================

CREATE TYPE public.user_role AS ENUM (
  'STUDENT',
  'VENDOR',
  'ADMIN'
);

CREATE TYPE public.listing_type AS ENUM (
  'P2P_SELL',
  'P2P_RENT',
  'VENDOR_ROOM',
  'VENDOR_BIKE',
  'VENDOR_CAR',
  'VENDOR_SERVICE'
);

CREATE TYPE public.listing_status AS ENUM (
  'DRAFT',
  'PENDING_REVIEW',
  'ACTIVE',
  'RESERVED',
  'SOLD',
  'RENTED_OUT',
  'EXPIRED',
  'REJECTED'
);

CREATE TYPE public.price_unit AS ENUM (
  'ITEM',
  'HOUR',
  'DAY',
  'WEEK',
  'MONTH'
);

CREATE TYPE public.id_verification_status AS ENUM (
  'UNVERIFIED_V1',
  'DOMAIN_VERIFIED',
  'ID_PENDING',
  'ID_VERIFIED'
);

CREATE TYPE public.msg_type AS ENUM (
  'TEXT',
  'OFFER',
  'BOOKING_INQUIRY',
  'SYSTEM'
);

CREATE TYPE public.offer_status AS ENUM (
  'PENDING',
  'ACCEPTED',
  'COUNTERED',
  'DECLINED',
  'EXPIRED'
);

CREATE TYPE public.settlement_mode AS ENUM (
  'OFFLINE_MEETUP',
  'IN_APP_ESCROW'
);

CREATE TYPE public.transaction_kind AS ENUM (
  'P2P_DEAL',
  'VENDOR_INQUIRY'
);

CREATE TYPE public.transaction_status AS ENUM (
  'RESERVED',
  'COMPLETED',
  'CANCELLED'
);

CREATE TYPE public.payment_review_status AS ENUM (
  'PENDING',
  'APPROVED',
  'REJECTED'
);

-- ============================================================================
-- Tables (13 Core Tables)
-- ============================================================================

-- 1. campuses
CREATE TABLE public.campuses (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name TEXT NOT NULL CHECK (char_length(trim(name)) > 0),
  city TEXT NOT NULL CHECK (char_length(trim(city)) > 0),
  state TEXT NOT NULL CHECK (char_length(trim(state)) > 0),
  allowed_domains TEXT[] NOT NULL DEFAULT '{}',
  is_active BOOLEAN NOT NULL DEFAULT true,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 2. profiles (strictly NO phone number column)
CREATE TABLE public.profiles (
  id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  campus_id UUID REFERENCES public.campuses(id) ON DELETE SET NULL,
  role public.user_role NOT NULL DEFAULT 'STUDENT',
  full_name TEXT NOT NULL DEFAULT '',
  avatar_url TEXT,
  department TEXT,
  study_year SMALLINT CHECK (study_year IS NULL OR study_year BETWEEN 1 AND 6),
  hostel_or_area TEXT,
  business_name TEXT,
  vendor_type TEXT CHECK (
    vendor_type IS NULL
    OR vendor_type IN ('LANDLORD', 'VEHICLE_RENTAL', 'SERVICE_PROVIDER')
  ),
  area_landmark TEXT,
  id_verification_status public.id_verification_status NOT NULL DEFAULT 'UNVERIFIED_V1',
  id_card_storage_path TEXT,
  rating_avg NUMERIC(3, 2) NOT NULL DEFAULT 0.00 CHECK (rating_avg >= 0 AND rating_avg <= 5),
  rating_count INTEGER NOT NULL DEFAULT 0 CHECK (rating_count >= 0),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_profiles_campus_role ON public.profiles (campus_id, role);

-- 3. listings
CREATE TABLE public.listings (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  campus_id UUID NOT NULL REFERENCES public.campuses(id) ON DELETE RESTRICT,
  listing_type public.listing_type NOT NULL,
  category TEXT NOT NULL CHECK (char_length(trim(category)) > 0),
  title TEXT NOT NULL CHECK (char_length(trim(title)) > 0),
  description TEXT NOT NULL DEFAULT '',
  condition TEXT,
  price_paise BIGINT NOT NULL,
  price_unit public.price_unit NOT NULL DEFAULT 'ITEM',
  is_negotiable BOOLEAN NOT NULL DEFAULT false,
  meetup_or_area TEXT NOT NULL CHECK (char_length(trim(meetup_or_area)) > 0),
  distance_meters INTEGER NOT NULL DEFAULT 0 CHECK (distance_meters >= 0),
  attributes JSONB NOT NULL DEFAULT '{}'::jsonb,
  status public.listing_status NOT NULL DEFAULT 'DRAFT',
  is_boosted BOOLEAN NOT NULL DEFAULT false,
  boosted_until TIMESTAMPTZ,
  reserved_until TIMESTAMPTZ,
  expires_at TIMESTAMPTZ,
  rejection_reason TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT listings_price_positive_chk CHECK (
    (status = 'DRAFT' AND price_paise >= 0) OR price_paise > 0
  )
);

CREATE INDEX idx_listings_feed
  ON public.listings (campus_id, status, listing_type, is_boosted DESC, created_at DESC);

CREATE INDEX idx_listings_owner
  ON public.listings (owner_id, status, created_at DESC);

CREATE INDEX idx_listings_reserved_until
  ON public.listings (reserved_until)
  WHERE status = 'RESERVED';

CREATE INDEX idx_listings_expires_at
  ON public.listings (expires_at)
  WHERE status = 'ACTIVE';

CREATE INDEX idx_listings_boosted_until
  ON public.listings (boosted_until)
  WHERE is_boosted = true;

-- 4. listing_images
CREATE TABLE public.listing_images (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  listing_id UUID NOT NULL REFERENCES public.listings(id) ON DELETE CASCADE,
  storage_path TEXT NOT NULL CHECK (char_length(trim(storage_path)) > 0),
  sort_order INTEGER NOT NULL DEFAULT 0 CHECK (sort_order >= 0),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_listing_images_listing_order
  ON public.listing_images (listing_id, sort_order);

-- 5. bookmarks
CREATE TABLE public.bookmarks (
  user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  listing_id UUID NOT NULL REFERENCES public.listings(id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, listing_id)
);

CREATE INDEX idx_bookmarks_listing ON public.bookmarks (listing_id);

-- 6. conversations
CREATE TABLE public.conversations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  listing_id UUID NOT NULL REFERENCES public.listings(id) ON DELETE CASCADE,
  buyer_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  seller_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  last_message_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT conversations_listing_buyer_unique UNIQUE (listing_id, buyer_id),
  CONSTRAINT conversations_buyer_not_seller_chk CHECK (buyer_id <> seller_id)
);

CREATE INDEX idx_conversations_buyer_recent
  ON public.conversations (buyer_id, last_message_at DESC);

CREATE INDEX idx_conversations_seller_recent
  ON public.conversations (seller_id, last_message_at DESC);

-- 7. offers
CREATE TABLE public.offers (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  listing_id UUID NOT NULL REFERENCES public.listings(id) ON DELETE CASCADE,
  conversation_id UUID NOT NULL REFERENCES public.conversations(id) ON DELETE CASCADE,
  buyer_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  seller_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  amount_paise BIGINT NOT NULL CHECK (amount_paise > 0),
  rental_days INTEGER CHECK (rental_days IS NULL OR rental_days > 0),
  preferred_date DATE,
  duration_note TEXT,
  guests_or_unit TEXT,
  payment_preference public.settlement_mode NOT NULL DEFAULT 'OFFLINE_MEETUP',
  status public.offer_status NOT NULL DEFAULT 'PENDING',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT offers_buyer_not_seller_chk CHECK (buyer_id <> seller_id)
);

CREATE INDEX idx_offers_listing_status
  ON public.offers (listing_id, status);

CREATE INDEX idx_offers_conversation_created
  ON public.offers (conversation_id, created_at DESC);

-- 8. messages
CREATE TABLE public.messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  conversation_id UUID NOT NULL REFERENCES public.conversations(id) ON DELETE CASCADE,
  sender_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  msg_type public.msg_type NOT NULL DEFAULT 'TEXT',
  body TEXT NOT NULL DEFAULT '',
  offer_id UUID REFERENCES public.offers(id) ON DELETE SET NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_messages_conversation_created
  ON public.messages (conversation_id, created_at ASC);

-- 9. transactions (Escrow-ready P2P deals & completed vendor inquiries)
CREATE TABLE public.transactions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  listing_id UUID NOT NULL REFERENCES public.listings(id) ON DELETE CASCADE,
  offer_id UUID REFERENCES public.offers(id) ON DELETE SET NULL,
  buyer_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  seller_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  transaction_kind public.transaction_kind NOT NULL,
  amount_paise BIGINT NOT NULL CHECK (amount_paise >= 0),
  platform_fee_paise BIGINT NOT NULL DEFAULT 0 CHECK (platform_fee_paise >= 0),
  settlement_mode public.settlement_mode NOT NULL DEFAULT 'OFFLINE_MEETUP',
  handoff_code TEXT CHECK (handoff_code IS NULL OR handoff_code ~ '^[0-9]{4}$'),
  status public.transaction_status NOT NULL DEFAULT 'RESERVED',
  completed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT transactions_buyer_not_seller_chk CHECK (buyer_id <> seller_id)
);

CREATE UNIQUE INDEX idx_transactions_one_reserved_p2p_per_listing
  ON public.transactions (listing_id)
  WHERE transaction_kind = 'P2P_DEAL' AND status = 'RESERVED';

CREATE UNIQUE INDEX idx_transactions_offer_unique
  ON public.transactions (offer_id)
  WHERE offer_id IS NOT NULL;

CREATE INDEX idx_transactions_participants
  ON public.transactions (buyer_id, seller_id, created_at DESC);

-- 10. vendor_ad_payments (Admin-verified offline UPI monetization)
CREATE TABLE public.vendor_ad_payments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  listing_id UUID NOT NULL REFERENCES public.listings(id) ON DELETE CASCADE,
  vendor_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  includes_base_30d BOOLEAN NOT NULL DEFAULT true,
  includes_boost_7d BOOLEAN NOT NULL DEFAULT false,
  amount_paise BIGINT NOT NULL CHECK (amount_paise > 0),
  upi_utr TEXT NOT NULL CHECK (char_length(trim(upi_utr)) >= 6),
  proof_storage_path TEXT,
  status public.payment_review_status NOT NULL DEFAULT 'PENDING',
  reviewed_by UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  rejection_reason TEXT,
  reviewed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT vendor_ad_payments_package_chk CHECK (includes_base_30d OR includes_boost_7d)
);

CREATE INDEX idx_vendor_ad_payments_status_created
  ON public.vendor_ad_payments (status, created_at ASC);

CREATE INDEX idx_vendor_ad_payments_listing
  ON public.vendor_ad_payments (listing_id, created_at DESC);

-- 11. reviews
CREATE TABLE public.reviews (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  transaction_id UUID NOT NULL REFERENCES public.transactions(id) ON DELETE CASCADE,
  reviewer_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  reviewee_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  stars SMALLINT NOT NULL CHECK (stars BETWEEN 1 AND 5),
  comment TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT reviews_one_per_reviewer_tx_unique UNIQUE (transaction_id, reviewer_id),
  CONSTRAINT reviews_not_self_chk CHECK (reviewer_id <> reviewee_id)
);

CREATE INDEX idx_reviews_reviewee
  ON public.reviews (reviewee_id, created_at DESC);

-- 12. reports
CREATE TABLE public.reports (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  reporter_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  target_listing_id UUID REFERENCES public.listings(id) ON DELETE CASCADE,
  target_user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE,
  reason TEXT NOT NULL CHECK (char_length(trim(reason)) > 0),
  status TEXT NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'REVIEWED', 'RESOLVED', 'DISMISSED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT reports_target_chk CHECK (target_listing_id IS NOT NULL OR target_user_id IS NOT NULL)
);

CREATE INDEX idx_reports_status_created
  ON public.reports (status, created_at DESC);

-- 13. app_config
CREATE TABLE public.app_config (
  key TEXT PRIMARY KEY,
  value_json JSONB NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
