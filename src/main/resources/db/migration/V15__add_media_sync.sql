CREATE TABLE IF NOT EXISTS media_sync_progress (
    sync_type   VARCHAR(10) PRIMARY KEY,      -- 'ANIME' veya 'MANGA'
    last_page   INT NOT NULL DEFAULT 0,        -- en son başarıyla tamamlanan sayfa
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE media_sync_progress IS
    'AniList medya listesi sayfalamasının nerede kaldığını tutar. '
    'PER_PAGE (=50, FullSyncService.java) değişirse bu tablo sıfırlanmalı.';