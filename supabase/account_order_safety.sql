begin;

create or replace function public.phone_key(p_phone text)
returns text language sql immutable set search_path to '' as $$
  select case when d like '60%' and length(d) >= 10 then '0' || substr(d, 3) else d end
    from (select regexp_replace(coalesce(p_phone, ''), '[^0-9]', '', 'g') as d) x;
$$;

create or replace function public.is_phone_registered(p_phone text, p_exclude_account_id text default null)
returns boolean language sql stable security definer set search_path to '' as $$
  select exists (
    select 1 from public.accounts a
     where public.phone_key(a.phone_no) = public.phone_key(p_phone)
       and a.account_id::text is distinct from p_exclude_account_id
  );
$$;

create or replace function public.guard_account_phone()
returns trigger language plpgsql security definer set search_path to '' as $$
begin
  if tg_op = 'INSERT' or public.phone_key(new.phone_no) is distinct from public.phone_key(old.phone_no) then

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

  select * into v_order from public.orders where order_id = v_order.order_id;
  return v_order;
end $$;

revoke execute on function public.is_phone_registered(text, text) from public;
revoke execute on function public.update_my_profile(text, text, text, text, text, text) from public, anon;
revoke execute on function public.delete_my_account() from public, anon;
revoke execute on function public.place_order(text, text, text, jsonb) from public, anon;
revoke execute on function public.guard_account_phone() from public, anon, authenticated;

grant execute on function public.is_phone_registered(text, text) to anon, authenticated;
grant execute on function public.update_my_profile(text, text, text, text, text, text) to authenticated;
grant execute on function public.delete_my_account() to authenticated;
grant execute on function public.place_order(text, text, text, jsonb) to authenticated;

commit;

notify pgrst, 'reload schema';
