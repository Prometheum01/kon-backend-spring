-- V12: Fix body check constraint for soft delete
ALTER TABLE media_comments DROP CONSTRAINT media_comments_body_check;
ALTER TABLE media_comments ALTER COLUMN body DROP NOT NULL;