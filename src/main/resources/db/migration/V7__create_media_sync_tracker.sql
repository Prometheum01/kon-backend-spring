-- V7: Media sync durum takibi
-- Her media için karakter/staff sync durumunu tutar.
-- Kaldığı yerden devam etmek ve hata takibi için.

CREATE TABLE media_sync_status (
    media_id            INTEGER     PRIMARY KEY REFERENCES media(id) ON DELETE CASCADE,
    characters_synced   BOOLEAN     NOT NULL DEFAULT false,
    staff_synced        BOOLEAN     NOT NULL DEFAULT false,
    characters_synced_at TIMESTAMPTZ,
    staff_synced_at     TIMESTAMPTZ,
    error_count         SMALLINT    NOT NULL DEFAULT 0,
    last_error          TEXT,
    last_attempted_at   TIMESTAMPTZ
);

-- Sync bekleyen media'ları hızlı bulmak için
CREATE INDEX idx_media_sync_pending ON media_sync_status (media_id)
    WHERE characters_synced = false OR staff_synced = false;

-- Mevcut tüm media için başlangıç kaydı oluştur
INSERT INTO media_sync_status (media_id)
SELECT id FROM media
ON CONFLICT DO NOTHING;