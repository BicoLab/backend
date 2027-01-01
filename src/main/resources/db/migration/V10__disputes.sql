create sequence dispute_code_seq start with 1;

create table disputes (
    id                     uuid primary key,
    code                   varchar(20)   not null unique,
    job_id                 uuid          not null unique references jobs (id),
    opened_by              uuid          not null references users (id),
    reason                 varchar(20)   not null,
    description            varchar(2000) not null,
    professional_response  varchar(2000),
    status                 varchar(20)   not null,
    decision               varchar(20),
    decision_note          varchar(1000),
    resolved_by            uuid references users (id),
    created_at             timestamptz   not null,
    resolved_at            timestamptz,
    check ((status = 'RESOLVED') = (decision is not null and resolved_by is not null and resolved_at is not null))
);

create index idx_disputes_status on disputes (status, created_at);
