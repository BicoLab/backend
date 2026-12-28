create table payments (
    id               uuid primary key,
    job_id           uuid           not null references jobs (id),
    application_id   uuid           not null references job_applications (id),
    amount           numeric(12, 2) not null check (amount > 0),
    commission       numeric(12, 2) not null,
    net              numeric(12, 2) not null,
    status           varchar(30)    not null,
    reference        varchar(100)   not null unique,
    pix_code         varchar(512)   not null,
    expires_at       timestamptz    not null,
    refunded_amount  numeric(12, 2) not null check (refunded_amount between 0 and amount),
    created_at       timestamptz    not null
);

-- A job is never paid twice: only expired charges can be followed by another one.
create unique index idx_payments_one_per_job on payments (job_id) where status <> 'EXPIRED';
create index idx_payments_job on payments (job_id, created_at);
create index idx_payments_status_expires on payments (status, expires_at);
