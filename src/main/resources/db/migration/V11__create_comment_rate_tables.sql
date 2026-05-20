-- V11: Yorum ve Puanlama Tabloları

-- Media yorumları
CREATE TABLE media_comments (
                                id              BIGSERIAL   PRIMARY KEY,
                                media_id        INTEGER     NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                user_id         BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                parent_id       BIGINT      REFERENCES media_comments(id) ON DELETE CASCADE,
    -- NULL ise ana yorum, dolu ise reply
                                body            TEXT        NOT NULL CHECK (LENGTH(body) BETWEEN 1 AND 2000),
                                is_spoiler      BOOLEAN     NOT NULL DEFAULT false,
                                is_edited       BOOLEAN     NOT NULL DEFAULT false,
                                is_deleted      BOOLEAN     NOT NULL DEFAULT false,
    -- Soft delete — içerik gizlenir ama reply'lar kalır
                                created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_comments_media      ON media_comments (media_id, created_at DESC);
CREATE INDEX idx_comments_user       ON media_comments (user_id);
CREATE INDEX idx_comments_parent     ON media_comments (parent_id)
    WHERE parent_id IS NOT NULL;

-- Yorum beğenileri
CREATE TABLE comment_likes (
                               comment_id  BIGINT  NOT NULL REFERENCES media_comments(id) ON DELETE CASCADE,
                               user_id     BIGINT  NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                               is_like     BOOLEAN NOT NULL,   -- true = beğeni, false = beğenmeme
                               created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                               PRIMARY KEY (comment_id, user_id)
);

CREATE INDEX idx_comment_likes_comment ON comment_likes (comment_id);

-- Çok boyutlu puanlama (ileride kullanılacak, altyapı şimdi hazır olsun)
CREATE TABLE media_ratings (
                               id              BIGSERIAL       PRIMARY KEY,
                               media_id        INTEGER         NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                               user_id         BIGINT          NOT NULL REFERENCES users(id) ON DELETE CASCADE,

    -- Genel puan (user_media_entries.score ile senkron)
                               overall         NUMERIC(4,1)    CHECK (overall BETWEEN 0 AND 10),

    -- Alt puanlar (ileride aktif olacak, şimdilik null)
                               story           NUMERIC(4,1)    CHECK (story BETWEEN 0 AND 10),
                               animation       NUMERIC(4,1)    CHECK (animation BETWEEN 0 AND 10),
                               music           NUMERIC(4,1)    CHECK (music BETWEEN 0 AND 10),
                               characters      NUMERIC(4,1)    CHECK (characters BETWEEN 0 AND 10),
                               enjoyment       NUMERIC(4,1)    CHECK (enjoyment BETWEEN 0 AND 10),

                               created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
                               updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
                               UNIQUE (media_id, user_id)
);

CREATE INDEX idx_ratings_media ON media_ratings (media_id);
CREATE INDEX idx_ratings_user  ON media_ratings (user_id);

-- Media puan özeti (cache — her puan güncellenince hesaplanır)
CREATE TABLE media_score_summary (
                                     media_id        INTEGER     PRIMARY KEY REFERENCES media(id) ON DELETE CASCADE,
                                     kon_score       NUMERIC(4,2),   -- Bizim hesapladığımız skor
                                     vote_count      INTEGER     NOT NULL DEFAULT 0,
                                     updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);