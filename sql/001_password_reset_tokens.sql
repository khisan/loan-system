-- Password reset tokens (one-time links, hashed at rest).
-- Run this ONCE in Supabase SQL Editor BEFORE deploying the backend that
-- uses PasswordResetToken (production runs with ddl-auto=validate).

create table if not exists public.password_reset_tokens (
  id         uuid primary key,
  user_id    uuid not null references public.users(id) on delete cascade,
  token_hash varchar(64) not null unique,
  expires_at timestamptz not null,
  used_at    timestamptz,
  created_at timestamptz not null
);

create index if not exists idx_password_reset_tokens_user_id
  on public.password_reset_tokens (user_id);

create index if not exists idx_password_reset_tokens_expires_at
  on public.password_reset_tokens (expires_at);
