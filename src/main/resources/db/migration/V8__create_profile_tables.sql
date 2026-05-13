-- V8: Kullanıcı Profil Tabloları

-- Ana profil bilgileri users tablosuna eklenir
ALTER TABLE users ADD COLUMN IF NOT EXISTS avatar_url      TEXT;
ALTER TABLE users ADD COLUMN IF NOT EXISTS banner_url      TEXT;
ALTER TABLE users ADD COLUMN IF NOT EXISTS bio             TEXT;
ALTER TABLE users ADD COLUMN IF NOT EXISTS pronouns        VARCHAR(30);
ALTER TABLE users ADD COLUMN IF NOT EXISTS location        VARCHAR(100);
ALTER TABLE users ADD COLUMN IF NOT EXISTS website_url     TEXT;

-- Profil istatistikleri (cache — her hesaplamada kullanılır)
CREATE TABLE user_stats (
                            user_id             BIGINT      PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
                            anime_count         INTEGER     NOT NULL DEFAULT 0,
                            manga_count         INTEGER     NOT NULL DEFAULT 0,
                            episodes_watched    INTEGER     NOT NULL DEFAULT 0,
                            chapters_read       INTEGER     NOT NULL DEFAULT 0,
                            mean_score          NUMERIC(4,2),
                            updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Profil özelleştirme item tipleri (ileride mağaza ile genişler)
CREATE TYPE item_type AS ENUM (
    'AVATAR_FRAME',     -- Avatar çerçevesi
    'PROFILE_BANNER',   -- Profil banner'ı
    'BADGE',            -- Rozet
    'BACKGROUND',       -- Profil arkaplanı
    'NAME_COLOR'        -- İsim rengi
);

CREATE TYPE item_rarity AS ENUM (
    'COMMON',
    'UNCOMMON',
    'RARE',
    'EPIC',
    'LEGENDARY'
);

-- Item kataloğu (mağaza/gacha'da satılan şeyler)
CREATE TABLE profile_items (
                               id          SERIAL          PRIMARY KEY,
                               type        item_type       NOT NULL,
                               rarity      item_rarity     NOT NULL DEFAULT 'COMMON',
                               name        TEXT            NOT NULL,
                               description TEXT,
                               asset_url   TEXT,           -- Görselin URL'i
                               config      JSONB,          -- Tip'e özgü ekstra config (renk kodu vs.)
                               is_active   BOOLEAN         NOT NULL DEFAULT true,
                               created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_profile_items_type   ON profile_items (type);
CREATE INDEX idx_profile_items_rarity ON profile_items (rarity);

-- Kullanıcı envanteri
CREATE TABLE user_inventory (
                                id              BIGSERIAL   PRIMARY KEY,
                                user_id         BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                item_id         INTEGER     NOT NULL REFERENCES profile_items(id),
                                acquired_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                acquired_from   TEXT,       -- "SHOP" | "GACHA" | "EVENT" | "GIFT"
                                UNIQUE (user_id, item_id)   -- Aynı item iki kez olamaz
);

CREATE INDEX idx_user_inventory_user ON user_inventory (user_id);

-- Aktif profil layout'u (hangi item nerede)
CREATE TABLE user_profile_layout (
                                     user_id         BIGINT      PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
                                     avatar_frame_id INTEGER     REFERENCES profile_items(id),
                                     banner_id       INTEGER     REFERENCES profile_items(id),
                                     background_id   INTEGER     REFERENCES profile_items(id),
                                     name_color_id   INTEGER     REFERENCES profile_items(id),
                                     badges          INTEGER[]   DEFAULT '{}',  -- Gösterilen rozet ID'leri (sıralı)
                                     updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Sosyal: takip sistemi
CREATE TABLE user_follows (
                              follower_id     BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                              following_id    BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                              created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                              PRIMARY KEY (follower_id, following_id),
                              CHECK (follower_id != following_id)  -- Kendini takip edemez
    );

CREATE INDEX idx_follows_follower  ON user_follows (follower_id);
CREATE INDEX idx_follows_following ON user_follows (following_id);