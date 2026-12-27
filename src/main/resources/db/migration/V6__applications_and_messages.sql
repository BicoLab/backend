-- One conversation per job and professional, opened when the professional applies.
create table conversations (
    id               uuid primary key,
    job_id           uuid        not null references jobs (id),
    client_id        uuid        not null references users (id),
    professional_id  uuid        not null references users (id),
    created_at       timestamptz not null,
    unique (job_id, professional_id)
);

create index idx_conversations_client on conversations (client_id);
create index idx_conversations_professional on conversations (professional_id);

create table messages (
    id               uuid primary key,
    conversation_id  uuid          not null references conversations (id),
    sender_id        uuid          not null references users (id),
    text             varchar(1000) not null,
    created_at       timestamptz   not null,
    read_at          timestamptz
);

create index idx_messages_conversation on messages (conversation_id, created_at);

create table job_applications (
    id               uuid primary key,
    job_id           uuid        not null references jobs (id),
    professional_id  uuid        not null references users (id),
    conversation_id  uuid        not null unique references conversations (id),
    status           varchar(20) not null,
    created_at       timestamptz not null,
    unique (job_id, professional_id)
);

create index idx_job_applications_professional on job_applications (professional_id);
