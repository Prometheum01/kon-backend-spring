package com.yokaiworks.kon_backend.watchparty.service.concretes;

import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;
import com.yokaiworks.kon_backend.profile.repository.abstracts.ProfileRepository;
import com.yokaiworks.kon_backend.watchparty.model.dto.WatchPartyDto;
import com.yokaiworks.kon_backend.watchparty.model.entity.WatchParty;
import com.yokaiworks.kon_backend.watchparty.repository.abstracts.WatchPartyRepository;
import com.yokaiworks.kon_backend.watchparty.service.abstracts.WatchPartyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WatchPartyServiceImpl implements WatchPartyService {
    private final WatchPartyRepository watchPartyRepository;
    private final ProfileRepository    profileRepository;
    private final JdbcTemplate         jdbc;

    @Override
    public PageResultDto<WatchPartyDto> getActiveParties(int page, int perPage) {
        page    = Math.max(page, 1);
        perPage = Math.min(Math.max(perPage, 1), 50);
        int offset = (page - 1) * perPage;

        int total = watchPartyRepository.countActivePublic();
        List<WatchParty> parties = watchPartyRepository.findActivePublic(perPage, offset);

        List<WatchPartyDto> dtos = parties.stream()
                .map(this::toDto)
                .toList();

        return PageResultDto.of(dtos, page, perPage, total);
    }

    @Override
    public WatchPartyDto getParty(String roomId) {
        return watchPartyRepository.findByRoomId(roomId)
                .filter(p -> "ACTIVE".equals(p.status()) && p.isPublic())
                .map(this::toDto)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Party bulunamadı: " + roomId
                ));
    }

    // -------------------------------------------------------------------------
    // Mapper
    // -------------------------------------------------------------------------

    private WatchPartyDto toDto(WatchParty p) {
        WatchPartyDto.HostDto host = null;
        if (p.hostUserId() != null) {
            host = profileRepository.findById(p.hostUserId())
                    .map(u -> new WatchPartyDto.HostDto(u.id(), u.username(), u.avatarUrl()))
                    .orElse(null);
        }

        WatchPartyDto.MediaDto media = null;
        if (p.mediaId() != null) {
            media = fetchMediaDto(p.mediaId());
        }

        return new WatchPartyDto(
                p.roomId(), host, media,
                p.isPublic(), p.hasPassword(),
                p.participantCount(), p.createdAt()
        );
    }

    private WatchPartyDto.MediaDto fetchMediaDto(int mediaId) {
        try {
            return jdbc.queryForObject("""
                    SELECT id, title_romaji, title_english, cover_image_medium, cover_color
                    FROM media WHERE id = ?
                    """,
                    (rs, rn) -> new WatchPartyDto.MediaDto(
                            rs.getInt("id"),
                            rs.getString("title_romaji"),
                            rs.getString("title_english"),
                            rs.getString("cover_image_medium"),
                            rs.getString("cover_color")
                    ), mediaId);
        } catch (Exception e) {
            return null;
        }
    }
}