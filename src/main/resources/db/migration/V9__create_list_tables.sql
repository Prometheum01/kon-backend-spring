-- V9: Liste Sistemi

-- İzleme/okuma durumu
CREATE TYPE media_list_status AS ENUM (
    'WATCHING',         -- İzleniyor (anime)
    'READING',          -- Okunuyor (manga)
    'COMPLETED',        -- Tamamlandı
    'PAUSED',           -- Ara verildi
    'DROPPED',          -- Bırakıldı
    'PLAN_TO_WATCH',    -- İzlenecek (anime)
    'PLAN_TO_READ',     -- Okunacak (manga)
    'REWATCHING',       -- Tekrar izleniyor
    'REREADING'         -- Tekrar okunuyor
);

-- Standart liste — her kullanıcının anime/manga kaydı
-- Bir kullanıcı bir media için tek kayıt tutabilir
CREATE TABLE user_media_entries (
                                    id              BIGSERIAL       PRIMARY KEY,
                                    user_id         BIGINT          NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                    media_id        INTEGER         NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                    status          media_list_status NOT NULL,
                                    score           NUMERIC(4,1)    CHECK (score >= 0 AND score <= 10),
                                    progress        INTEGER         NOT NULL DEFAULT 0,  -- İzlenen bölüm / okunan bölüm
                                    progress_volumes INTEGER        NOT NULL DEFAULT 0,  -- Okunan cilt (manga)
                                    repeat_count    SMALLINT        NOT NULL DEFAULT 0,  -- Kaç kez izledi/okudu
                                    notes           TEXT,                               -- Özel not (private)
                                    is_private      BOOLEAN         NOT NULL DEFAULT false,
                                    started_at      DATE,
                                    finished_at     DATE,
                                    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
                                    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
                                    UNIQUE (user_id, media_id)
);

CREATE INDEX idx_entries_user        ON user_media_entries (user_id);
CREATE INDEX idx_entries_media       ON user_media_entries (media_id);
CREATE INDEX idx_entries_status      ON user_media_entries (user_id, status);
CREATE INDEX idx_entries_score       ON user_media_entries (user_id, score DESC NULLS LAST);
CREATE INDEX idx_entries_updated     ON user_media_entries (user_id, updated_at DESC);

-- Custom listeler
CREATE TABLE custom_lists (
                              id              BIGSERIAL   PRIMARY KEY,
                              user_id         BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                              name            VARCHAR(100) NOT NULL,
                              description     TEXT,
                              is_public       BOOLEAN     NOT NULL DEFAULT true,
                              cover_image_url TEXT,
                              created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                              updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_custom_lists_user   ON custom_lists (user_id);
CREATE INDEX idx_custom_lists_public ON custom_lists (is_public) WHERE is_public = true;

-- Custom listeye eklenen media
CREATE TABLE custom_list_entries (
                                     list_id     BIGINT      NOT NULL REFERENCES custom_lists(id) ON DELETE CASCADE,
                                     media_id    INTEGER     NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                     note        TEXT,
                                     added_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                     PRIMARY KEY (list_id, media_id)
);

CREATE INDEX idx_custom_entries_list  ON custom_list_entries (list_id);
CREATE INDEX idx_custom_entries_media ON custom_list_entries (media_id);

-- Liste reaksiyonları (emoji)
CREATE TABLE list_reactions (
                                list_id     BIGINT      NOT NULL REFERENCES custom_lists(id) ON DELETE CASCADE,
                                user_id     BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                emoji       VARCHAR(10) NOT NULL,   -- "👍" | "❤️" | "🔥" vs.
                                created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                PRIMARY KEY (list_id, user_id)      -- Bir kullanıcı bir listeye bir reaksiyon
);

CREATE INDEX idx_list_reactions_list ON list_reactions (list_id);