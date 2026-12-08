create table users (
    id                    uuid primary key,
    is_admin              boolean      not null default false,
    name                  varchar(120) not null,
    cpf                   varchar(11)  not null unique,
    birth_date            date         not null,
    phone                 varchar(20)  not null,
    email                 varchar(160) not null unique,
    password_hash         varchar(100) not null,
    address_cep           varchar(8)   not null,
    address_street        varchar(160) not null,
    address_number        varchar(20)  not null,
    address_complement    varchar(80),
    address_neighborhood  varchar(80)  not null,
    address_city          varchar(80)  not null,
    address_state         varchar(2)   not null,
    status                varchar(30)  not null,
    rejection_reason      varchar(500),
    created_at            timestamptz  not null
);

create index idx_users_status on users (status);
