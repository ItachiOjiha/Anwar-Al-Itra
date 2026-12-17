-- ═══════════ أنوار العترة: قسم الملاحظات والإعجابات (Supabase) ═══════════
-- الصق هذا الملف كاملاً في Supabase > SQL Editor ثم Run.
-- التصميم: لا يملك المستخدم (anon) أي إدخال أو تعديل أو حذف مباشر على الجداول؛ يتعامل فقط عبر دوال محدودة
-- مع حدود الطول والمعدل (5 ملاحظات/ساعة لكل جهاز)، وملاحظاتك المخفية لا تظهر لأحد.

create extension if not exists pgcrypto;

create table if not exists public.feedback (
  id         uuid primary key default gen_random_uuid(),
  created_at timestamptz not null default now(),
  kind       text not null default 'other' check (kind in ('quran','text','app','idea','other')),
  ref        text check (ref is null or char_length(ref) <= 120),
  author     text check (author is null or char_length(author) <= 40),
  body       text not null check (char_length(body) between 3 and 1000),
  likes      integer not null default 0 check (likes >= 0),
  status     text not null default 'visible' check (status in ('visible','hidden','resolved')),
  device     text not null check (char_length(device) between 16 and 64)
);
create index if not exists feedback_created_idx on public.feedback (created_at desc);

create table if not exists public.feedback_likes (
  feedback_id uuid not null references public.feedback(id) on delete cascade,
  device      text not null check (char_length(device) between 16 and 64),
  created_at  timestamptz not null default now(),
  primary key (feedback_id, device)
);

alter table public.feedback       enable row level security;
alter table public.feedback_likes enable row level security;

-- قراءة الملاحظات الظاهرة فقط، وبأعمدة محددة (بدون عمود device)
revoke all on public.feedback, public.feedback_likes from anon, authenticated;
grant select (id, created_at, kind, ref, author, body, likes, status) on public.feedback to anon, authenticated;
drop policy if exists feedback_read on public.feedback;
create policy feedback_read on public.feedback for select to anon, authenticated using (status in ('visible','resolved'));

-- إضافة ملاحظة (مع حد معدل)
create or replace function public.add_feedback(p_kind text, p_ref text, p_author text, p_body text, p_device text)
returns uuid language plpgsql security definer set search_path = public, pg_temp as $$
declare v_id uuid; v_body text := btrim(coalesce(p_body,'')); v_kind text := coalesce(p_kind,'other');
begin
  if p_device is null or char_length(p_device) < 16 or char_length(p_device) > 64 then raise exception 'bad device'; end if;
  if char_length(v_body) < 3 or char_length(v_body) > 1000 then raise exception 'bad body'; end if;
  if v_kind not in ('quran','text','app','idea','other') then v_kind := 'other'; end if;
  if (select count(*) from public.feedback where device = p_device and created_at > now() - interval '1 hour') >= 5 then raise exception 'rate limit'; end if;
  -- حد إجمالي: معرّف الجهاز يمكن تزويره، فلا تُغرق القاعدة
  if (select count(*) from public.feedback where created_at > now() - interval '1 hour') >= 100 then raise exception 'rate limit'; end if;
  insert into public.feedback(kind, ref, author, body, device)
  values (v_kind, nullif(left(btrim(coalesce(p_ref,'')),120),''), nullif(left(btrim(coalesce(p_author,'')),40),''), v_body, p_device)
  returning id into v_id;
  return v_id;
end $$;

-- إعجاب / إلغاء إعجاب (مرة واحدة لكل جهاز)
create or replace function public.toggle_like(p_id uuid, p_device text)
returns json language plpgsql security definer set search_path = public, pg_temp as $$
declare v_liked boolean; v_likes integer;
begin
  if p_device is null or char_length(p_device) < 16 or char_length(p_device) > 64 then raise exception 'bad device'; end if;
  if not exists (select 1 from public.feedback where id = p_id and status in ('visible','resolved')) then raise exception 'not found'; end if;
  if exists (select 1 from public.feedback_likes where feedback_id = p_id and device = p_device) then
    delete from public.feedback_likes where feedback_id = p_id and device = p_device; v_liked := false;
  else
    if (select count(*) from public.feedback_likes where created_at > now() - interval '1 hour') >= 500 then raise exception 'rate limit'; end if;
    insert into public.feedback_likes(feedback_id, device) values (p_id, p_device); v_liked := true;
  end if;
  update public.feedback set likes = (select count(*) from public.feedback_likes where feedback_id = p_id) where id = p_id returning likes into v_likes;
  return json_build_object('liked', v_liked, 'likes', v_likes);
end $$;

create or replace function public.my_likes(p_device text)
returns setof uuid language sql security definer set search_path = public, pg_temp stable as $$
  select feedback_id from public.feedback_likes where device = p_device and char_length(p_device) between 16 and 64;
$$;

create or replace function public.feedback_stats()
returns json language sql security definer set search_path = public, pg_temp stable as $$
  select json_build_object('comments', (select count(*) from public.feedback where status in ('visible','resolved')),
                           'people',   (select count(distinct device) from public.feedback where status in ('visible','resolved')),
                           'likes',    (select coalesce(sum(likes),0) from public.feedback where status in ('visible','resolved')));
$$;

revoke all on function public.add_feedback(text,text,text,text,text), public.toggle_like(uuid,text), public.my_likes(text), public.feedback_stats() from public;
grant execute on function public.add_feedback(text,text,text,text,text), public.toggle_like(uuid,text), public.my_likes(text), public.feedback_stats() to anon, authenticated;

-- للإشراف: من Table Editor غيّر status إلى hidden لإخفاء ملاحظة، أو resolved بعد إصلاح المشكلة.
