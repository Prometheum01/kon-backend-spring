-- V13: WatchParty Tabloları

CREATE TYPE watch_party_status AS ENUM (
    'ACTIVE',
    'ENDED'
);

CREATE TABLE watch_parties (
    id                  BIGSERIAL           PRIMARY KEY,
    room_id             VARCHAR(100)        NOT NULL UNIQUE,  -- Node.js'ten gelen ID
    host_user_id        BIGINT              REFERENCES users(id) ON DELETE SET NULL,
    media_id            INTEGER             REFERENCES media(id) ON DELETE SET NULL,
                                                              -- null ise hangi anime bilinmiyor
    is_public           BOOLEAN             NOT NULL DEFAULT true,
    has_password        BOOLEAN             NOT NULL DEFAULT false,
    current_url         TEXT,                                 -- Crunchyroll URL'i
    status              watch_party_status  NOT NULL DEFAULT 'ACTIVE',
    participant_count   INTEGER             NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ         NOT NULL DEFAULT NOW(),
    ended_at            TIMESTAMPTZ
);

CREATE INDEX idx_watch_parties_room_id ON watch_parties (room_id);
CREATE INDEX idx_watch_parties_status  ON watch_parties (status);
CREATE INDEX idx_watch_parties_public  ON watch_parties (is_public, status)
    WHERE is_public = true AND status = 'ACTIVE';
CREATE INDEX idx_watch_parties_host    ON watch_parties (host_user_id);
CREATE INDEX idx_watch_parties_media   ON watch_parties (media_id)
    WHERE media_id IS NOT NULL;