create sequence job_code_seq start with 20001;

create table jobs (
    id                     uuid primary key,
    code                   varchar(20)      not null unique,
    client_id              uuid             not null references users (id),
    category_slug          varchar(40)      not null references categories (slug),
    title                  varchar(80)      not null,
    description            varchar(2000)    not null,
    tasks                  text[]           not null,
    starts_at              timestamptz      not null,
    deadline_at            timestamptz      not null,
    address_text           varchar(200)     not null,
    neighborhood           varchar(80)      not null,
    lat                    double precision not null,
    lng                    double precision not null,
    price                  numeric(12, 2)   not null check (price > 0),
    status                 varchar(30)      not null,
    hired_professional_id  uuid references users (id),
    created_at             timestamptz      not null,
    hired_at               timestamptz,
    checked_in_at          timestamptz,
    finished_at            timestamptz,
    completed_at           timestamptz,
    canceled_at            timestamptz,
    check (deadline_at > starts_at)
);

create index idx_jobs_status_category on jobs (status, category_slug);
create index idx_jobs_client on jobs (client_id);

-- Great-circle distance in kilometers. The least/greatest keep rounding errors inside the domain of acos.
create function distance_km(lat1 double precision, lng1 double precision,
                            lat2 double precision, lng2 double precision)
    returns double precision
    language sql
    immutable
    return 6371 * acos(greatest(-1, least(1,
        cos(radians(lat1)) * cos(radians(lat2)) * cos(radians(lng2) - radians(lng1))
            + sin(radians(lat1)) * sin(radians(lat2)))));
