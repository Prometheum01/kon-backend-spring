-- V14: Forum Sistemi

-- -------------------------------------------------------------------------
-- Flair tipleri (thread'lere eklenen etiketler)
-- -------------------------------------------------------------------------
CREATE TABLE forum_flairs (
    id          SERIAL      PRIMARY KEY,
    name        VARCHAR(50) NOT NULL,
    color       CHAR(7),                -- #RRGGBB
    description TEXT,
    is_active   BOOLEAN     NOT NULL DEFAULT true
);

INSERT INTO forum_flairs (name, color) VALUES
    ('Discussion',     '#5865F2'),
    ('Question',       '#57F287'),
    ('Review',         '#FEE75C'),
    ('Recommendation', '#EB459E'),
    ('News',           '#ED4245'),
    ('Spoiler',        '#4F545C'),
    ('Fan Theory',     '#9B59B6'),
    ('Help',           '#E67E22');

-- -------------------------------------------------------------------------
-- Kategoriler (hiyerarşik — parent/child)
-- -------------------------------------------------------------------------
CREATE TABLE forum_categories (
    id              SERIAL      PRIMARY KEY,
    parent_id       INTEGER     REFERENCES forum_categories(id) ON DELETE SET NULL,
    name            VARCHAR(100) NOT NULL,
    slug            VARCHAR(120) NOT NULL UNIQUE,
    description     TEXT,
    display_order   SMALLINT    NOT NULL DEFAULT 0,
    is_active       BOOLEAN     NOT NULL DEFAULT true,
    requires_flair  BOOLEAN     NOT NULL DEFAULT false,  -- Bu kategoride flair zorunlu mu?
    mod_only_post   BOOLEAN     NOT NULL DEFAULT false,  -- Sadece mod açabilir mi?
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO forum_categories (name, slug, description, display_order) VALUES
    ('Anime & Manga',       'anime-manga',       'Anime ve manga tartışmaları', 1),
    ('Community',           'community',          'Topluluk sohbeti',            2),
    ('News & Announcements','news-announcements', 'Haberler ve duyurular',       3);

INSERT INTO forum_categories (parent_id, name, slug, description, display_order) VALUES
    (1, 'General Discussion', 'anime-manga/general',         'Genel anime/manga tartışmaları', 1),
    (1, 'Episode Talk',       'anime-manga/episode-talk',    'Bölüm tartışmaları',             2),
    (1, 'Recommendations',    'anime-manga/recommendations',  'Öneri isteyin veya verin',       3),
    (1, 'Reviews',            'anime-manga/reviews',          'İnceleme yazın',                 4),
    (2, 'Off-Topic',          'community/off-topic',          'Her şey',                        1),
    (2, 'Introductions',      'community/introductions',       'Kendinizi tanıtın',             2),
    (3, 'Anime News',         'news/anime',                   'Anime dünyasından haberler',     1),
    (3, 'Platform News',      'news/platform',                'KON haberleri', 2);

-- -------------------------------------------------------------------------
-- Thread'ler
-- -------------------------------------------------------------------------
CREATE TYPE thread_status AS ENUM (
    'OPEN',     -- Normal, yorum açık
    'LOCKED',   -- Kilitli, yeni yorum yok
    'DELETED'   -- Soft delete
);

CREATE TABLE forum_threads (
    id              BIGSERIAL       PRIMARY KEY,
    category_id     INTEGER         NOT NULL REFERENCES forum_categories(id),
    user_id         BIGINT          NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    flair_id        INTEGER         REFERENCES forum_flairs(id),
    title           VARCHAR(300)    NOT NULL,
    body            TEXT            NOT NULL,
    status          thread_status   NOT NULL DEFAULT 'OPEN',
    is_pinned       BOOLEAN         NOT NULL DEFAULT false,
    is_spoiler      BOOLEAN         NOT NULL DEFAULT false,
    view_count      INTEGER         NOT NULL DEFAULT 0,
    post_count      INTEGER         NOT NULL DEFAULT 0,   -- Cache
    like_count      INTEGER         NOT NULL DEFAULT 0,   -- Cache
    last_post_at    TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_threads_category    ON forum_threads (category_id, created_at DESC);
CREATE INDEX idx_threads_user        ON forum_threads (user_id);
CREATE INDEX idx_threads_status      ON forum_threads (status);
CREATE INDEX idx_threads_pinned      ON forum_threads (category_id, is_pinned DESC, last_post_at DESC);
CREATE INDEX idx_threads_fts         ON forum_threads USING GIN (
    to_tsvector('simple', title || ' ' || body)
);

-- -------------------------------------------------------------------------
-- Thread ↔ Media ilişkisi (bir thread birden fazla anime/manga tagleyebilir)
-- -------------------------------------------------------------------------
CREATE TABLE forum_thread_tags (
    thread_id   BIGINT  NOT NULL REFERENCES forum_threads(id) ON DELETE CASCADE,
    media_id    INTEGER NOT NULL REFERENCES media(id) ON DELETE CASCADE,
    episode     INTEGER,                -- Bölüm özelinde ise dolu
    PRIMARY KEY (thread_id, media_id)
);

CREATE INDEX idx_thread_tags_media ON forum_thread_tags (media_id);

-- -------------------------------------------------------------------------
-- Thread beğenileri
-- -------------------------------------------------------------------------
CREATE TABLE forum_thread_likes (
    thread_id   BIGINT  NOT NULL REFERENCES forum_threads(id) ON DELETE CASCADE,
    user_id     BIGINT  NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (thread_id, user_id)
);

-- -------------------------------------------------------------------------
-- Postlar (thread içindeki yanıtlar)
-- -------------------------------------------------------------------------
CREATE TABLE forum_posts (
    id              BIGSERIAL   PRIMARY KEY,
    thread_id       BIGINT      NOT NULL REFERENCES forum_threads(id) ON DELETE CASCADE,
    user_id         BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    quote_post_id   BIGINT      REFERENCES forum_posts(id) ON DELETE SET NULL,
                                -- Alıntı yapılan post (nested değil, flat quote)
    body            TEXT        NOT NULL CHECK (LENGTH(body) BETWEEN 1 AND 10000),
    is_spoiler      BOOLEAN     NOT NULL DEFAULT false,
    is_edited       BOOLEAN     NOT NULL DEFAULT false,
    is_deleted      BOOLEAN     NOT NULL DEFAULT false,
    like_count      INTEGER     NOT NULL DEFAULT 0,     -- Cache
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_posts_thread  ON forum_posts (thread_id, created_at ASC);
CREATE INDEX idx_posts_user    ON forum_posts (user_id);

-- -------------------------------------------------------------------------
-- Post beğenileri
-- -------------------------------------------------------------------------
CREATE TABLE forum_post_likes (
    post_id     BIGINT  NOT NULL REFERENCES forum_posts(id) ON DELETE CASCADE,
    user_id     BIGINT  NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (post_id, user_id)
);

CREATE INDEX idx_post_likes_post ON forum_post_likes (post_id);