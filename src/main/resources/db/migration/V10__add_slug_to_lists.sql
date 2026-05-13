-- V10: Custom liste slug sistemi
-- URL'lerde ID yerine anlamlı slug kullanmak için

ALTER TABLE custom_lists ADD COLUMN slug VARCHAR(120);

-- Mevcut listeler için slug oluştur (name'den türet)
UPDATE custom_lists
SET slug = LOWER(
        REGEXP_REPLACE(
                REGEXP_REPLACE(name, '[^a-zA-Z0-9\s-]', '', 'g'),
                '\s+', '-', 'g'
        )
           );

-- Boş slug kalmışsa id ile doldur
UPDATE custom_lists SET slug = 'list-' || id WHERE slug IS NULL OR slug = '';

-- Aynı kullanıcıda slug unique olmalı
CREATE UNIQUE INDEX idx_custom_lists_user_slug ON custom_lists (user_id, slug);

-- NOT NULL yap
ALTER TABLE custom_lists ALTER COLUMN slug SET NOT NULL;