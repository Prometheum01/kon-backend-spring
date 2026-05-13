CREATE TYPE sync_status AS ENUM (
    'PENDING',
    'IN_PROGRESS',
    'COMPLETED',
    'FAILED'
);

CREATE TYPE sync_type AS ENUM (
    'FULL_SEED',        -- İlk toplu yükleme
    'DELTA_MEDIA',      -- Günlük media güncellemesi
    'DELTA_CHARACTERS', -- Günlük karakter güncellemesi
    'DELTA_STAFF',      -- Günlük staff güncellemesi
    'AIRING_SCHEDULE'   -- Yayın takvimi güncellemesi (haftalık)
);

CREATE TABLE sync_jobs (
                           id              SERIAL          PRIMARY KEY,
                           type            sync_type       NOT NULL,
                           status          sync_status     NOT NULL DEFAULT 'PENDING',
                           started_at      TIMESTAMPTZ,
                           completed_at    TIMESTAMPTZ,
                           last_page       INTEGER,                    -- Seed devam edebilmek için son sayfa
                           total_pages     INTEGER,
                           items_processed INTEGER         NOT NULL DEFAULT 0,
                           items_updated   INTEGER         NOT NULL DEFAULT 0,
                           error_message   TEXT,
                           created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sync_jobs_type_status ON sync_jobs (type, status);
CREATE INDEX idx_sync_jobs_created     ON sync_jobs (created_at DESC);

-- Son başarılı sync zamanını hızlıca bulmak için view
CREATE VIEW latest_sync AS
SELECT DISTINCT ON (type)
        type,
        status,
        completed_at,
        items_processed
        FROM sync_jobs
        WHERE status = 'COMPLETED'
        ORDER BY type, completed_at DESC;