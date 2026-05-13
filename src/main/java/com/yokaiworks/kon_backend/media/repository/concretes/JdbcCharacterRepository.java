package com.yokaiworks.kon_backend.media.repository.concretes;

import com.yokaiworks.kon_backend.media.model.entity.Character;
import com.yokaiworks.kon_backend.media.repository.abstracts.CharacterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcCharacterRepository implements CharacterRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<Character> characterMapper = (rs, rowNum) -> new Character(
            rs.getInt("id"),
            rs.getString("name_first"),
            rs.getString("name_middle"),
            rs.getString("name_last"),
            rs.getString("name_full"),
            rs.getString("name_native"),
            arrayToList(rs.getArray("name_alternative")),
            arrayToList(rs.getArray("name_alternative_spoiler")),
            rs.getString("image_large"),
            rs.getString("image_medium"),
            rs.getString("description"),
            rs.getString("gender"),
            rs.getString("blood_type"),
            rs.getString("age"),
            rs.getObject("birth_year", Integer.class),
            rs.getObject("birth_month", Integer.class),
            rs.getObject("birth_day", Integer.class),
            rs.getObject("favourites", Integer.class),
            rs.getString("site_url"),
            rs.getObject("synced_at", java.time.OffsetDateTime.class)
    );

    @Override
    public List<CharacterWithRole> findByMediaId(int mediaId, int limit, int offset) {
        return jdbc.query("""
                SELECT c.*, mc.role
                FROM characters c
                JOIN media_characters mc ON c.id = mc.character_id
                WHERE mc.media_id = ?
                ORDER BY
                    CASE mc.role
                        WHEN 'MAIN'       THEN 1
                        WHEN 'SUPPORTING' THEN 2
                        WHEN 'BACKGROUND' THEN 3
                        ELSE 4
                    END,
                    c.favourites DESC NULLS LAST
                LIMIT ? OFFSET ?
                """,
                (rs, rn) -> new CharacterWithRole(
                        characterMapper.mapRow(rs, rn),
                        rs.getString("role")
                ),
                mediaId, limit, offset
        );
    }

    @Override
    public int countByMediaId(int mediaId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM media_characters WHERE media_id = ?",
                Integer.class, mediaId
        );
        return count != null ? count : 0;
    }

    @Override
    public Optional<Character> findById(int id) {
        try {
            return Optional.ofNullable(
                    jdbc.queryForObject(
                            "SELECT * FROM characters WHERE id = ?",
                            characterMapper, id
                    )
            );
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<VoiceActorData> findVoiceActorsByCharacterAndMedia(int characterId, int mediaId) {
        return jdbc.query("""
                SELECT s.id AS staff_id, s.name_full, cva.language, s.image_large
                FROM character_voice_actors cva
                JOIN staff s ON cva.staff_id = s.id
                WHERE cva.character_id = ? AND cva.media_id = ?
                ORDER BY
                    CASE cva.language
                        WHEN 'Japanese' THEN 1
                        WHEN 'English'  THEN 2
                        ELSE 3
                    END
                """,
                (rs, rn) -> new VoiceActorData(
                        rs.getInt("staff_id"),
                        rs.getString("name_full"),
                        rs.getString("language"),
                        rs.getString("image_large")
                ),
                characterId, mediaId
        );
    }

    @Override
    public List<CharacterAppearance> findAppearancesByCharacterId(int characterId) {
        return jdbc.query("""
                SELECT mc.media_id, mc.role::text,
                       m.title_romaji, m.title_english, m.cover_image_medium
                FROM media_characters mc
                JOIN media m ON mc.media_id = m.id
                WHERE mc.character_id = ?
                ORDER BY m.popularity DESC NULLS LAST
                LIMIT 20
                """,
                (rs, rn) -> new CharacterAppearance(
                        rs.getInt("media_id"),
                        rs.getString("role"),
                        rs.getString("title_romaji"),
                        rs.getString("title_english"),
                        rs.getString("cover_image_medium")
                ),
                characterId
        );
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private List<String> arrayToList(java.sql.Array array) {
        if (array == null) return List.of();
        try {
            return List.of((String[]) array.getArray());
        } catch (Exception e) {
            return List.of();
        }
    }
}