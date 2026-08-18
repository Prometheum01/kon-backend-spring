package com.yokaiworks.kon_backend.list.service.concretes;

import com.yokaiworks.kon_backend.common.SlugUtils;
import com.yokaiworks.kon_backend.list.model.dto.*;
import com.yokaiworks.kon_backend.list.model.entity.UserMediaEntry;
import com.yokaiworks.kon_backend.list.repository.abstracts.MediaListRepository;
import com.yokaiworks.kon_backend.list.service.abstracts.MediaListService;
import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;
import com.yokaiworks.kon_backend.profile.repository.abstracts.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MediaListServiceImpl implements MediaListService {

    private final MediaListRepository mediaListRepository;
    private final ProfileRepository   profileRepository;
    private final JdbcTemplate        jdbc;

    // -------------------------------------------------------------------------
    // Standart liste
    // -------------------------------------------------------------------------

    @Override
    public PageResultDto<MediaEntryDto> getListByUsername(String username, Long viewerUserId, String status,
                                                          String type, int page, int perPage) {
        boolean isOwner = profileRepository.findByUsername(username)
                .map(p -> p.id().equals(viewerUserId))
                .orElse(false);

        page    = Math.max(page, 1);
        perPage = Math.min(Math.max(perPage, 1), 50);
        int offset = (page - 1) * perPage;

        int total = mediaListRepository.countByUsername(username, status, type, isOwner);
        List<UserMediaEntry> entries = mediaListRepository
                .findByUsername(username, status, type, isOwner, perPage, offset);

        List<MediaEntryDto> dtos = toEntryDtos(entries);
        return PageResultDto.of(dtos, page, perPage, total);
    }

    @Override
    public PageResultDto<MediaEntryDto> getMyList(Long userId, String status,
                                                  String type, int page, int perPage) {
        page    = Math.max(page, 1);
        perPage = Math.min(Math.max(perPage, 1), 50);
        int offset = (page - 1) * perPage;

        int total = mediaListRepository.countByUserId(userId, status);
        List<UserMediaEntry> entries = mediaListRepository
                .findByUserId(userId, status, perPage, offset);

        List<MediaEntryDto> dtos = toEntryDtos(entries);
        return PageResultDto.of(dtos, page, perPage, total);
    }

    @Override
    public MediaEntryDto getEntry(Long userId, int mediaId, Long viewerUserId) {
        UserMediaEntry entry = mediaListRepository.findByUserAndMedia(userId, mediaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Kayıt bulunamadı"));

        if (entry.isPrivate() && !userId.equals(viewerUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bu kayıt gizli");
        }

        Map<Integer, MediaEntryDto.MediaSummaryDto> mediaMap = fetchMediaSummaries(List.of(mediaId));
        return toEntryDto(entry, mediaMap.get(mediaId));
    }

    @Override
    public MediaEntryDto upsertEntry(Long userId, int mediaId, UpsertEntryDto dto) {
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM media WHERE id = ?", Integer.class, mediaId);
        if (exists == null || exists == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media bulunamadı: " + mediaId);
        }

        UserMediaEntry entry = mediaListRepository.upsertEntry(
                userId, mediaId, dto.status(), dto.score(),
                dto.progress(), dto.progressVolumes(),
                dto.notes(), dto.isPrivate(), dto.repeatCount(),
                dto.startedAt(), dto.finishedAt()
        );

        profileRepository.recalculateStats(userId);

        Map<Integer, MediaEntryDto.MediaSummaryDto> mediaMap = fetchMediaSummaries(List.of(mediaId));
        return toEntryDto(entry, mediaMap.get(mediaId));
    }

    @Override
    public void deleteEntry(Long userId, int mediaId) {
        mediaListRepository.findByUserAndMedia(userId, mediaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Kayıt bulunamadı"));
        mediaListRepository.deleteEntry(userId, mediaId);
        profileRepository.recalculateStats(userId);
    }

    // -------------------------------------------------------------------------
    // Custom listeler
    // -------------------------------------------------------------------------

    @Override
    public List<CustomListDto> getCustomListsByUsername(String username, Long viewerUserId) {
        // Sahip mi? Sahipse private listeleri de göster
        boolean isOwner = profileRepository.findByUsername(username)
                .map(p -> p.id().equals(viewerUserId))
                .orElse(false);

        return mediaListRepository.findCustomListsByUsername(username, isOwner)
                .stream()
                .map(cl -> toCustomListDto(cl, List.of(), viewerUserId))
                .toList();
    }

    @Override
    public List<CustomListDto> getMyCustomLists(Long userId) {
        return mediaListRepository.findCustomListsByUserId(userId, true)
                .stream()
                .map(cl -> toCustomListDto(cl, List.of(), userId))
                .toList();
    }

    @Override
    public CustomListDto getCustomListBySlug(String username, String slug, Long viewerUserId) {
        MediaListRepository.CustomListData list = mediaListRepository
                .findCustomListByUsernameAndSlug(username, slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Liste bulunamadı"));

        boolean isOwner = list.userId().equals(viewerUserId);
        if (!list.isPublic() && !isOwner) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Liste bulunamadı");
            // NOT_FOUND dönüyoruz — private liste var olduğunu belli etmeyelim
        }

        List<MediaListRepository.ReactionData> reactions =
                mediaListRepository.findReactionsByListId(list.id());

        return toCustomListDto(list, reactions, viewerUserId);
    }

    @Override
    public CustomListDto createCustomList(Long userId, CreateCustomListDto dto) {
        String slug = generateUniqueSlug(userId, dto.name(), null);

        Long listId = mediaListRepository.createCustomList(
                userId, dto.name(), slug, dto.description(),
                dto.isPublic(), dto.coverImageUrl()
        );

        return getCustomListBySlug(
                profileRepository.findById(userId).orElseThrow().username(),
                slug, userId
        );
    }

    @Override
    public CustomListDto updateCustomList(Long listId, Long userId, CreateCustomListDto dto) {
        assertListOwner(listId, userId);

        String slug = generateUniqueSlug(userId, dto.name(), listId);
        mediaListRepository.updateCustomList(
                listId, dto.name(), slug, dto.description(),
                dto.isPublic(), dto.coverImageUrl()
        );

        return mediaListRepository.findCustomListById(listId)
                .map(cl -> toCustomListDto(cl, List.of(), userId))
                .orElseThrow();
    }

    @Override
    public void deleteCustomList(Long listId, Long userId) {
        assertListOwner(listId, userId);
        mediaListRepository.deleteCustomList(listId);
    }

    @Override
    public void addToCustomList(Long listId, Long userId, int mediaId, String note) {
        assertListOwner(listId, userId);
        mediaListRepository.addToCustomList(listId, mediaId, note);
    }

    @Override
    public void removeFromCustomList(Long listId, Long userId, int mediaId) {
        assertListOwner(listId, userId);
        mediaListRepository.removeFromCustomList(listId, mediaId);
    }

    @Override
    public PageResultDto<CustomListEntryDto> getCustomListEntries(Long listId, int page, int perPage) {
        int offset = (page - 1) * perPage;
        List<MediaListRepository.CustomListEntryData> rawItems = mediaListRepository.findEntriesByListId(listId, perPage, offset);
        List<CustomListEntryDto> items = rawItems.stream().map(r -> new CustomListEntryDto(
                r.mediaId(), r.note(), r.titleRomaji(), r.titleEnglish(),
                r.coverImageMedium(), r.coverColor(), r.type(), r.format(), r.status()
        )).toList();
        int total = mediaListRepository.countEntriesByListId(listId);
        return PageResultDto.of(items, page, perPage, total);
    }

    @Override
    public void upsertReaction(Long listId, Long userId, String emoji) {
        mediaListRepository.findCustomListById(listId)
                .filter(l -> l.isPublic() || l.userId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Liste bulunamadı"));
        mediaListRepository.upsertReaction(listId, userId, emoji);
    }

    @Override
    public void deleteReaction(Long listId, Long userId) {
        mediaListRepository.deleteReaction(listId, userId);
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private void assertListOwner(Long listId, Long userId) {
        MediaListRepository.CustomListData list = mediaListRepository.findCustomListById(listId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Liste bulunamadı"));
        if (!list.userId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bu liste size ait değil");
        }
    }

    /**
     * Benzersiz slug üretir.
     * "Favori Animelerim" → "favori-animelerim"
     * Çakışırsa → "favori-animelerim-2", "favori-animelerim-3" ...
     */
    private String generateUniqueSlug(Long userId, String name, Long excludeListId) {
        String base = SlugUtils.toSlug(name);
        String slug = base;
        int counter = 2;

        while (mediaListRepository.slugExistsForUser(userId, slug, excludeListId)) {
            slug = base + "-" + counter++;
        }

        return slug;
    }

    private List<MediaEntryDto> toEntryDtos(List<UserMediaEntry> entries) {
        if (entries.isEmpty()) return List.of();

        List<Integer> mediaIds = entries.stream().map(UserMediaEntry::mediaId).toList();
        Map<Integer, MediaEntryDto.MediaSummaryDto> mediaMap = fetchMediaSummaries(mediaIds);

        return entries.stream()
                .map(e -> toEntryDto(e, mediaMap.get(e.mediaId())))
                .toList();
    }

    private Map<Integer, MediaEntryDto.MediaSummaryDto> fetchMediaSummaries(List<Integer> mediaIds) {
        if (mediaIds.isEmpty()) return Map.of();

        String placeholders = mediaIds.stream().map(id -> "?").collect(Collectors.joining(","));

        return jdbc.query(
                "SELECT id, type, format, status, title_romaji, title_english, " +
                        "cover_image_medium, cover_color, episodes, chapters, season_year, start_year " +
                        "FROM media WHERE id IN (" + placeholders + ")",
                mediaIds.toArray(),
                (rs, rn) -> new MediaEntryDto.MediaSummaryDto(
                        rs.getInt("id"), rs.getString("type"), rs.getString("format"),
                        rs.getString("status"), rs.getString("title_romaji"),
                        rs.getString("title_english"), rs.getString("cover_image_medium"),
                        rs.getString("cover_color"),
                        rs.getObject("episodes", Integer.class),
                        rs.getObject("chapters", Integer.class),
                        rs.getObject("season_year", Integer.class),
                        rs.getObject("start_year", Integer.class)
                )
        ).stream().collect(Collectors.toMap(MediaEntryDto.MediaSummaryDto::id, s -> s));
    }

    private MediaEntryDto toEntryDto(UserMediaEntry e, MediaEntryDto.MediaSummaryDto media) {
        return new MediaEntryDto(
                e.id(), e.mediaId(), e.status(), e.score(),
                e.progress(), e.progressVolumes(), e.repeatCount(),
                e.notes(), e.isPrivate(),
                e.startedAt(), e.finishedAt(), e.updatedAt(), media
        );
    }

    private CustomListDto toCustomListDto(
            MediaListRepository.CustomListData cl,
            List<MediaListRepository.ReactionData> reactions,
            Long viewerUserId
    ) {
        List<CustomListDto.ReactionSummaryDto> reactionSummaries = reactions.stream()
                .map(r -> new CustomListDto.ReactionSummaryDto(
                        r.emoji(), r.count(),
                        viewerUserId != null && r.userId().equals(viewerUserId)
                ))
                .toList();

        return new CustomListDto(
                cl.id(), cl.ownerUsername(), cl.name(), cl.slug(),
                cl.description(), cl.isPublic(), cl.coverImageUrl(),
                cl.entryCount(), reactionSummaries, cl.createdAt(), cl.updatedAt()
        );
    }
}