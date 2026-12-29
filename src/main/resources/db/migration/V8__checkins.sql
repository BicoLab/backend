-- A job has one row per attempt: a photo the client turned down is followed by another one.
create table checkins (
    id               uuid primary key,
    job_id           uuid        not null references jobs (id),
    lat              double precision,
    lng              double precision,
    distance_meters  integer,
    method           varchar(10) not null,
    photo_file_key   varchar(60) unique,
    photo_status     varchar(10),
    created_at       timestamptz not null,
    check ((method = 'PHOTO') = (photo_file_key is not null)),
    check ((method = 'PHOTO') = (photo_status is not null))
);

create unique index idx_checkins_one_per_job on checkins (job_id) where photo_status is distinct from 'REJECTED';
create index idx_checkins_job on checkins (job_id, created_at);
create index idx_checkins_photo_status on checkins (photo_status, created_at);
