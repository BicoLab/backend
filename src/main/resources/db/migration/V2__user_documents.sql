create table user_documents (
    id           uuid primary key,
    user_id      uuid        not null references users (id),
    type         varchar(10) not null,
    file_key     varchar(60) not null unique,
    uploaded_at  timestamptz not null,
    unique (user_id, type)
);
