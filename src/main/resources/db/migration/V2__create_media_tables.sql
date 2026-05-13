-- V2: Core Media Tables (Anime & Manga)
-- AniList Media type'ından türetilmiştir.
-- Anime ve manga ayrı tablolarda değil, type sütunuyla ayrılır.
-- Episod/chapter gibi alanlar nullable, type'a göre dolar.

CREATE TABLE media (
    -- Kimlik
                       id                  INTEGER     PRIMARY KEY,        -- AniList ID (bizim PK'miz)
                       id_mal              INTEGER,                        -- MyAnimeList ID (cross-ref)
                       type                media_type  NOT NULL,           -- ANIME | MANGA

    -- Başlıklar
                       title_romaji        TEXT,
                       title_english       TEXT,
                       title_native        TEXT,                           -- Japonca/orijinal

    -- Açıklama & Meta
                       description         TEXT,                           -- HTML içerebilir, frontend sanitize eder
                       format              media_format,
                       status              media_status,
                       source              media_source,
                       country_of_origin   CHAR(2),                        -- ISO 3166-1 alpha-2 (JP, KR, CN...)
                       is_adult            BOOLEAN     NOT NULL DEFAULT false,
                       hashtag             TEXT,                           -- Resmi Twitter hashtag

    -- Anime-specific
                       episodes            INTEGER,                        -- NULL ise manga
                       duration            INTEGER,                        -- Dakika (bölüm başına)
                       season              media_season,
                       season_year         INTEGER,
                       season_int          INTEGER,                        -- AniList internal (2024 * 10 + quarter)

    -- Manga-specific
                       chapters            INTEGER,                        -- NULL ise anime
                       volumes             INTEGER,

    -- Görseller
                       cover_image_extra_large TEXT,
                       cover_image_large       TEXT,
                       cover_image_medium      TEXT,
                       cover_color             CHAR(7),                    -- #RRGGBB dominant renk (UI theming için)
                       banner_image            TEXT,

    -- Trailer (YouTube / Dailymotion)
                       trailer_id          TEXT,
                       trailer_site        TEXT,
                       trailer_thumbnail   TEXT,

    -- Skorlar (AniList)
                       average_score       SMALLINT    CHECK (average_score BETWEEN 0 AND 100),
                       mean_score          SMALLINT    CHECK (mean_score BETWEEN 0 AND 100),
                       popularity          INTEGER,
                       favourites          INTEGER,
                       trending            INTEGER,

    -- MAL Skoru (cross-ref için, zaman zaman güncellenir)
                       mal_score           NUMERIC(4,2) CHECK (mal_score BETWEEN 0 AND 10),
                       mal_scored_by       INTEGER,

    -- Tarihler (FuzzyDate — gün/ay/yıl ayrı nullable)
                       start_year          SMALLINT,
                       start_month         SMALLINT,
                       start_day           SMALLINT,
                       end_year            SMALLINT,
                       end_month           SMALLINT,
                       end_day             SMALLINT,

    -- Site URL
                       site_url            TEXT,

    -- Sync metadata
                       anilist_updated_at  INTEGER,                        -- AniList unix timestamp (updatedAt)
                       synced_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Arama ve filtreleme için index'ler
CREATE INDEX idx_media_type        ON media (type);
CREATE INDEX idx_media_format      ON media (format);
CREATE INDEX idx_media_status      ON media (status);
CREATE INDEX idx_media_season      ON media (season, season_year);
CREATE INDEX idx_media_score       ON media (average_score DESC NULLS LAST);
CREATE INDEX idx_media_popularity  ON media (popularity DESC NULLS LAST);
CREATE INDEX idx_media_mal_id      ON media (id_mal) WHERE id_mal IS NOT NULL;
CREATE INDEX idx_media_synced_at   ON media (synced_at);
CREATE INDEX idx_media_updated_at  ON media (anilist_updated_at);

-- Full-text search için tsvector index
CREATE INDEX idx_media_fts ON media USING GIN (
    to_tsvector('simple',
    coalesce(title_romaji, '') || ' ' ||
    coalesce(title_english, '') || ' ' ||
    coalesce(title_native, '')
    )
    );

-- Synonyms (alternatif isimler)
CREATE TABLE media_synonyms (
                                media_id    INTEGER     NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                synonym     TEXT        NOT NULL,
                                PRIMARY KEY (media_id, synonym)
);

-- Genres (normalize edilmiş)
CREATE TABLE genres (
                        id      SERIAL  PRIMARY KEY,
                        name    TEXT    NOT NULL UNIQUE
);

CREATE TABLE media_genres (
                              media_id    INTEGER NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                              genre_id    INTEGER NOT NULL REFERENCES genres(id) ON DELETE CASCADE,
                              PRIMARY KEY (media_id, genre_id)
);

CREATE INDEX idx_media_genres_genre ON media_genres (genre_id);

-- Tags
CREATE TABLE tags (
                      id          INTEGER PRIMARY KEY,    -- AniList tag ID
                      name        TEXT    NOT NULL UNIQUE,
                      description TEXT,
                      category    TEXT,
                      is_adult    BOOLEAN NOT NULL DEFAULT false
);

CREATE TABLE media_tags (
                            media_id            INTEGER NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                            tag_id              INTEGER NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
                            rank                SMALLINT,           -- 0-100, bu animede tag'in ağırlığı
                            is_general_spoiler  BOOLEAN NOT NULL DEFAULT false,
                            is_media_spoiler    BOOLEAN NOT NULL DEFAULT false,
                            PRIMARY KEY (media_id, tag_id)
);

CREATE INDEX idx_media_tags_tag ON media_tags (tag_id);

-- Media Relations (sequel, prequel vs.)
CREATE TABLE media_relations (
                                 media_id        INTEGER         NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                 related_id      INTEGER         NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                 relation_type   media_relation  NOT NULL,
                                 PRIMARY KEY (media_id, related_id, relation_type)
);

CREATE INDEX idx_media_relations_related ON media_relations (related_id);

-- External Links (Crunchyroll, Netflix, Twitter...)
CREATE TABLE media_external_links (
                                      id              INTEGER             PRIMARY KEY,    -- AniList link ID
                                      media_id        INTEGER             NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                      url             TEXT,
                                      site            TEXT                NOT NULL,
                                      site_id         INTEGER,
                                      type            external_link_type,
                                      language        TEXT,                               -- Dil kodu (EN, JP...)
                                      color           CHAR(7),                            -- Site brand rengi
                                      icon            TEXT                                -- Icon URL
);

CREATE INDEX idx_external_links_media ON media_external_links (media_id);
CREATE INDEX idx_external_links_type  ON media_external_links (type);

-- Airing Schedule (sadece RELEASING animeler için)
CREATE TABLE airing_schedule (
                                 id          INTEGER     PRIMARY KEY,    -- AniList airing ID
                                 media_id    INTEGER     NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                 episode     SMALLINT    NOT NULL,
                                 airing_at   TIMESTAMPTZ NOT NULL,
                                 UNIQUE (media_id, episode)
);

CREATE INDEX idx_airing_media  ON airing_schedule (media_id);
CREATE INDEX idx_airing_future ON airing_schedule (airing_at);

-- Rankings (AniList sıralama snapshot'ı)
CREATE TABLE media_rankings (
                                id          INTEGER             PRIMARY KEY,    -- AniList rank ID
                                media_id    INTEGER             NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                rank        INTEGER             NOT NULL,
                                type        media_rank_type     NOT NULL,
                                format      media_format        NOT NULL,
                                year        SMALLINT,
                                season      media_season,
                                all_time    BOOLEAN             NOT NULL DEFAULT false,
                                context     TEXT                NOT NULL        -- "highest rated all time" gibi
);

CREATE INDEX idx_rankings_media ON media_rankings (media_id);

-- Streaming Episodes (AniList'ten gelen episode thumbnail/başlık bilgisi)
CREATE TABLE streaming_episodes (
                                    id          SERIAL  PRIMARY KEY,
                                    media_id    INTEGER NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                    title       TEXT,
                                    thumbnail   TEXT,
                                    url         TEXT,
                                    site        TEXT
);

CREATE INDEX idx_streaming_ep_media ON streaming_episodes (media_id);