CREATE TYPE user_role AS ENUM (
    'USER',
    'MOD',
    'ADMIN'
);

-- Ana kullanıcı tablosu
CREATE TABLE users (
                       id                  BIGSERIAL       PRIMARY KEY,
                       username            VARCHAR(30)     NOT NULL UNIQUE,
                       email               VARCHAR(255)    NOT NULL UNIQUE,
                       password_hash       TEXT            NOT NULL,
                       role                user_role       NOT NULL DEFAULT 'USER',
                       is_email_verified   BOOLEAN         NOT NULL DEFAULT false,
                       is_active           BOOLEAN         NOT NULL DEFAULT true,
                       created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
                       updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_username ON users (LOWER(username));
CREATE INDEX idx_users_email    ON users (LOWER(email));

-- Refresh token tablosu (Redis'e taşınana kadar burada)
CREATE TABLE refresh_tokens (
                                id              BIGSERIAL   PRIMARY KEY,
                                user_id         BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                token_hash      TEXT        NOT NULL UNIQUE,    -- Token'ın hash'i saklanır, düz metin değil
                                device_info     TEXT,                           -- "Chrome / Windows" gibi
                                ip_address      INET,
                                expires_at      TIMESTAMPTZ NOT NULL,
                                created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                last_used_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                is_revoked      BOOLEAN     NOT NULL DEFAULT false
);

CREATE INDEX idx_refresh_tokens_user    ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_hash    ON refresh_tokens (token_hash);
CREATE INDEX idx_refresh_tokens_expires ON refresh_tokens (expires_at) WHERE is_revoked = false;

-- E-posta doğrulama tokenleri
CREATE TABLE email_verification_tokens (
                                           id          BIGSERIAL   PRIMARY KEY,
                                           user_id     BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                           token_hash  TEXT        NOT NULL UNIQUE,
                                           expires_at  TIMESTAMPTZ NOT NULL,
                                           created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                           used_at     TIMESTAMPTZ                         -- Kullanıldığında set edilir
);

CREATE INDEX idx_email_verify_user ON email_verification_tokens (user_id);

-- Şifre sıfırlama tokenleri
CREATE TABLE password_reset_tokens (
                                       id          BIGSERIAL   PRIMARY KEY,
                                       user_id     BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                       token_hash  TEXT        NOT NULL UNIQUE,
                                       expires_at  TIMESTAMPTZ NOT NULL,
                                       created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                       used_at     TIMESTAMPTZ
);

CREATE INDEX idx_password_reset_user ON password_reset_tokens (user_id);