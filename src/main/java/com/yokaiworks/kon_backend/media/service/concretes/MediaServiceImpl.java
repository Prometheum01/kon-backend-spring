package com.yokaiworks.kon_backend.media.service.concretes;

import com.yokaiworks.kon_backend.media.model.dto.*;
import com.yokaiworks.kon_backend.media.model.entity.Media;
import com.yokaiworks.kon_backend.media.repository.abstracts.CharacterRepository;
import com.yokaiworks.kon_backend.media.repository.abstracts.MediaRepository;
import com.yokaiworks.kon_backend.media.repository.abstracts.StaffRepository;
import com.yokaiworks.kon_backend.media.service.abstracts.MediaService;
import com.yokaiworks.kon_backend.media.service.mappers.MediaMapper;
import com.yokaiworks.kon_backend.comment.repository.abstracts.CommentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MediaServiceImpl implements MediaService {

    private final MediaRepository mediaRepository;
    private final CharacterRepository characterRepository;
    private final StaffRepository staffRepository;
    private final CommentRepository commentRepository;
    private final MediaMapper mapper;

    @Override
    public PageResultDto<MediaCardDto> getMediaList(MediaFilterDto filter) {
        List<Media> entities = mediaRepository.findAll(filter);
        int total            = mediaRepository.countAll(filter);

        List<MediaCardDto> cards = entities.stream()
                .map(m -> mapper.toCard(m, mediaRepository.findGenresByMediaId(m.id())))
                .toList();

        return PageResultDto.of(cards, filter.page(), filter.perPage(), total);
    }

    @Override
    public MediaDetailDto getMediaDetail(int id) {
        Media media = mediaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Media bulunamadı: " + id
                ));

        var summary = commentRepository.findScoreSummary(id).orElse(null);
        Double konScore = (summary != null && summary.konScore() != null) ? summary.konScore().doubleValue() : null;
        Integer voteCount = summary != null ? summary.voteCount() : 0;

        return mapper.toDetail(
                media,
                mediaRepository.findGenresByMediaId(id),
                mediaRepository.findTagsByMediaId(id),
                mediaRepository.findStudiosByMediaId(id),
                mediaRepository.findExternalLinksByMediaId(id),
                mediaRepository.findRankingsByMediaId(id),
                mediaRepository.findNextAiringByMediaId(id).orElse(null),
                konScore,
                voteCount
        );
    }

    @Override
    public PageResultDto<CharacterCardDto> getCharacters(int mediaId, int page, int perPage) {
        // Geçerli aralık kontrolü
        if (page <= 0)    page    = 1;
        if (perPage <= 0) perPage = 25;
        if (perPage > 50) perPage = 50;

        int offset = (page - 1) * perPage;
        int total  = characterRepository.countByMediaId(mediaId);

        List<CharacterCardDto> cards = characterRepository
                .findByMediaId(mediaId, perPage, offset)
                .stream()
                .map(cwr -> mapper.toCharacterCard(
                        cwr,
                        characterRepository.findVoiceActorsByCharacterAndMedia(
                                cwr.character().id(), mediaId
                        )
                ))
                .toList();

        return PageResultDto.of(cards, page, perPage, total);
    }

    @Override
    public PageResultDto<StaffCardDto> getStaff(int mediaId, int page, int perPage) {
        if (page <= 0)    page    = 1;
        if (perPage <= 0) perPage = 25;
        if (perPage > 50) perPage = 50;

        int offset = (page - 1) * perPage;
        int total  = staffRepository.countByMediaId(mediaId);

        List<StaffCardDto> cards = staffRepository
                .findByMediaId(mediaId, perPage, offset)
                .stream()
                .map(mapper::toStaffCard)
                .toList();

        return PageResultDto.of(cards, page, perPage, total);
    }

    @Override
    public List<RelationDto> getRelations(int mediaId) {
        return mediaRepository.findRelationsByMediaId(mediaId)
                .stream()
                .map(rel -> mediaRepository.findById(rel.relatedId())
                        .map(related -> mapper.toRelation(rel, related))
                        .orElse(null)
                )
                .filter(rel -> rel != null)
                .toList();
    }

    @Override
    public List<String> getAllGenres() {
        return mediaRepository.findAllGenres();
    }
}