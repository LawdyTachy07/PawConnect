-- =====================================================================================
-- PawConnect - Module 7 & 8 sample data for System Testing (report sections 5.7 / 5.8)
-- Matches "Shared Test Data" in PawConnect_Test_Cases_M7_M8_Pet_Care_Service.docx.
--
-- RUN THIS RIGHT AFTER TC-SL01 (after you publish "Full Grooming Package" in the app),
-- so the IDs keep the plan's order:
--   Full Grooming Package  (TC-SL01, Happy Paws B0004)     -> S0002
--   Basic Health Check     (this file, Happy Paws B0004)   -> S0003
--   Puppy Obedience Class  (this file, Furry Friends B0005) -> S0004
-- (The old S0001 is deactivated, so every service ID is one higher than in the plan.)
--
-- HOW TO RUN: Supabase Dashboard > SQL Editor > paste > Run.
-- Safe to run again: a service is only added if that business has no service with the same name.
-- =====================================================================================

insert into public.services
  (business_id, service_name, category, description, price, duration_minutes, capacity,
   available_days, start_time, end_time)
select v.business_id, v.service_name, v.category, v.description, v.price, v.duration_minutes, v.capacity,
       v.available_days, v.start_time, v.end_time
from (values
  ('B0004', 'Basic Health Check', 'Veterinary',
   'Physical examination by a licensed vet: weight, heart, teeth, eyes, ears and skin.',
   50.00, 30, 1, array['Mon','Tue','Wed','Thu','Fri'], time '09:00', time '17:00'),
  ('B0005', 'Puppy Obedience Class', 'Training',
   'Small group class teaching sit, stay, recall and leash walking for puppies aged 3 to 8 months.',
   120.00, 60, 6, array['Sat','Sun'], time '09:00', time '13:00')
) as v(business_id, service_name, category, description, price, duration_minutes, capacity,
       available_days, start_time, end_time)
where not exists (
  select 1 from public.services s
   where s.business_id = v.business_id and lower(s.service_name) = lower(v.service_name)
);

-- Check
select service_id, business_id, service_name, category, price, duration_minutes, capacity,
       available_days, start_time, end_time, is_active
  from public.services
 order by service_id;
