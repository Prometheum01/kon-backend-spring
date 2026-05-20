package com.yokaiworks.kon_backend.watchparty.repository.concretes;

import com.yokaiworks.kon_backend.watchparty.model.entity.WatchParty;
import com.yokaiworks.kon_backend.watchparty.repository.abstracts.WatchPartyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcWatchPartyRepository implements WatchPartyRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<WatchParty> mapper = (rs, rn) -> new WatchParty(
            rs.getLong("id"),
            rs.getString("room_id"),
            rs.getObject("host_user_id", Long.class),
            rs.getObject("media_id", Integer.class),
            rs.getBoolean("is_public"),
            rs.getBoolean("has_password"),
            rs.getString("current_url"),
            rs.getString("status"),
            rs.getInt("participant_count"),
            rs.getObject("created_at", java.time.OffsetDateTime.class),
            rs.getObject("ended_at", java.time.OffsetDateTime.class)
    );

    @Override
    public List<WatchParty> findActivePublic(int limit, int offset) {
        return jdbc.query("""
                SELECT * FROM watch_parties
                WHERE is_public = true AND status = 'ACTIVE'
                ORDER BY participant_count DESC, created_at DESC
                LIMIT ? OFFSET ?
                """, mapper, limit, offset);
    }

    @Override
    public int countActivePublic() {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM watch_parties WHERE is_public = true AND status = 'ACTIVE'",
                Integer.class);
        return count != null ? count : 0;
    }

    @Override
    public Optional<WatchParty> findByRoomId(String roomId) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM watch_parties WHERE room_id = ?",
                    mapper, roomId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public void create(String roomId, Long hostUserId, boolean isPublic,
                       boolean hasPassword, String currentUrl) {
        jdbc.update("""
                INSERT INTO watch_parties (room_id, host_user_id, is_public, has_password, current_url)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (room_id) DO NOTHING
                """, roomId, hostUserId, isPublic, hasPassword, currentUrl);
    }

    @Override
    public void end(String roomId) {
        jdbc.update("""
                UPDATE watch_parties SET
                    status   = 'ENDED',
                    ended_at = NOW()
                WHERE room_id = ? AND status = 'ACTIVE'
                """, roomId);
    }

    @Override
    public void updateUrl(String roomId, String newUrl) {
        jdbc.update("""
                UPDATE watch_parties SET current_url = ?
                WHERE room_id = ? AND status = 'ACTIVE'
                """, newUrl, roomId);
    }

    @Override
    public void updateSettings(String roomId, boolean isPublic, boolean hasPassword) {
        jdbc.update("""
                UPDATE watch_parties SET is_public = ?, has_password = ?
                WHERE room_id = ? AND status = 'ACTIVE'
                """, isPublic, hasPassword, roomId);
    }

    @Override
    public void updateParticipantCount(String roomId, int count) {
        jdbc.update("""
                UPDATE watch_parties SET participant_count = ?
                WHERE room_id = ? AND status = 'ACTIVE'
                """, count, roomId);
    }
}