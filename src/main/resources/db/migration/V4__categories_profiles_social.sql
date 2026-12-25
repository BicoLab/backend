create table categories (
    slug  varchar(40) primary key,
    name  varchar(60) not null unique
);

insert into categories (slug, name) values
    ('limpeza', 'Limpeza'),
    ('jardinagem', 'Jardinagem'),
    ('bar-restaurante', 'Bar e restaurante'),
    ('eventos', 'Eventos'),
    ('pintura', 'Pintura'),
    ('ajudante-obra', 'Ajudante de obra'),
    ('eletricista', 'Eletricista'),
    ('encanador', 'Encanador'),
    ('montagem-moveis', 'Montagem de móveis'),
    ('baba', 'Babá'),
    ('cozinheiro', 'Cozinheiro');

create table professional_profiles (
    user_id    uuid primary key references users (id),
    radius_km  integer          not null check (radius_km between 1 and 50),
    lat        double precision not null,
    lng        double precision not null,
    bio        varchar(500)
);

create table professional_skills (
    user_id        uuid        not null references professional_profiles (user_id),
    category_slug  varchar(40) not null references categories (slug),
    primary key (user_id, category_slug)
);

create index idx_professional_skills_category on professional_skills (category_slug);

create table professional_available_days (
    user_id      uuid        not null references professional_profiles (user_id),
    day_of_week  varchar(10) not null,
    primary key (user_id, day_of_week)
);

alter table users add column linkedin_user varchar(100);
alter table users add column instagram_user varchar(30);
