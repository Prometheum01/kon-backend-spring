CREATE TABLE characters (
                            id              INTEGER PRIMARY KEY,        -- AniList ID
                            name_first      TEXT,
                            name_middle     TEXT,
                            name_last       TEXT,
                            name_full       TEXT,
                            name_native     TEXT,                       -- Japonca
                            name_alternative        TEXT[],             -- Diğer bilinen isimler
                            name_alternative_spoiler TEXT[],            -- Spoiler içeren alternatif isimler (gizlenebilir)
                            image_large     TEXT,
                            image_medium    TEXT,
                            description     TEXT,                       -- HTML içerebilir
                            gender          TEXT,
                            blood_type      VARCHAR(5),
                            age             TEXT,                       -- "17" veya "17-18" gibi range olabilir
                            birth_year      SMALLINT,
                            birth_month     SMALLINT,
                            birth_day       SMALLINT,
                            favourites      INTEGER,
                            site_url        TEXT,
                            anilist_updated_at  INTEGER,
                            synced_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_characters_name ON characters USING GIN (
    to_tsvector('simple', coalesce(name_full, '') || ' ' || coalesce(name_native, ''))
    );

-- Hangi karakterin hangi animede ne rolü olduğu
CREATE TABLE media_characters (
                                  media_id        INTEGER         NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                  character_id    INTEGER         NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
                                  role            character_role  NOT NULL,
                                  PRIMARY KEY (media_id, character_id)
);

CREATE INDEX idx_media_characters_char  ON media_characters (character_id);
CREATE INDEX idx_media_characters_role  ON media_characters (role);

-- STAFF (seslendirmenler + yapım ekibi)
CREATE TABLE staff (
                       id                  INTEGER PRIMARY KEY,    -- AniList ID
                       name_first          TEXT,
                       name_middle         TEXT,
                       name_last           TEXT,
                       name_full           TEXT,
                       name_native         TEXT,
                       name_alternative    TEXT[],
                       language            TEXT,                   -- Birincil dil (languageV2: "Japanese", "English"...)
                       image_large         TEXT,
                       image_medium        TEXT,
                       description         TEXT,
                       primary_occupations TEXT[],                 -- ["Voice Actor", "Director"]
                       gender              TEXT,
                       blood_type          VARCHAR(5),
                       age                 SMALLINT,
                       birth_year          SMALLINT,
                       birth_month         SMALLINT,
                       birth_day           SMALLINT,
                       death_year          SMALLINT,
                       death_month         SMALLINT,
                       death_day           SMALLINT,
                       years_active        SMALLINT[],             -- [2005, 2024] gibi başlangıç-bitiş
                       home_town           TEXT,
                       site_url            TEXT,
                       favourites          INTEGER,
                       anilist_updated_at  INTEGER,
                       synced_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_staff_name ON staff USING GIN (
    to_tsvector('simple', coalesce(name_full, '') || ' ' || coalesce(name_native, ''))
    );

CREATE INDEX idx_staff_language ON staff (language);

-- Staff'ın animelerdeki rolü (Yönetmen, Müzik vs.)
CREATE TABLE media_staff (
                             media_id    INTEGER NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                             staff_id    INTEGER NOT NULL REFERENCES staff(id) ON DELETE CASCADE,
                             role        TEXT    NOT NULL,               -- "Director", "Series Composition", "Music"...
                             PRIMARY KEY (media_id, staff_id, role)
);

CREATE INDEX idx_media_staff_staff ON media_staff (staff_id);

-- Karakter → Seslendirmen bağlantısı (animede, hangi dilde)
CREATE TABLE character_voice_actors (
                                        media_id        INTEGER NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                                        character_id    INTEGER NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
                                        staff_id        INTEGER NOT NULL REFERENCES staff(id) ON DELETE CASCADE,
                                        language        TEXT    NOT NULL,           -- "Japanese", "English", "Turkish"...
                                        role_notes      TEXT,                       -- Özel notlar (farklı ses/sezon vs.)
                                        dub_group       TEXT,                       -- Dub grubu adı
                                        PRIMARY KEY (media_id, character_id, staff_id, language)
);

CREATE INDEX idx_va_character ON character_voice_actors (character_id);
CREATE INDEX idx_va_staff     ON character_voice_actors (staff_id);
CREATE INDEX idx_va_language  ON character_voice_actors (language);

-- STUDIOS
CREATE TABLE studios (
                         id                  INTEGER PRIMARY KEY,    -- AniList ID
                         name                TEXT    NOT NULL,
                         is_animation_studio BOOLEAN NOT NULL DEFAULT false,
                         favourites          INTEGER,
                         site_url            TEXT,
                         synced_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_studios_name     ON studios (name);
CREATE INDEX idx_studios_is_anim  ON studios (is_animation_studio);

-- Hangi stüdyo hangi animeyi yaptı
CREATE TABLE media_studios (
                               media_id    INTEGER NOT NULL REFERENCES media(id) ON DELETE CASCADE,
                               studio_id   INTEGER NOT NULL REFERENCES studios(id) ON DELETE CASCADE,
                               is_main     BOOLEAN NOT NULL DEFAULT false,     -- Ana prodüksiyon stüdyosu mu?
                               PRIMARY KEY (media_id, studio_id)
);

CREATE INDEX idx_media_studios_studio ON media_studios (studio_id);
CREATE INDEX idx_media_studios_main   ON media_studios (studio_id) WHERE is_main = true;