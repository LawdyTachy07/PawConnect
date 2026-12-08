-- =====================================================================================
-- PawConnect - Module 7 (Service Listing Management) & Module 8 (Appointment Booking
-- Management), incl. Unique Feature 4: Smart Appointment Scheduling.
--
-- Brings the "services" and "appointments" tables in line with the report:
--   FR 7.1 - 7.5, FR 8.1 - 8.9, Data Dictionary Table 3.10 (SERVICE) and 3.11 (APPOINTMENT).
--
-- HOW TO RUN: Supabase Dashboard > SQL Editor > paste this whole file > Run.
-- Part 1 runs inside one transaction: if any statement fails, nothing is changed.
-- Part 2 (auto-cancel schedule) is separate, because it needs the pg_cron extension.
-- Safe to run again.
-- =====================================================================================

begin;

-- -------------------------------------------------------------------------------------
-- 1. SERVICE table (Table 3.10)
-- -------------------------------------------------------------------------------------

-- FR 7.1 / 7.2: capacity = max bookings that can share one time slot (1-20, default 1)
alter table public.services add column if not exists capacity integer not null default 1;
alter table public.services drop constraint if exists services_capacity_check;
alter table public.services add constraint services_capacity_check check (capacity between 1 and 20);

-- FR 7.5: removed services with booking history are hidden instead of deleted
alter table public.services add column if not exists is_active boolean not null default true;

-- Table 3.10: available_days is TEXT[] e.g. {Mon,Tue,Wed}, 1-7 day codes, no duplicates
create or replace function public.day_codes_unique(days text[])
returns boolean language sql immutable set search_path to '' as $$
  select count(*) = count(distinct d) from unnest(days) as d;
$$;

alter table public.services drop constraint if exists services_available_days_check;
do $$
begin
  if (select data_type from information_schema.columns
       where table_schema = 'public' and table_name = 'services' and column_name = 'available_days') <> 'ARRAY' then
    alter table public.services
      alter column available_days type text[] using string_to_array(available_days::text, ',');
  end if;
end $$;
alter table public.services add constraint services_available_days_check check (
  cardinality(available_days) between 1 and 7
  and available_days <@ array['Mon','Tue','Wed','Thu','Fri','Sat','Sun']
  and public.day_codes_unique(available_days)
);

-- FR 7.2: closing time must leave room for at least one full booking after opening time
alter table public.services drop constraint if exists services_hours_fit_duration_check;
alter table public.services add constraint services_hours_fit_duration_check
  check (end_time - start_time >= make_interval(mins => duration_minutes));

-- FR 7.5: a service with booking history can never be hard-deleted (it would erase the
-- history through ON DELETE CASCADE). Deleting the whole business still cascades.
create or replace function public.guard_service_delete()
returns trigger language plpgsql security definer set search_path to '' as $$
begin
  if pg_trigger_depth() = 1
     and exists (select 1 from public.appointments a where a.service_id = old.service_id) then
    raise exception 'This service has booking history, so it can only be deactivated, not deleted.';
  end if;
  return old;
end $$;

drop trigger if exists services_guard_delete on public.services;
create trigger services_guard_delete
  before delete on public.services
  for each row execute function public.guard_service_delete();

-- -------------------------------------------------------------------------------------
-- 2. APPOINTMENT table (Table 3.11)
-- -------------------------------------------------------------------------------------

alter table public.appointments add column if not exists pet_name varchar(50);
alter table public.appointments add column if not exists booked_price numeric(10,2);
alter table public.appointments add column if not exists cancelled_by varchar(10);
alter table public.appointments add column if not exists updated_at timestamptz not null default now();

-- Fill the new columns for any rows that already exist (the table is empty today)
alter table public.appointments disable trigger appointments_prepare;
update public.appointments a
   set pet_name     = coalesce(a.pet_name, 'Not stated'),
       booked_price = coalesce(a.booked_price, s.price),
       cancelled_by = case when a.appointment_status = 'Cancelled' then coalesce(a.cancelled_by, 'System') end
  from public.services s
 where s.service_id = a.service_id;
alter table public.appointments enable trigger appointments_prepare;

alter table public.appointments alter column pet_name set not null;
alter table public.appointments alter column booked_price set not null;

alter table public.appointments drop constraint if exists appointments_pet_name_check;
alter table public.appointments add constraint appointments_pet_name_check
  check (char_length(btrim(pet_name)) between 1 and 50);

alter table public.appointments drop constraint if exists appointments_booked_price_check;
alter table public.appointments add constraint appointments_booked_price_check check (booked_price > 0.00);

alter table public.appointments drop constraint if exists appointments_remarks_check;
alter table public.appointments add constraint appointments_remarks_check
  check (remarks is null or char_length(remarks) <= 255);

-- FR 8.3 / 8.7: adds 'Rejected' and 'No-Show'
alter table public.appointments drop constraint if exists appointments_appointment_status_check;
alter table public.appointments add constraint appointments_appointment_status_check
  check (appointment_status in ('Pending','Confirmed','Rejected','Completed','Cancelled','No-Show'));

-- FR 8.6: record who cancelled; required when the status is 'Cancelled'
alter table public.appointments drop constraint if exists appointments_cancelled_by_check;
alter table public.appointments add constraint appointments_cancelled_by_check check (
  (cancelled_by is null or cancelled_by in ('User','Business','System'))
  and (appointment_status <> 'Cancelled' or cancelled_by is not null)
);

-- -------------------------------------------------------------------------------------
-- 3. Smart Appointment Scheduling (Unique Feature 4, FR 8.8)
-- -------------------------------------------------------------------------------------

-- How many Pending/Confirmed bookings overlap a time range. SECURITY DEFINER so the
-- count includes other users' bookings, which row-level security hides from the caller.
create or replace function public.count_overlapping_bookings(
  p_service_id varchar, p_date date, p_start time, p_end time, p_exclude_appointment_id varchar default null)
returns integer language sql stable security definer set search_path to '' as $$
  select count(*)::int
    from public.appointments a
   where a.service_id = p_service_id
     and a.appointment_date = p_date
     and a.appointment_status in ('Pending','Confirmed')
     and a.appointment_id is distinct from p_exclude_appointment_id
     and p_start < a.end_time
     and p_end > a.start_time;
$$;

-- Runs before every insert/update of an appointment. Everything here happens inside the
-- same statement, and an advisory lock per service makes concurrent bookings wait their
-- turn, so the availability check and the save are one uninterruptible step (FR 8.8).
create or replace function public.prepare_appointment()
returns trigger language plpgsql security invoker set search_path to '' as $$
declare
  s            public.services%rowtype;
  now_myt      timestamp := now() at time zone 'Asia/Kuala_Lumpur';
  is_system    boolean   := current_user not in ('anon', 'authenticated');  -- SQL editor, scheduled job
  is_customer  boolean;
  is_provider  boolean;
  check_slot   boolean;
  old_start    timestamp;
begin
  select * into s from public.services where service_id = new.service_id;
  if not found then
    raise exception 'Service % does not exist.', new.service_id;
  end if;
  is_customer := coalesce(new.user_id = public.my_user_id(), false);
  is_provider := coalesce(s.business_id = public.my_business_id(), false);

  if tg_op = 'INSERT' then
    -- FR 8.1 / 8.2: new bookings are always Pending, at the current price
    if not s.is_active then
      raise exception 'This service is no longer available for booking.';
    end if;
    new.appointment_status := 'Pending';
    new.booked_price       := s.price;
    new.cancelled_by       := null;
    check_slot := true;
  else
    if new.user_id <> old.user_id or new.service_id <> old.service_id
       or new.booked_price <> old.booked_price or new.created_at <> old.created_at then
      raise exception 'These appointment details cannot be changed.';
    end if;

    old_start  := old.appointment_date + old.start_time;
    check_slot := new.appointment_date <> old.appointment_date or new.start_time <> old.start_time;
    new.cancelled_by := old.cancelled_by;

    if check_slot then
      -- FR 8.5: reschedule
      if not (is_customer or is_system) then
        raise exception 'Only the customer can reschedule this appointment.';
      end if;
      if old.appointment_status not in ('Pending','Confirmed') then
        raise exception 'Only Pending or Confirmed appointments can be rescheduled.';
      end if;
      if old_start <= now_myt then
        raise exception 'This appointment has already started and can no longer be rescheduled.';
      end if;
      new.appointment_status := 'Pending';   -- a rescheduled booking goes back to Pending

    elsif new.appointment_status <> old.appointment_status then
      case new.appointment_status
        when 'Confirmed', 'Rejected' then        -- FR 8.3
          if not (is_provider or is_system) then
            raise exception 'Only the service provider can confirm or reject a booking.';
          end if;
          if old.appointment_status <> 'Pending' then
            raise exception 'Only Pending bookings can be confirmed or rejected.';
          end if;
          if old_start <= now_myt then
            raise exception 'This booking has already passed its start time.';
          end if;

        when 'Cancelled' then                    -- FR 8.6 / 8.9
          if old.appointment_status not in ('Pending','Confirmed') then
            raise exception 'Only Pending or Confirmed appointments can be cancelled.';
          end if;
          if is_system then
            new.cancelled_by := 'System';
          elsif is_customer then
            new.cancelled_by := 'User';
          elsif is_provider then
            new.cancelled_by := 'Business';
          else
            raise exception 'You are not allowed to cancel this appointment.';
          end if;
          if not is_system and old_start <= now_myt then
            raise exception 'This appointment has already started and can no longer be cancelled.';
          end if;

        when 'Completed' then                    -- FR 8.7
          if not (is_provider or is_system) then
            raise exception 'Only the service provider can complete an appointment.';
          end if;
          if old.appointment_status <> 'Confirmed' then
            raise exception 'Only Confirmed appointments can be marked as Completed.';
          end if;
          if now_myt < old.appointment_date + old.end_time then
            raise exception 'An appointment can only be marked as Completed after its end time.';
          end if;

        when 'No-Show' then                      -- FR 8.7
          if not (is_provider or is_system) then
            raise exception 'Only the service provider can mark a No-Show.';
          end if;
          if old.appointment_status <> 'Confirmed' then
            raise exception 'Only Confirmed appointments can be marked as No-Show.';
          end if;
          if now_myt < old_start then
            raise exception 'An appointment can only be marked as No-Show after its start time.';
          end if;

        else
          raise exception 'An appointment cannot be changed from % to %.', old.appointment_status, new.appointment_status;
      end case;
    end if;

    if not check_slot then
      new.end_time := old.end_time;   -- FR 7.4: later service changes never alter existing bookings
    end if;
  end if;

  if check_slot then
    -- FR 8.8 checks, all inside this one step
    new.end_time := new.start_time + make_interval(mins => s.duration_minutes);

    if not (to_char(new.appointment_date, 'Dy') = any (s.available_days)) then
      raise exception 'This service is not available on %. Please choose another date.', to_char(new.appointment_date, 'FMDay');
    end if;

    if new.start_time < s.start_time or new.end_time <= new.start_time or new.end_time > s.end_time then
      raise exception 'The full appointment must fit between % and %.', left(s.start_time::text, 5), left(s.end_time::text, 5);
    end if;

    -- slots start every 30 minutes (or every duration, if the service is shorter than 30 minutes)
    if (extract(epoch from (new.start_time - s.start_time))::int / 60) % least(s.duration_minutes, 30) <> 0 then
      raise exception 'Please choose one of the listed time slots.';
    end if;

    if new.appointment_date + new.start_time <= now_myt then
      raise exception 'This time slot has already passed (Malaysia time). Please choose a later slot.';
    end if;

    perform pg_advisory_xact_lock(hashtext('pawconnect-service-slot:' || new.service_id));
    if public.count_overlapping_bookings(new.service_id, new.appointment_date, new.start_time,
                                         new.end_time, new.appointment_id) >= s.capacity then
      raise exception 'This time slot is fully booked. Please choose another time.';
    end if;
  end if;

  new.updated_at := now();
  return new;
end $$;

-- The existing trigger "appointments_prepare" (BEFORE INSERT OR UPDATE) keeps calling it.

-- FR 8.1 / 8.5: every slot of a service on a date, with how many places are left.
-- Pass p_exclude_appointment_id when rescheduling so the booking does not block itself.
create or replace function public.open_slots(
  p_service_id varchar, p_date date, p_exclude_appointment_id varchar default null)
returns table(slot_start time, slot_end time, booked integer, capacity integer, is_open boolean)
language sql stable security definer set search_path to '' as $$
  with s as (
    select * from public.services
     where service_id = p_service_id
       and is_active
       and to_char(p_date, 'Dy') = any (available_days)
  ), slots as (
    select gs::time as st,
           (gs + make_interval(mins => s.duration_minutes))::time as en,
           gs as starts_at,
           s.capacity as cap
      from s,
           generate_series(p_date + s.start_time,
                            p_date + s.end_time - make_interval(mins => s.duration_minutes),
                            make_interval(mins => least(s.duration_minutes, 30))) as gs  -- 30-min slot step
  ), counted as (
    select st, en, starts_at, cap,
           public.count_overlapping_bookings(p_service_id, p_date, st, en, p_exclude_appointment_id) as n
      from slots
  )
  select st, en, n, cap,
         starts_at > (now() at time zone 'Asia/Kuala_Lumpur') and n < cap
    from counted
   order by st;
$$;

-- Older helper, kept for compatibility: only Pending/Confirmed bookings hold a slot
create or replace function public.booked_slots(p_service_id character varying, p_date date)
returns table(start_time time without time zone, end_time time without time zone)
language sql stable security definer set search_path to '' as $$
  select a.start_time, a.end_time from public.appointments a
   where a.service_id = p_service_id and a.appointment_date = p_date
     and a.appointment_status in ('Pending','Confirmed')
   order by a.start_time;
$$;

-- -------------------------------------------------------------------------------------
-- 4. Service changes and removal (FR 7.4, FR 7.5)
-- -------------------------------------------------------------------------------------

-- FR 7.4: future Pending/Confirmed bookings that no longer fit the service's schedule
create or replace function public.appointments_outside_schedule(p_service_id varchar)
returns setof public.appointments
language sql stable security definer set search_path to '' as $$
  select a.*
    from public.appointments a
    join public.services s on s.service_id = a.service_id
   where a.service_id = p_service_id
     and s.business_id = public.my_business_id()
     and a.appointment_status in ('Pending','Confirmed')
     and a.appointment_date + a.start_time > (now() at time zone 'Asia/Kuala_Lumpur')
     and (not (to_char(a.appointment_date, 'Dy') = any (s.available_days))
          or a.start_time < s.start_time
          or a.end_time > s.end_time)
   order by a.appointment_date, a.start_time;
$$;

-- FR 7.5: returns 'deleted' (never booked) or 'deactivated' (has history).
-- Blocked while the service has upcoming Pending or Confirmed appointments.
create or replace function public.remove_service(p_service_id varchar)
returns text language plpgsql security definer set search_path to '' as $$
declare
  s public.services%rowtype;
begin
  select * into s from public.services where service_id = p_service_id for update;
  if not found or s.business_id is distinct from public.my_business_id() then
    raise exception 'Service not found or you are not allowed to remove it.';
  end if;

  if exists (select 1 from public.appointments a
              where a.service_id = p_service_id
                and a.appointment_status in ('Pending','Confirmed')
                and a.appointment_date + a.start_time > (now() at time zone 'Asia/Kuala_Lumpur')) then
    raise exception 'This service still has upcoming Pending or Confirmed appointments. Cancel or finish them before removing the service.';
  end if;

  if exists (select 1 from public.appointments a where a.service_id = p_service_id) then
    update public.services set is_active = false where service_id = p_service_id;
    return 'deactivated';
  end if;

  delete from public.services where service_id = p_service_id;
  return 'deleted';
end $$;

-- -------------------------------------------------------------------------------------
-- 5. FR 8.9: auto-cancel Pending bookings not confirmed by their start time
-- -------------------------------------------------------------------------------------

-- Runs as the table owner, so the trigger records cancelled_by = 'System'.
-- Called every minute by pg_cron (Part 2) and also by the app whenever bookings load.
create or replace function public.expire_pending_appointments()
returns integer language plpgsql security definer set search_path to '' as $$
declare
  n integer;
begin
  update public.appointments
     set appointment_status = 'Cancelled'
   where appointment_status = 'Pending'
     and appointment_date + start_time <= (now() at time zone 'Asia/Kuala_Lumpur');
  get diagnostics n = row_count;
  return n;
end $$;

-- Who may call what
revoke execute on function public.remove_service(varchar) from public, anon;
revoke execute on function public.appointments_outside_schedule(varchar) from public, anon;
revoke execute on function public.expire_pending_appointments() from public, anon;
grant execute on function public.remove_service(varchar) to authenticated;
grant execute on function public.appointments_outside_schedule(varchar) to authenticated;
grant execute on function public.expire_pending_appointments() to authenticated;
grant execute on function public.open_slots(varchar, date, varchar) to anon, authenticated;

commit;

-- Tell the API about the new columns and functions straight away
notify pgrst, 'reload schema';

-- =====================================================================================
-- Part 2 - schedule the auto-cancel every minute (FR 8.9).
-- If this part fails, enable "pg_cron" under Database > Extensions (or Integrations >
-- Cron), then run just this part again. The app also calls the function on every load,
-- so FR 8.9 still holds without it.
-- =====================================================================================
create extension if not exists pg_cron with schema pg_catalog;
select cron.schedule(
  'pawconnect-expire-pending-appointments',
  '* * * * *',
  $$select public.expire_pending_appointments()$$
);
