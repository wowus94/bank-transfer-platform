-- Начальная схема Account Service (Database per Service: account_db).
-- Поля выровнены с будущими JPA-сущностями; при изменении модели
-- добавляем новые версии миграций, а не правим применённые.

CREATE TABLE accounts
(
    id             UUID           NOT NULL,
    account_number VARCHAR(34)    NOT NULL,
    owner_name     VARCHAR(255)   NOT NULL,
    balance        NUMERIC(19, 2) NOT NULL,
    currency       VARCHAR(3)     NOT NULL,
    status         VARCHAR(20)    NOT NULL,
    version        BIGINT         NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_accounts PRIMARY KEY (id),
    CONSTRAINT uq_accounts_account_number UNIQUE (account_number),
    CONSTRAINT chk_accounts_balance CHECK (balance >= 0),
    CONSTRAINT chk_accounts_status CHECK (status IN ('ACTIVE', 'BLOCKED', 'CLOSED'))
);

CREATE INDEX idx_accounts_owner_name ON accounts (owner_name);
CREATE INDEX idx_accounts_status ON accounts (status);