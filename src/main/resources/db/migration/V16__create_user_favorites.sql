-- V16: User Favorites Table
CREATE TABLE user_favorites (
    user_id     BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    media_id    INTEGER     NOT NULL REFERENCES media(id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, media_id)
);

CREATE INDEX idx_user_favorites_user ON user_favorites (user_id);
