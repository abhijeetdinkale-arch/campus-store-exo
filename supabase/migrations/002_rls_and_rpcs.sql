-- 002_rls_and_rpcs.sql
-- Campus Marketplace — Strict Auth-Gated RLS Policies (Zero anon policies),
-- Guard Triggers, Atomic RPCs, Rating Sync, and Guarded pg_cron Jobs.

-- ============================================================================
-- Helper Functions
-- ============================================================================

CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM public.profiles
    WHERE id = auth.uid()
      AND role = 'ADMIN'
  );
$$;

REVOKE ALL ON FUNCTION public.is_admin() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_admin() TO authenticated;

CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
  NEW.updated_at := now();
  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_profiles_updated_at
  BEFORE UPDATE ON public.profiles
  FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE TRIGGER trg_listings_updated_at
  BEFORE UPDATE ON public.listings
  FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE TRIGGER trg_offers_updated_at
  BEFORE UPDATE ON public.offers
  FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE TRIGGER trg_transactions_updated_at
  BEFORE UPDATE ON public.transactions
  FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE TRIGGER trg_app_config_updated_at
  BEFORE UPDATE ON public.app_config
  FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- Profile Triggers (Domain Verification + Sensitive Column Guard)
-- ============================================================================

CREATE OR REPLACE FUNCTION public.handle_profile_before_write()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
  v_email TEXT;
  v_email_domain TEXT;
  v_allowed_domains TEXT[];
  v_domain TEXT;
  v_norm TEXT;
  v_domain_matched BOOLEAN := false;
BEGIN
  -- Guard client-side writes to rating and privilege fields
  IF TG_OP = 'INSERT' THEN
    IF auth.uid() IS NOT NULL AND NOT public.is_admin() THEN
      IF NEW.role = 'ADMIN' THEN
        RAISE EXCEPTION 'Cannot self-assign ADMIN role';
      END IF;
      NEW.rating_avg := 0.00;
      NEW.rating_count := 0;
      IF NEW.id_verification_status IN ('DOMAIN_VERIFIED', 'ID_VERIFIED') THEN
        NEW.id_verification_status := 'UNVERIFIED_V1';
      END IF;
    END IF;
  ELSIF TG_OP = 'UPDATE' THEN
    IF auth.uid() IS NOT NULL
       AND NOT public.is_admin()
       AND current_setting('app.bypass_profile_guard', true) IS DISTINCT FROM 'true' THEN
      IF NEW.role = 'ADMIN' AND OLD.role <> 'ADMIN' THEN
        RAISE EXCEPTION 'Cannot escalate role to ADMIN';
      END IF;
      IF NEW.role IS DISTINCT FROM OLD.role THEN
        RAISE EXCEPTION 'Cannot switch profile role after signup';
      END IF;
      NEW.rating_avg := OLD.rating_avg;
      NEW.rating_count := OLD.rating_count;
      IF NEW.id_verification_status IS DISTINCT FROM OLD.id_verification_status
         AND NEW.id_verification_status NOT IN ('UNVERIFIED_V1', 'ID_PENDING') THEN
        NEW.id_verification_status := OLD.id_verification_status;
      END IF;
    END IF;
  END IF;

  -- Auto-verify campus email domain for students when campus_id is present;
  -- re-evaluate and reset stale DOMAIN_VERIFIED when campus_id changes.
  IF NEW.role = 'STUDENT' THEN
    IF NEW.campus_id IS NOT NULL THEN
      SELECT email INTO v_email FROM auth.users WHERE id = NEW.id;
      SELECT allowed_domains INTO v_allowed_domains
      FROM public.campuses
      WHERE id = NEW.campus_id AND is_active = true;

      IF v_email IS NOT NULL AND v_allowed_domains IS NOT NULL THEN
        v_email_domain := lower(split_part(v_email, '@', 2));
        FOREACH v_domain IN ARRAY v_allowed_domains LOOP
          v_norm := lower(ltrim(trim(v_domain), '@'));
          IF v_norm <> '' AND (
            v_email_domain = v_norm
            OR (left(v_norm, 1) = '.' AND v_email_domain LIKE '%' || v_norm)
            OR (left(v_norm, 1) <> '.' AND v_email_domain LIKE '%.' || v_norm)
          ) THEN
            v_domain_matched := true;
            EXIT;
          END IF;
        END LOOP;
      END IF;

      IF v_domain_matched AND NEW.id_verification_status = 'UNVERIFIED_V1' THEN
        NEW.id_verification_status := 'DOMAIN_VERIFIED';
      ELSIF TG_OP = 'UPDATE'
            AND NEW.campus_id IS DISTINCT FROM OLD.campus_id
            AND NOT v_domain_matched
            AND NEW.id_verification_status = 'DOMAIN_VERIFIED' THEN
        NEW.id_verification_status := 'UNVERIFIED_V1';
      END IF;
    ELSIF TG_OP = 'UPDATE'
          AND NEW.campus_id IS DISTINCT FROM OLD.campus_id
          AND NEW.id_verification_status = 'DOMAIN_VERIFIED' THEN
      NEW.id_verification_status := 'UNVERIFIED_V1';
    END IF;
  END IF;

  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_profiles_before_write
  BEFORE INSERT OR UPDATE ON public.profiles
  FOR EACH ROW EXECUTE FUNCTION public.handle_profile_before_write();

-- ============================================================================
-- Listing & Listing Image Guard Triggers
-- ============================================================================

CREATE OR REPLACE FUNCTION public.guard_listings_mutations()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_is_vendor_type BOOLEAN;
  v_is_bypass BOOLEAN;
BEGIN
  v_is_bypass := current_setting('app.bypass_listing_guard', true) = 'true';
  v_is_vendor_type := NEW.listing_type IN (
    'VENDOR_ROOM', 'VENDOR_BIKE', 'VENDOR_CAR', 'VENDOR_SERVICE'
  );

  IF TG_OP = 'INSERT' THEN
    IF auth.uid() IS NOT NULL AND NOT public.is_admin() AND NOT v_is_bypass THEN
      NEW.is_boosted := false;
      NEW.boosted_until := NULL;
      NEW.reserved_until := NULL;
      NEW.rejection_reason := NULL;

      IF NOT v_is_vendor_type AND NEW.status = 'ACTIVE' THEN
        NEW.expires_at := now() + interval '30 days';
      ELSE
        NEW.expires_at := NULL;
      END IF;
    ELSIF NOT v_is_vendor_type AND NEW.status = 'ACTIVE' AND NEW.expires_at IS NULL THEN
      NEW.expires_at := now() + interval '30 days';
    END IF;
    RETURN NEW;
  END IF;

  -- TG_OP = 'UPDATE'
  IF v_is_bypass OR auth.uid() IS NULL OR public.is_admin() THEN
    RETURN NEW;
  END IF;

  -- Direct client update guards
  IF NEW.owner_id IS DISTINCT FROM OLD.owner_id THEN
    RAISE EXCEPTION 'Cannot transfer listing ownership';
  END IF;
  IF NEW.listing_type IS DISTINCT FROM OLD.listing_type THEN
    RAISE EXCEPTION 'Cannot change listing_type after creation';
  END IF;

  -- Preserve server-managed fields
  NEW.is_boosted := OLD.is_boosted;
  NEW.boosted_until := OLD.boosted_until;
  NEW.reserved_until := OLD.reserved_until;
  NEW.expires_at := OLD.expires_at;
  NEW.rejection_reason := OLD.rejection_reason;

  -- Validate client-initiated status transitions
  IF NEW.status IS DISTINCT FROM OLD.status THEN
    IF NOT v_is_vendor_type THEN
      IF NOT (
        (OLD.status = 'DRAFT' AND NEW.status = 'ACTIVE')
        OR (OLD.status = 'ACTIVE' AND NEW.status IN ('DRAFT', 'EXPIRED'))
        OR (OLD.status = 'EXPIRED' AND NEW.status = 'ACTIVE')
      ) THEN
        RAISE EXCEPTION 'Invalid P2P status transition from % to %', OLD.status, NEW.status;
      END IF;

      IF NEW.status = 'ACTIVE' THEN
        NEW.expires_at := now() + interval '30 days';
      END IF;
    ELSE
      IF NOT (
        (OLD.status IN ('DRAFT', 'REJECTED', 'EXPIRED') AND NEW.status = 'PENDING_REVIEW')
        OR (OLD.status = 'ACTIVE' AND NEW.status IN ('DRAFT', 'EXPIRED'))
      ) THEN
        RAISE EXCEPTION 'Invalid vendor status transition from % to %', OLD.status, NEW.status;
      END IF;

      IF NEW.status = 'PENDING_REVIEW' THEN
        NEW.rejection_reason := NULL;
      END IF;
    END IF;
  END IF;

  -- Bait-and-switch protection: editing title, price_paise, or description on an ACTIVE
  -- VENDOR_* listing automatically resets status to PENDING_REVIEW (free re-review).
  IF v_is_vendor_type
     AND OLD.status = 'ACTIVE'
     AND NEW.status = 'ACTIVE'
     AND (
       NEW.title IS DISTINCT FROM OLD.title
       OR NEW.price_paise IS DISTINCT FROM OLD.price_paise
       OR NEW.description IS DISTINCT FROM OLD.description
     ) THEN
    NEW.status := 'PENDING_REVIEW';
  END IF;

  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_listings_guard_mutations
  BEFORE INSERT OR UPDATE ON public.listings
  FOR EACH ROW EXECUTE FUNCTION public.guard_listings_mutations();

CREATE OR REPLACE FUNCTION public.reset_vendor_listing_on_image_change()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_listing_id UUID;
BEGIN
  IF auth.uid() IS NULL
     OR public.is_admin()
     OR current_setting('app.bypass_listing_guard', true) = 'true' THEN
    RETURN NULL;
  END IF;

  v_listing_id := CASE WHEN TG_OP = 'DELETE' THEN OLD.listing_id ELSE NEW.listing_id END;

  PERFORM set_config('app.bypass_listing_guard', 'true', true);
  UPDATE public.listings
  SET status = 'PENDING_REVIEW',
      updated_at = now()
  WHERE id = v_listing_id
    AND status = 'ACTIVE'
    AND listing_type IN ('VENDOR_ROOM', 'VENDOR_BIKE', 'VENDOR_CAR', 'VENDOR_SERVICE');

  RETURN NULL;
END;
$$;

CREATE TRIGGER trg_listing_images_vendor_re_review
  AFTER INSERT OR UPDATE OR DELETE ON public.listing_images
  FOR EACH ROW EXECUTE FUNCTION public.reset_vendor_listing_on_image_change();

-- ============================================================================
-- Chat & Offer Triggers + Review Rating Sync
-- ============================================================================

CREATE OR REPLACE FUNCTION public.bump_conversation_last_message_at()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
  UPDATE public.conversations
  SET last_message_at = NEW.created_at
  WHERE id = NEW.conversation_id;
  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_messages_bump_conversation
  AFTER INSERT ON public.messages
  FOR EACH ROW EXECUTE FUNCTION public.bump_conversation_last_message_at();

CREATE OR REPLACE FUNCTION public.guard_offers_mutations()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
  IF current_setting('app.bypass_offer_guard', true) = 'true'
     OR auth.uid() IS NULL
     OR public.is_admin() THEN
    RETURN NEW;
  END IF;

  NEW.created_at := OLD.created_at;

  IF NEW.listing_id IS DISTINCT FROM OLD.listing_id
     OR NEW.conversation_id IS DISTINCT FROM OLD.conversation_id
     OR NEW.buyer_id IS DISTINCT FROM OLD.buyer_id
     OR NEW.seller_id IS DISTINCT FROM OLD.seller_id THEN
    RAISE EXCEPTION 'Cannot modify immutable offer participants or listing';
  END IF;

  IF NEW.amount_paise IS DISTINCT FROM OLD.amount_paise
     OR NEW.rental_days IS DISTINCT FROM OLD.rental_days
     OR NEW.preferred_date IS DISTINCT FROM OLD.preferred_date
     OR NEW.duration_note IS DISTINCT FROM OLD.duration_note
     OR NEW.guests_or_unit IS DISTINCT FROM OLD.guests_or_unit
     OR NEW.payment_preference IS DISTINCT FROM OLD.payment_preference THEN
    RAISE EXCEPTION 'Offer amount and terms are immutable after creation; create a new offer to counter';
  END IF;

  IF NEW.status IS DISTINCT FROM OLD.status THEN
    IF OLD.status IN ('ACCEPTED', 'DECLINED', 'EXPIRED') THEN
      RAISE EXCEPTION 'Cannot change offer status once %', OLD.status;
    END IF;

    IF NEW.status = 'ACCEPTED' THEN
      RAISE EXCEPTION 'Offers can only be accepted via accept_offer or confirm_vendor_inquiry';
    END IF;

    IF NEW.status NOT IN ('COUNTERED', 'DECLINED') THEN
      RAISE EXCEPTION 'Invalid direct offer status transition from % to %', OLD.status, NEW.status;
    END IF;
  END IF;

  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_offers_guard_mutations
  BEFORE UPDATE ON public.offers
  FOR EACH ROW EXECUTE FUNCTION public.guard_offers_mutations();

CREATE OR REPLACE FUNCTION public.sync_profile_rating()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_reviewee_id UUID;
BEGIN
  v_reviewee_id := CASE WHEN TG_OP = 'DELETE' THEN OLD.reviewee_id ELSE NEW.reviewee_id END;

  PERFORM set_config('app.bypass_profile_guard', 'true', true);
  UPDATE public.profiles p
  SET rating_avg = COALESCE(stats.avg_stars, 0.00),
      rating_count = COALESCE(stats.total_reviews, 0),
      updated_at = now()
  FROM (
    SELECT
      ROUND(AVG(stars)::numeric, 2) AS avg_stars,
      COUNT(*)::integer AS total_reviews
    FROM public.reviews
    WHERE reviewee_id = v_reviewee_id
  ) stats
  WHERE p.id = v_reviewee_id;

  RETURN NULL;
END;
$$;

CREATE TRIGGER trg_reviews_sync_rating
  AFTER INSERT OR UPDATE OR DELETE ON public.reviews
  FOR EACH ROW EXECUTE FUNCTION public.sync_profile_rating();

-- ============================================================================
-- Enable Row Level Security on All 13 Tables (Zero anon policies)
-- ============================================================================

ALTER TABLE public.campuses ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.listings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.listing_images ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bookmarks ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.offers ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.vendor_ad_payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.reviews ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.app_config ENABLE ROW LEVEL SECURITY;

-- 1. campuses
CREATE POLICY campuses_select_authenticated
  ON public.campuses
  FOR SELECT
  TO authenticated
  USING (auth.uid() IS NOT NULL AND (is_active = true OR public.is_admin()));

CREATE POLICY campuses_admin_write
  ON public.campuses
  FOR ALL
  TO authenticated
  USING (public.is_admin())
  WITH CHECK (public.is_admin());

-- 2. profiles
CREATE POLICY profiles_select_authenticated
  ON public.profiles
  FOR SELECT
  TO authenticated
  USING (auth.uid() IS NOT NULL);

CREATE POLICY profiles_insert_self
  ON public.profiles
  FOR INSERT
  TO authenticated
  WITH CHECK (
    auth.uid() = id
    AND role IN ('STUDENT', 'VENDOR')
  );

CREATE POLICY profiles_update_self_or_admin
  ON public.profiles
  FOR UPDATE
  TO authenticated
  USING (auth.uid() = id OR public.is_admin())
  WITH CHECK (auth.uid() = id OR public.is_admin());

-- 3. listings
CREATE POLICY listings_select_authenticated
  ON public.listings
  FOR SELECT
  TO authenticated
  USING (
    auth.uid() IS NOT NULL
    AND (
      status IN ('ACTIVE', 'RESERVED')
      OR owner_id = auth.uid()
      OR public.is_admin()
      OR EXISTS (
        SELECT 1
        FROM public.transactions t
        WHERE t.listing_id = listings.id
          AND t.buyer_id = auth.uid()
      )
    )
  );

CREATE POLICY listings_insert_role_scoped
  ON public.listings
  FOR INSERT
  TO authenticated
  WITH CHECK (
    auth.uid() = owner_id
    AND (
      (
        EXISTS (
          SELECT 1 FROM public.profiles p
          WHERE p.id = auth.uid() AND p.role = 'STUDENT'
        )
        AND listing_type IN ('P2P_SELL', 'P2P_RENT')
        AND status IN ('DRAFT', 'ACTIVE')
      )
      OR (
        EXISTS (
          SELECT 1 FROM public.profiles p
          WHERE p.id = auth.uid() AND p.role = 'VENDOR'
        )
        AND listing_type IN ('VENDOR_ROOM', 'VENDOR_BIKE', 'VENDOR_CAR', 'VENDOR_SERVICE')
        AND status IN ('DRAFT', 'PENDING_REVIEW')
      )
      OR public.is_admin()
    )
  );

CREATE POLICY listings_update_owner_or_admin
  ON public.listings
  FOR UPDATE
  TO authenticated
  USING (auth.uid() = owner_id OR public.is_admin())
  WITH CHECK (auth.uid() = owner_id OR public.is_admin());

CREATE POLICY listings_delete_owner_or_admin
  ON public.listings
  FOR DELETE
  TO authenticated
  USING (
    (auth.uid() = owner_id AND status IN ('DRAFT', 'EXPIRED', 'REJECTED'))
    OR public.is_admin()
  );

-- 4. listing_images
CREATE POLICY listing_images_select_authenticated
  ON public.listing_images
  FOR SELECT
  TO authenticated
  USING (
    auth.uid() IS NOT NULL
    AND EXISTS (
      SELECT 1 FROM public.listings l
      WHERE l.id = listing_images.listing_id
    )
  );

CREATE POLICY listing_images_write_owner_or_admin
  ON public.listing_images
  FOR ALL
  TO authenticated
  USING (
    EXISTS (
      SELECT 1 FROM public.listings l
      WHERE l.id = listing_images.listing_id
        AND (l.owner_id = auth.uid() OR public.is_admin())
    )
  )
  WITH CHECK (
    EXISTS (
      SELECT 1 FROM public.listings l
      WHERE l.id = listing_images.listing_id
        AND (l.owner_id = auth.uid() OR public.is_admin())
    )
  );

-- 5. bookmarks
CREATE POLICY bookmarks_select_self
  ON public.bookmarks
  FOR SELECT
  TO authenticated
  USING (auth.uid() = user_id);

CREATE POLICY bookmarks_insert_self
  ON public.bookmarks
  FOR INSERT
  TO authenticated
  WITH CHECK (
    auth.uid() = user_id
    AND EXISTS (
      SELECT 1 FROM public.listings l
      WHERE l.id = bookmarks.listing_id
        AND l.status IN ('ACTIVE', 'RESERVED')
    )
  );

CREATE POLICY bookmarks_delete_self
  ON public.bookmarks
  FOR DELETE
  TO authenticated
  USING (auth.uid() = user_id);

-- 6. conversations
CREATE POLICY conversations_select_participants
  ON public.conversations
  FOR SELECT
  TO authenticated
  USING (auth.uid() IN (buyer_id, seller_id) OR public.is_admin());

CREATE POLICY conversations_insert_buyer
  ON public.conversations
  FOR INSERT
  TO authenticated
  WITH CHECK (
    auth.uid() = buyer_id
    AND buyer_id <> seller_id
    AND EXISTS (
      SELECT 1 FROM public.listings l
      WHERE l.id = conversations.listing_id
        AND l.owner_id = conversations.seller_id
        AND l.status IN ('ACTIVE', 'RESERVED')
    )
  );

CREATE POLICY conversations_update_participants
  ON public.conversations
  FOR UPDATE
  TO authenticated
  USING (auth.uid() IN (buyer_id, seller_id) OR public.is_admin())
  WITH CHECK (auth.uid() IN (buyer_id, seller_id) OR public.is_admin());

-- 7. offers
CREATE POLICY offers_select_participants
  ON public.offers
  FOR SELECT
  TO authenticated
  USING (auth.uid() IN (buyer_id, seller_id) OR public.is_admin());

CREATE POLICY offers_insert_buyer
  ON public.offers
  FOR INSERT
  TO authenticated
  WITH CHECK (
    auth.uid() = buyer_id
    AND buyer_id <> seller_id
    AND status = 'PENDING'
    AND EXISTS (
      SELECT 1
      FROM public.conversations c
      JOIN public.listings l ON l.id = c.listing_id
      WHERE c.id = offers.conversation_id
        AND c.listing_id = offers.listing_id
        AND c.buyer_id = auth.uid()
        AND c.seller_id = offers.seller_id
        AND l.status = 'ACTIVE'
    )
  );

CREATE POLICY offers_update_participants
  ON public.offers
  FOR UPDATE
  TO authenticated
  USING (auth.uid() IN (buyer_id, seller_id) OR public.is_admin())
  WITH CHECK (auth.uid() IN (buyer_id, seller_id) OR public.is_admin());

-- 8. messages
CREATE POLICY messages_select_participants
  ON public.messages
  FOR SELECT
  TO authenticated
  USING (
    EXISTS (
      SELECT 1 FROM public.conversations c
      WHERE c.id = messages.conversation_id
        AND (auth.uid() IN (c.buyer_id, c.seller_id) OR public.is_admin())
    )
  );

CREATE POLICY messages_insert_participant
  ON public.messages
  FOR INSERT
  TO authenticated
  WITH CHECK (
    auth.uid() = sender_id
    AND EXISTS (
      SELECT 1 FROM public.conversations c
      WHERE c.id = messages.conversation_id
        AND auth.uid() IN (c.buyer_id, c.seller_id)
    )
  );

-- 9. transactions (mutations via SECURITY DEFINER RPCs or ADMIN only;
--    handoff_code is withheld from direct SELECT and exposed only to buyer_id via get_buyer_handoff_code)
REVOKE ALL ON public.transactions FROM PUBLIC;
REVOKE ALL ON public.transactions FROM authenticated;
GRANT SELECT (
  id,
  listing_id,
  offer_id,
  buyer_id,
  seller_id,
  transaction_kind,
  amount_paise,
  platform_fee_paise,
  settlement_mode,
  status,
  completed_at,
  created_at,
  updated_at
) ON public.transactions TO authenticated;

CREATE POLICY transactions_select_participants
  ON public.transactions
  FOR SELECT
  TO authenticated
  USING (auth.uid() IN (buyer_id, seller_id) OR public.is_admin());

CREATE POLICY transactions_admin_write
  ON public.transactions
  FOR ALL
  TO authenticated
  USING (public.is_admin())
  WITH CHECK (public.is_admin());

-- 10. vendor_ad_payments
CREATE POLICY vendor_ad_payments_select_owner_or_admin
  ON public.vendor_ad_payments
  FOR SELECT
  TO authenticated
  USING (auth.uid() = vendor_id OR public.is_admin());

CREATE POLICY vendor_ad_payments_insert_vendor
  ON public.vendor_ad_payments
  FOR INSERT
  TO authenticated
  WITH CHECK (
    auth.uid() = vendor_id
    AND status = 'PENDING'
    AND reviewed_by IS NULL
    AND reviewed_at IS NULL
    AND rejection_reason IS NULL
    AND EXISTS (
      SELECT 1 FROM public.listings l
      WHERE l.id = vendor_ad_payments.listing_id
        AND l.owner_id = auth.uid()
        AND l.listing_type IN ('VENDOR_ROOM', 'VENDOR_BIKE', 'VENDOR_CAR', 'VENDOR_SERVICE')
    )
  );

CREATE POLICY vendor_ad_payments_admin_update
  ON public.vendor_ad_payments
  FOR UPDATE
  TO authenticated
  USING (public.is_admin())
  WITH CHECK (public.is_admin());

-- 11. reviews
CREATE POLICY reviews_select_authenticated
  ON public.reviews
  FOR SELECT
  TO authenticated
  USING (auth.uid() IS NOT NULL);

CREATE POLICY reviews_insert_tx_participant
  ON public.reviews
  FOR INSERT
  TO authenticated
  WITH CHECK (
    auth.uid() = reviewer_id
    AND reviewer_id <> reviewee_id
    AND EXISTS (
      SELECT 1 FROM public.transactions t
      WHERE t.id = reviews.transaction_id
        AND t.status = 'COMPLETED'
        AND (
          (t.buyer_id = auth.uid() AND t.seller_id = reviews.reviewee_id)
          OR (
            t.transaction_kind = 'P2P_DEAL'
            AND t.seller_id = auth.uid()
            AND t.buyer_id = reviews.reviewee_id
          )
        )
    )
  );

-- 12. reports
CREATE POLICY reports_select_own_or_admin
  ON public.reports
  FOR SELECT
  TO authenticated
  USING (auth.uid() = reporter_id OR public.is_admin());

CREATE POLICY reports_insert_authenticated
  ON public.reports
  FOR INSERT
  TO authenticated
  WITH CHECK (
    auth.uid() = reporter_id
    AND status = 'OPEN'
  );

CREATE POLICY reports_admin_update
  ON public.reports
  FOR UPDATE
  TO authenticated
  USING (public.is_admin())
  WITH CHECK (public.is_admin());

-- 13. app_config
CREATE POLICY app_config_select_authenticated
  ON public.app_config
  FOR SELECT
  TO authenticated
  USING (auth.uid() IS NOT NULL);

CREATE POLICY app_config_admin_write
  ON public.app_config
  FOR ALL
  TO authenticated
  USING (public.is_admin())
  WITH CHECK (public.is_admin());

-- ============================================================================
-- Atomic RPCs
-- ============================================================================

-- 1. accept_offer(p_offer_id uuid) returns uuid
CREATE OR REPLACE FUNCTION public.accept_offer(p_offer_id uuid)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_caller UUID := auth.uid();
  v_offer public.offers%ROWTYPE;
  v_listing public.listings%ROWTYPE;
  v_code TEXT;
  v_tx_id UUID;
BEGIN
  IF v_caller IS NULL THEN
    RAISE EXCEPTION 'Authentication required';
  END IF;

  SELECT * INTO v_offer
  FROM public.offers
  WHERE id = p_offer_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Offer % not found', p_offer_id;
  END IF;

  IF v_offer.seller_id <> v_caller THEN
    RAISE EXCEPTION 'Only the listing seller can accept this offer';
  END IF;

  IF v_offer.status <> 'PENDING' THEN
    RAISE EXCEPTION 'Offer % is not pending (status: %)', p_offer_id, v_offer.status;
  END IF;

  SELECT * INTO v_listing
  FROM public.listings
  WHERE id = v_offer.listing_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Listing % not found', v_offer.listing_id;
  END IF;

  IF v_listing.listing_type NOT IN ('P2P_SELL', 'P2P_RENT') THEN
    RAISE EXCEPTION 'accept_offer is only supported for P2P listings (got %)', v_listing.listing_type;
  END IF;

  IF v_listing.status <> 'ACTIVE' THEN
    RAISE EXCEPTION 'Listing is not active (status: %)', v_listing.status;
  END IF;

  v_code := lpad((floor(random() * 10000))::int::text, 4, '0');

  PERFORM set_config('app.bypass_listing_guard', 'true', true);
  PERFORM set_config('app.bypass_offer_guard', 'true', true);

  UPDATE public.listings
  SET status = 'RESERVED',
      reserved_until = now() + interval '24 hours',
      updated_at = now()
  WHERE id = v_listing.id;

  UPDATE public.offers
  SET status = 'ACCEPTED',
      updated_at = now()
  WHERE id = p_offer_id;

  UPDATE public.offers
  SET status = 'DECLINED',
      updated_at = now()
  WHERE listing_id = v_listing.id
    AND id <> p_offer_id
    AND status IN ('PENDING', 'COUNTERED');

  INSERT INTO public.transactions (
    listing_id,
    offer_id,
    buyer_id,
    seller_id,
    transaction_kind,
    amount_paise,
    platform_fee_paise,
    settlement_mode,
    handoff_code,
    status
  ) VALUES (
    v_listing.id,
    p_offer_id,
    v_offer.buyer_id,
    v_offer.seller_id,
    'P2P_DEAL',
    v_offer.amount_paise,
    0,
    v_offer.payment_preference,
    v_code,
    'RESERVED'
  )
  RETURNING id INTO v_tx_id;

  INSERT INTO public.messages (
    conversation_id,
    sender_id,
    msg_type,
    body,
    offer_id
  ) VALUES (
    v_offer.conversation_id,
    v_caller,
    'SYSTEM',
    'Offer accepted. Listing reserved for 24 hours; verify the 4-digit handoff code at meetup.',
    p_offer_id
  );

  RETURN v_tx_id;
END;
$$;

REVOKE ALL ON FUNCTION public.accept_offer(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.accept_offer(uuid) TO authenticated;

-- 2. get_buyer_handoff_code(p_transaction_id uuid) returns text
--    Buyer-only accessor so the seller cannot read the 4-digit meetup code before meeting.
CREATE OR REPLACE FUNCTION public.get_buyer_handoff_code(p_transaction_id uuid)
RETURNS text
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_caller UUID := auth.uid();
  v_tx public.transactions%ROWTYPE;
BEGIN
  IF v_caller IS NULL THEN
    RAISE EXCEPTION 'Authentication required';
  END IF;

  SELECT * INTO v_tx
  FROM public.transactions
  WHERE id = p_transaction_id;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Transaction % not found', p_transaction_id;
  END IF;

  IF v_tx.buyer_id <> v_caller THEN
    RAISE EXCEPTION 'Only the transaction buyer can view the handoff code';
  END IF;

  IF v_tx.transaction_kind <> 'P2P_DEAL' THEN
    RAISE EXCEPTION 'Handoff codes are only issued for P2P_DEAL transactions';
  END IF;

  IF v_tx.status <> 'RESERVED' THEN
    RAISE EXCEPTION 'Handoff code is only available while transaction is RESERVED (status: %)', v_tx.status;
  END IF;

  RETURN v_tx.handoff_code;
END;
$$;

REVOKE ALL ON FUNCTION public.get_buyer_handoff_code(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_buyer_handoff_code(uuid) TO authenticated;

-- 3. confirm_handoff(p_transaction_id uuid, p_code text) returns void
--    Seller-only confirmation using the 4-digit code presented by the buyer at meetup.
CREATE OR REPLACE FUNCTION public.confirm_handoff(p_transaction_id uuid, p_code text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_caller UUID := auth.uid();
  v_tx public.transactions%ROWTYPE;
  v_listing public.listings%ROWTYPE;
  v_next_status public.listing_status;
  v_conv_id UUID;
BEGIN
  IF v_caller IS NULL THEN
    RAISE EXCEPTION 'Authentication required';
  END IF;

  -- Lock listings before transactions to match release_expired_reservations() and accept_offer()
  SELECT * INTO v_listing
  FROM public.listings
  WHERE id = (
    SELECT listing_id
    FROM public.transactions
    WHERE id = p_transaction_id
  )
  FOR UPDATE;

  SELECT * INTO v_tx
  FROM public.transactions
  WHERE id = p_transaction_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Transaction % not found', p_transaction_id;
  END IF;

  IF v_tx.seller_id <> v_caller THEN
    RAISE EXCEPTION 'Only the transaction seller can confirm handoff';
  END IF;

  IF v_tx.transaction_kind <> 'P2P_DEAL' THEN
    RAISE EXCEPTION 'confirm_handoff is only valid for P2P_DEAL transactions';
  END IF;

  IF v_tx.status <> 'RESERVED' THEN
    RAISE EXCEPTION 'Transaction % is not in RESERVED state (status: %)', p_transaction_id, v_tx.status;
  END IF;

  IF v_listing.id IS NULL OR v_listing.id <> v_tx.listing_id THEN
    RAISE EXCEPTION 'Listing % not found', v_tx.listing_id;
  END IF;

  IF v_listing.status <> 'RESERVED' THEN
    RAISE EXCEPTION 'Listing is not reserved (status: %)', v_listing.status;
  END IF;

  IF v_listing.reserved_until IS NULL OR v_listing.reserved_until < now() THEN
    RAISE EXCEPTION 'Reservation has expired';
  END IF;

  IF p_code IS NULL OR v_tx.handoff_code IS DISTINCT FROM trim(p_code) THEN
    RAISE EXCEPTION 'Invalid handoff code';
  END IF;

  v_next_status := CASE v_listing.listing_type
    WHEN 'P2P_SELL' THEN 'SOLD'::public.listing_status
    WHEN 'P2P_RENT' THEN 'RENTED_OUT'::public.listing_status
    ELSE NULL
  END;

  IF v_next_status IS NULL THEN
    RAISE EXCEPTION 'Unsupported listing type for handoff: %', v_listing.listing_type;
  END IF;

  PERFORM set_config('app.bypass_listing_guard', 'true', true);

  UPDATE public.transactions
  SET status = 'COMPLETED',
      completed_at = now(),
      updated_at = now()
  WHERE id = p_transaction_id;

  UPDATE public.listings
  SET status = v_next_status,
      reserved_until = NULL,
      updated_at = now()
  WHERE id = v_listing.id;

  IF v_tx.offer_id IS NOT NULL THEN
    SELECT conversation_id INTO v_conv_id
    FROM public.offers
    WHERE id = v_tx.offer_id;

    IF v_conv_id IS NOT NULL THEN
      INSERT INTO public.messages (
        conversation_id,
        sender_id,
        msg_type,
        body,
        offer_id
      ) VALUES (
        v_conv_id,
        v_caller,
        'SYSTEM',
        'Handoff confirmed! Transaction completed.',
        v_tx.offer_id
      );
    END IF;
  END IF;
END;
$$;

REVOKE ALL ON FUNCTION public.confirm_handoff(uuid, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.confirm_handoff(uuid, text) TO authenticated;

-- 3. relist_listing(p_listing_id uuid) returns void
CREATE OR REPLACE FUNCTION public.relist_listing(p_listing_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_caller UUID := auth.uid();
  v_listing public.listings%ROWTYPE;
BEGIN
  IF v_caller IS NULL THEN
    RAISE EXCEPTION 'Authentication required';
  END IF;

  SELECT * INTO v_listing
  FROM public.listings
  WHERE id = p_listing_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Listing % not found', p_listing_id;
  END IF;

  IF v_listing.owner_id <> v_caller THEN
    RAISE EXCEPTION 'Only the listing owner can relist';
  END IF;

  IF v_listing.listing_type NOT IN ('P2P_SELL', 'P2P_RENT') THEN
    RAISE EXCEPTION 'relist_listing is only valid for P2P listings';
  END IF;

  IF NOT (
    (v_listing.listing_type = 'P2P_RENT' AND v_listing.status = 'RENTED_OUT')
    OR v_listing.status = 'EXPIRED'
  ) THEN
    RAISE EXCEPTION 'Listing cannot be relisted from status %', v_listing.status;
  END IF;

  PERFORM set_config('app.bypass_listing_guard', 'true', true);

  UPDATE public.listings
  SET status = 'ACTIVE',
      reserved_until = NULL,
      expires_at = now() + interval '30 days',
      updated_at = now()
  WHERE id = p_listing_id;
END;
$$;

REVOKE ALL ON FUNCTION public.relist_listing(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.relist_listing(uuid) TO authenticated;

-- 4. confirm_vendor_inquiry(p_offer_id uuid) returns uuid
CREATE OR REPLACE FUNCTION public.confirm_vendor_inquiry(p_offer_id uuid)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_caller UUID := auth.uid();
  v_offer public.offers%ROWTYPE;
  v_listing public.listings%ROWTYPE;
  v_tx_id UUID;
BEGIN
  IF v_caller IS NULL THEN
    RAISE EXCEPTION 'Authentication required';
  END IF;

  SELECT * INTO v_offer
  FROM public.offers
  WHERE id = p_offer_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Inquiry/offer % not found', p_offer_id;
  END IF;

  IF v_offer.seller_id <> v_caller THEN
    RAISE EXCEPTION 'Only the vendor owner can confirm this inquiry';
  END IF;

  IF v_offer.status <> 'PENDING' THEN
    RAISE EXCEPTION 'Inquiry/offer % is not pending (status: %)', p_offer_id, v_offer.status;
  END IF;

  SELECT * INTO v_listing
  FROM public.listings
  WHERE id = v_offer.listing_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Listing % not found', v_offer.listing_id;
  END IF;

  IF v_listing.listing_type NOT IN ('VENDOR_ROOM', 'VENDOR_BIKE', 'VENDOR_CAR', 'VENDOR_SERVICE') THEN
    RAISE EXCEPTION 'confirm_vendor_inquiry is only valid for VENDOR_* listings';
  END IF;

  IF v_listing.status <> 'ACTIVE' THEN
    RAISE EXCEPTION 'Vendor listing must be ACTIVE to confirm inquiries (status: %)', v_listing.status;
  END IF;

  PERFORM set_config('app.bypass_offer_guard', 'true', true);

  -- Mark only this inquiry accepted; keep listing ACTIVE and leave other inquiries untouched
  UPDATE public.offers
  SET status = 'ACCEPTED',
      updated_at = now()
  WHERE id = p_offer_id;

  INSERT INTO public.transactions (
    listing_id,
    offer_id,
    buyer_id,
    seller_id,
    transaction_kind,
    amount_paise,
    platform_fee_paise,
    settlement_mode,
    handoff_code,
    status,
    completed_at
  ) VALUES (
    v_listing.id,
    p_offer_id,
    v_offer.buyer_id,
    v_offer.seller_id,
    'VENDOR_INQUIRY',
    v_offer.amount_paise,
    0,
    v_offer.payment_preference,
    NULL,
    'COMPLETED',
    now()
  )
  RETURNING id INTO v_tx_id;

  INSERT INTO public.messages (
    conversation_id,
    sender_id,
    msg_type,
    body,
    offer_id
  ) VALUES (
    v_offer.conversation_id,
    v_caller,
    'SYSTEM',
    'Visit/booking inquiry confirmed by host. You can now leave a review after your visit.',
    p_offer_id
  );

  RETURN v_tx_id;
END;
$$;

REVOKE ALL ON FUNCTION public.confirm_vendor_inquiry(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.confirm_vendor_inquiry(uuid) TO authenticated;

-- 5. review_vendor_payment(p_payment_id uuid, p_decision text, p_reason text default null) returns void
CREATE OR REPLACE FUNCTION public.review_vendor_payment(
  p_payment_id uuid,
  p_decision text,
  p_reason text default null
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_caller UUID := auth.uid();
  v_decision TEXT;
  v_payment public.vendor_ad_payments%ROWTYPE;
  v_listing public.listings%ROWTYPE;
  v_next_expires TIMESTAMPTZ;
  v_next_boost TIMESTAMPTZ;
BEGIN
  IF v_caller IS NULL OR NOT public.is_admin() THEN
    RAISE EXCEPTION 'Admin privileges required';
  END IF;

  v_decision := upper(trim(coalesce(p_decision, '')));
  IF v_decision NOT IN ('APPROVED', 'REJECTED') THEN
    RAISE EXCEPTION 'Decision must be APPROVED or REJECTED';
  END IF;

  IF v_decision = 'REJECTED' AND char_length(trim(coalesce(p_reason, ''))) = 0 THEN
    RAISE EXCEPTION 'Rejection reason is required when rejecting a payment';
  END IF;

  SELECT * INTO v_payment
  FROM public.vendor_ad_payments
  WHERE id = p_payment_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Payment % not found', p_payment_id;
  END IF;

  IF v_payment.status <> 'PENDING' THEN
    RAISE EXCEPTION 'Payment % has already been reviewed (status: %)', p_payment_id, v_payment.status;
  END IF;

  SELECT * INTO v_listing
  FROM public.listings
  WHERE id = v_payment.listing_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Listing % not found', v_payment.listing_id;
  END IF;

  IF v_listing.listing_type NOT IN ('VENDOR_ROOM', 'VENDOR_BIKE', 'VENDOR_CAR', 'VENDOR_SERVICE') THEN
    RAISE EXCEPTION 'Payment listing % is not a VENDOR_* listing', v_listing.id;
  END IF;

  UPDATE public.vendor_ad_payments
  SET status = v_decision::public.payment_review_status,
      reviewed_by = v_caller,
      rejection_reason = CASE WHEN v_decision = 'REJECTED' THEN trim(p_reason) ELSE NULL END,
      reviewed_at = now()
  WHERE id = p_payment_id;

  PERFORM set_config('app.bypass_listing_guard', 'true', true);

  IF v_decision = 'APPROVED' THEN
    v_next_expires := v_listing.expires_at;
    IF v_payment.includes_base_30d THEN
      v_next_expires := GREATEST(COALESCE(v_listing.expires_at, now()), now()) + interval '30 days';
    END IF;

    v_next_boost := v_listing.boosted_until;
    IF v_payment.includes_boost_7d THEN
      v_next_boost := GREATEST(COALESCE(v_listing.boosted_until, now()), now()) + interval '7 days';
    END IF;

    UPDATE public.listings
    SET status = CASE WHEN v_payment.includes_base_30d THEN 'ACTIVE'::public.listing_status ELSE v_listing.status END,
        expires_at = v_next_expires,
        is_boosted = CASE WHEN v_payment.includes_boost_7d THEN true ELSE v_listing.is_boosted END,
        boosted_until = v_next_boost,
        rejection_reason = CASE WHEN v_payment.includes_base_30d THEN NULL ELSE v_listing.rejection_reason END,
        updated_at = now()
    WHERE id = v_listing.id;
  ELSE
    -- Standalone post-activation boost rejection must not take down an already ACTIVE 30-day listing
    IF v_payment.includes_base_30d AND v_listing.status = 'PENDING_REVIEW' THEN
      UPDATE public.listings
      SET status = 'REJECTED',
          rejection_reason = trim(p_reason),
          updated_at = now()
      WHERE id = v_listing.id;
    END IF;
  END IF;
END;
$$;

REVOKE ALL ON FUNCTION public.review_vendor_payment(uuid, text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.review_vendor_payment(uuid, text, text) TO authenticated;

-- ============================================================================
-- Scheduled Cleanup Functions & Guarded pg_cron Jobs
-- ============================================================================

CREATE OR REPLACE FUNCTION public.release_expired_reservations()
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_released_ids UUID[];
BEGIN
  PERFORM set_config('app.bypass_listing_guard', 'true', true);
  PERFORM set_config('app.bypass_offer_guard', 'true', true);

  WITH updated_listings AS (
    UPDATE public.listings
    SET status = 'ACTIVE',
        reserved_until = NULL,
        updated_at = now()
    WHERE status = 'RESERVED'
      AND reserved_until IS NOT NULL
      AND reserved_until < now()
    RETURNING id
  )
  SELECT array_agg(id) INTO v_released_ids FROM updated_listings;

  IF v_released_ids IS NULL OR array_length(v_released_ids, 1) IS NULL THEN
    RETURN 0;
  END IF;

  UPDATE public.transactions
  SET status = 'CANCELLED',
      updated_at = now()
  WHERE listing_id = ANY(v_released_ids)
    AND transaction_kind = 'P2P_DEAL'
    AND status = 'RESERVED';

  UPDATE public.offers
  SET status = 'EXPIRED',
      updated_at = now()
  WHERE listing_id = ANY(v_released_ids)
    AND status = 'ACCEPTED';

  RETURN array_length(v_released_ids, 1);
END;
$$;

REVOKE ALL ON FUNCTION public.release_expired_reservations() FROM PUBLIC;

CREATE OR REPLACE FUNCTION public.expire_stale_listings()
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_expired_count INTEGER := 0;
BEGIN
  PERFORM set_config('app.bypass_listing_guard', 'true', true);

  WITH expired AS (
    UPDATE public.listings
    SET status = 'EXPIRED',
        is_boosted = false,
        updated_at = now()
    WHERE status = 'ACTIVE'
      AND expires_at IS NOT NULL
      AND expires_at < now()
    RETURNING id
  )
  SELECT count(*) INTO v_expired_count FROM expired;

  UPDATE public.listings
  SET is_boosted = false,
      updated_at = now()
  WHERE is_boosted = true
    AND boosted_until IS NOT NULL
    AND boosted_until < now();

  RETURN v_expired_count;
END;
$$;

REVOKE ALL ON FUNCTION public.expire_stale_listings() FROM PUBLIC;

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'pg_cron') THEN
    IF NOT EXISTS (SELECT 1 FROM cron.job WHERE jobname = 'release-expired-reservations') THEN
      PERFORM cron.schedule(
        'release-expired-reservations',
        '*/15 * * * *',
        'SELECT public.release_expired_reservations();'
      );
    END IF;

    IF NOT EXISTS (SELECT 1 FROM cron.job WHERE jobname = 'expire-stale-listings') THEN
      PERFORM cron.schedule(
        'expire-stale-listings',
        '0 * * * *',
        'SELECT public.expire_stale_listings();'
      );
    END IF;
  END IF;
END
$$;

-- ============================================================================
-- Guarded Supabase Realtime Publication
-- ============================================================================

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
    ALTER PUBLICATION supabase_realtime
      ADD TABLE public.messages, public.offers, public.conversations;
  END IF;
EXCEPTION
  WHEN duplicate_object THEN
    NULL;
END
$$;
