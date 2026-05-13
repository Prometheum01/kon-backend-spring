package com.yokaiworks.kon_backend.media.repository.concretes;

import com.yokaiworks.kon_backend.media.model.entity.Staff;
import com.yokaiworks.kon_backend.media.repository.abstracts.StaffRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcStaffRepository implements StaffRepository {
    private final JdbcTemplate jdbc;

    private final RowMapper<Staff> staffMapper = (rs, rowNum) -> new Staff(
            rs.getInt("id"),
            rs.getString("name_first"),
            rs.getString("name_middle"),
            rs.getString("name_last"),
            rs.getString("name_full"),
            rs.getString("name_native"),
            arrayToList(rs.getArray("name_alternative")),
            rs.getString("language"),
            rs.getString("image_large"),
            rs.getString("image_medium"),
            rs.getString("description"),
            arrayToList(rs.getArray("primary_occupations")),
            rs.getString("gender"),
            rs.getString("blood_type"),
            rs.getObject("age", Integer.class),
            rs.getObject("birth_year", Integer.class),
            rs.getObject("birth_month", Integer.class),
            rs.getObject("birth_day", Integer.class),
            rs.getObject("death_year", Integer.class),
            rs.getObject("death_month", Integer.class),
            rs.getObject("death_day", Integer.class),
            rs.getString("home_town"),
            rs.getObject("favourites", Integer.class),
            rs.getString("site_url"),
            rs.getObject("synced_at", java.time.OffsetDateTime.class)
    );

    @Override
    public List<StaffWithRole> findByMediaId(int mediaId, int limit, int offset) {
        return jdbc.query("""
                SELECT s.*, ms.role
                FROM staff s
                JOIN media_staff ms ON s.id = ms.staff_id
                WHERE ms.media_id = ?
                ORDER BY
                    CASE ms.role
                        WHEN 'Director'            THEN 1
                        WHEN 'Series Composition'  THEN 2
                        WHEN 'Character Design'    THEN 3
                        WHEN 'Music'               THEN 4
                        ELSE 5
                    END,
                    s.name_full ASC
                LIMIT ? OFFSET ?
                """,
                (rs, rn) -> new StaffWithRole(
                        staffMapper.mapRow(rs, rn),
                        rs.getString("role")
                ),
                mediaId, limit, offset
        );
    }

    @Override
    public int countByMediaId(int mediaId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM media_staff WHERE media_id = ?",
                Integer.class, mediaId
        );
        return count != null ? count : 0;
    }

    @Override
    public Optional<Staff> findById(int id) {
        try {
            return Optional.ofNullable(
                    jdbc.queryForObject(
                            "SELECT * FROM staff WHERE id = ?",
                            staffMapper, id
                    )
            );
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    private List<String> arrayToList(java.sql.Array array) {
        if (array == null) return List.of();
        try {
            return List.of((String[]) array.getArray());
        } catch (Exception e) {
            return List.of();
        }
    }
}