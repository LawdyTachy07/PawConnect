-- =====================================================================================
-- PawConnect - account and order safety fixes (code review findings #5, #6, #7, #8)
--
--   #5  delete_my_account()   : deletes the profile, the ACCOUNT row AND the Supabase Auth
--                               user, so the email can be used again after deletion.
--   #6  accounts phone rule   : one phone number = one account, checked by the database on
--                               every insert / phone change (registration AND profile edit).
--       update_my_profile()   : saves the ACCOUNT row and the USER / BUSINESS row together
--                               (all or nothing).
--   #7  is_phone_registered() : answers "is this phone taken?" with true / false only, so the
--                               app never has to read other people's ACCOUNT rows.
--   #8  place_order()         : creates the ORDER and all its ORDER_ITEM rows in one step;
--                               if any line fails (e.g. not enough stock) nothing is saved.
--
-- HOW TO RUN: Supabase Dashboard > SQL Editor > paste this whole file > Run.
-- Runs inside one transaction: if any statement fails, nothing is changed. Safe to run again.
-- Until this is run, the app falls back to its old behaviour, so nothing breaks.
-- =====================================================================================

begin;

-- -------------------------------------------------------------------------------------
-- 1. Phone numbers (#6, #7)
-- -------------------------------------------------------------------------------------

-- One comparable form of a Malaysian phone number: digits only, "60..." written as "0...".
-- 012-345 6789, +60123456789 and 60123456789 all become 0123456789.
create or replace function public.phone_key(p_phone text)
returns text language sql immutable set search_path to '' as $$
  select case when d like '60%' and length(d) >= 10 then '0' || substr(d, 3) else d end
    from (select regexp_replace(coalesce(p_phone, ''), '[^0-9]', '', 'g') as d) x;
$$;

-- True / false only: never returns the other account's email or details.
-- p_exclude_account_id = your own account, so keeping your own number is not "taken".
create or replace function public.is_phone_registered(p_phone text, p_exclude_account_id text default null)
returns boolean language sql stable security definer set search_path to '' as $$
  select exists (
    select 1 from public.accounts a
     where public.phone_key(a.phone_no) = public.phone_key(p_phone)
       and a.account_id::text is distinct from p_exclude_account_id
  );
$$;

-- The rule itself, enforced on every new account and every phone change, whichever screen
-- (or the Auth sign-up trigger) saves it. Existing duplicates are left alone until changed.
create or replace function public.guard_account_phone()
returns trigger language plpgsql security definer set search_path to '' as $$
begin
  if tg_op = 'INSERT' or public.phone_key(new.phone_no) is distinct from public.phone_key(old.phone_no) then
    -- two people saving the same number at the same moment wait for each other
    perform pg_advisory_xact_lock(hashtext('pawconnect-phone:' || public.phone_key(new.phone_no)));
    if public.is_phone_registered(new.phone_no, new.account_id::text) then
      raise exception 'PHONE_TAKEN: This phone number is already registered with an existing User or Partner account.';
    end if;
  end if;
  return new;
end $$;

drop trigger if exists accounts_guard_phone on public.accounts;
create trigger accounts_guard_phone
  before insert or update of phone_no on public.accounts
  for each row execute function public.guard_account_phone();

-- -------------------------------------------------------------------------------------
-- 2. Profile update in one step (#6)
-- -------------------------------------------------------------------------------------

-- SECURITY INVOKER: the normal row-level security rules still decide what you may change.
-- If either update is refused, the whole call is rolled back (no half-saved profile).
create or replace function public.update_my_profile(
  p_phone_no text,
  p_full_name text default null,
  p_address text default null,
  p_business_name text default null,
  p_business_type text default null,
  p_business_description text default null)
returns void language plpgsql security invoker set search_path to '' as $$
declare
  v_uid  text := auth.uid()::text;
  v_role text;
  n      integer;
begin
  if v_uid is null then
    raise exception 'Not logged in. Please log in again.';
  end if;

  select a.role into v_role from public.accounts a where a.account_id::text = v_uid;
  if not found then
    raise exception 'Account not found.';
  end if;

  update public.accounts set phone_no = p_phone_no where account_id::text = v_uid;
  get diagnostics n = row_count;
  if n = 0 then
    raise exception 'You are not allowed to change this account.';
  end if;

  if v_role = 'Business' then
    update public.businesses
       set business_name        = p_business_name,
           business_type        = p_business_type,
           business_address     = p_address,
           business_description = nullif(btrim(p_business_description), '')
     where account_id::text = v_uid;
  else
    update public.users
       set full_name = p_full_name,
           address   = p_address
     where account_id::text = v_uid;
  end if;
  get diagnostics n = row_count;
  if n = 0 then
    raise exception 'Profile not found or you are not allowed to change it.';
  end if;
end $$;

-- -------------------------------------------------------------------------------------
-- 3. Account deletion (#5)
-- -------------------------------------------------------------------------------------

-- SECURITY DEFINER because only the database owner may delete from auth.users.
-- It only ever deletes the caller's own account (auth.uid()).
-- If other data still points at the account (e.g. orders), the whole call is rolled back.
create or replace function public.delete_my_account()
returns void language plpgsql security definer set search_path to '' as $$
declare
  v_uid uuid := auth.uid();
begin
  if v_uid is null then
    raise exception 'Not logged in. Please log in again.';
  end if;
  delete from public.businesses where account_id::text = v_uid::text;
  delete from public.users      where account_id::text = v_uid::text;
  delete from public.accounts   where account_id::text = v_uid::text;
  delete from auth.users        where id = v_uid;
end $$;

-- -------------------------------------------------------------------------------------
-- 4. Checkout in one step (#8)
-- -------------------------------------------------------------------------------------

-- SECURITY INVOKER: the existing order / order_item triggers and rules still run exactly as
-- before (price copied from the product, stock checked and taken, totals calculated).
-- p_items: [{"product_id": "PR0001", "quantity": 2}, ...]
create or replace function public.place_order(
  p_recipient_name text,
  p_recipient_phone text,
  p_delivery_address text,
  p_items jsonb)
returns public.orders language plpgsql security invoker set search_path to '' as $$
declare
  v_order public.orders;
  v_item  jsonb;
begin
  if public.my_user_id() is null then
    raise exception 'Please log in as a user first.';
  end if;
  if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) = 0 then
    raise exception 'Your cart is empty.';
  end if;

  insert into public.orders (user_id, recipient_name, recipient_phone, delivery_address)
  values (public.my_user_id(), p_recipient_name, p_recipient_phone, p_delivery_address)
  returning * into v_order;

  for v_item in select * from jsonb_array_elements(p_items) loop
    insert into public.order_items (order_id, product_id, quantity)
    values (v_order.order_id, v_item ->> 'product_id', (v_item ->> 'quantity')::int);
  end loop;

  -- read it again to get total_amount calculated by the database
  select * into v_order from public.orders where order_id = v_order.order_id;
  return v_order;
end $$;

-- -------------------------------------------------------------------------------------
-- Who may call what
-- -------------------------------------------------------------------------------------
revoke execute on function public.is_phone_registered(text, text) from public;
revoke execute on function public.update_my_profile(text, text, text, text, text, text) from public, anon;
revoke execute on function public.delete_my_account() from public, anon;
revoke execute on function public.place_order(text, text, text, jsonb) from public, anon;
revoke execute on function public.guard_account_phone() from public, anon, authenticated;

grant execute on function public.is_phone_registered(text, text) to anon, authenticated;  -- needed before sign-up
grant execute on function public.update_my_profile(text, text, text, text, text, text) to authenticated;
grant execute on function public.delete_my_account() to authenticated;
grant execute on function public.place_order(text, text, text, jsonb) to authenticated;

commit;

-- Tell the API about the new functions straight away
notify pgrst, 'reload schema';
