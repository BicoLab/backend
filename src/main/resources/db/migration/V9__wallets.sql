-- The balance of a wallet is the sum of its entries: credits are positive, withdrawals are negative.
create table wallet_entries (
    id          uuid primary key,
    user_id     uuid           not null references users (id),
    job_id      uuid           references jobs (id),
    type        varchar(30)    not null,
    amount      numeric(12, 2) not null,
    status      varchar(20),
    created_at  timestamptz    not null,
    check (case when type = 'PIX_WITHDRAWAL' then amount < 0 and job_id is null and status is not null
                else amount > 0 and job_id is not null and status is null end)
);

-- A job never pays the professional twice.
create unique index idx_wallet_entries_one_per_job on wallet_entries (job_id);
create index idx_wallet_entries_user on wallet_entries (user_id, created_at);
