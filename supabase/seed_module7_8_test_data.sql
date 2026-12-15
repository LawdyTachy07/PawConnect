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

select service_id, business_id, service_name, category, price, duration_minutes, capacity,
       available_days, start_time, end_time, is_active
  from public.services
 order by service_id;
