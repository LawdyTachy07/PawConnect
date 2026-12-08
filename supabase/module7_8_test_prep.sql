-- =====================================================================================
-- PawConnect - Module 7 & 8 update for System Testing (report sections 5.7 / 5.8)
-- 1. Time slots start every 30 minutes (or every duration, if the service is shorter).
--    Updates prepare_appointment() (booking check) and open_slots() (slot list).
-- 2. Deactivates the old test service S0001 "Full Pet Grooming & Shower" (B0007).
--    It keeps its 2 Cancelled bookings as history and is hidden from users.
-- HOW TO RUN: Supabase Dashboard > SQL Editor > paste > Run. Safe to run again.
-- =====================================================================================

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

update public.services set is_active = false where service_id = 'S0001';

notify pgrst, 'reload schema';

-- Check: slots for a 90-minute service now start every 30 minutes
select service_id, service_name, is_active from public.services order by service_id;
