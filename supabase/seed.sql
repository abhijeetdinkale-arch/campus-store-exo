-- seed.sql
-- Initial sample campuses (India) and configurable monetization settings (INR paise).

INSERT INTO public.campuses (id, name, city, state, allowed_domains, is_active)
VALUES
  (
    '11111111-1111-4111-8111-111111111101',
    'VIT Vellore',
    'Vellore',
    'Tamil Nadu',
    ARRAY['vitstudent.ac.in', 'vit.ac.in'],
    true
  ),
  (
    '11111111-1111-4111-8111-111111111102',
    'IIT Bombay',
    'Mumbai',
    'Maharashtra',
    ARRAY['iitb.ac.in'],
    true
  ),
  (
    '11111111-1111-4111-8111-111111111103',
    'NIT Trichy',
    'Tiruchirappalli',
    'Tamil Nadu',
    ARRAY['nitt.edu'],
    true
  ),
  (
    '11111111-1111-4111-8111-111111111104',
    'BITS Pilani',
    'Pilani',
    'Rajasthan',
    ARRAY['pilani.bits-pilani.ac.in', 'bits-pilani.ac.in'],
    true
  ),
  (
    '11111111-1111-4111-8111-111111111105',
    'Delhi University North Campus',
    'New Delhi',
    'Delhi',
    ARRAY['du.ac.in'],
    true
  )
ON CONFLICT (id) DO UPDATE
SET
  name = EXCLUDED.name,
  city = EXCLUDED.city,
  state = EXCLUDED.state,
  allowed_domains = EXCLUDED.allowed_domains,
  is_active = EXCLUDED.is_active;

INSERT INTO public.app_config (key, value_json)
VALUES
  ('standard_30d_paise', '19900'::jsonb),
  ('boost_7d_paise', '9900'::jsonb),
  ('admin_upi_vpa', '"campusmarket@upi"'::jsonb)
ON CONFLICT (key) DO UPDATE
SET
  value_json = EXCLUDED.value_json,
  updated_at = now();
