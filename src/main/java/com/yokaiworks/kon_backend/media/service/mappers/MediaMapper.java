package com.yokaiworks.kon_backend.media.service.mappers;

import com.yokaiworks.kon_backend.media.model.dto.*;
import com.yokaiworks.kon_backend.media.model.entity.Character;
import com.yokaiworks.kon_backend.media.model.entity.Media;
import com.yokaiworks.kon_backend.media.model.entity.Staff;
import com.yokaiworks.kon_backend.media.repository.abstracts.CharacterRepository;
import com.yokaiworks.kon_backend.media.repository.abstracts.MediaRepository;
import com.yokaiworks.kon_backend.media.repository.abstracts.StaffRepository;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Entity → DTO dönüşümleri.
 * Service'ten ayrıldı — Single Responsibility.
 * Her metot saf dönüşüm yapar, iş mantığı içermez.
 */
@Component
public class MediaMapper {

    // -------------------------------------------------------------------------
    // Media
    // -------------------------------------------------------------------------

    public MediaCardDto toCard(Media m, List<String> genres) {
        return new MediaCardDto(
                m.id(),
                m.type(),
                m.format(),
                m.status(),
                new MediaCardDto.TitleDto(
                        m.titleRomaji(),
                        m.titleEnglish(),
                        m.titleNative()
                ),
                new MediaCardDto.CoverImageDto(
                        m.coverImageLarge(),
                        m.coverImageMedium(),
                        m.coverColor()
                ),
                m.episodes(),
                m.chapters(),
                m.season(),
                m.seasonYear(),
                new MediaCardDto.ScoreDto(
                        m.averageScore(),
                        m.malScore(),
                        null,
                        0
                ),
                m.popularity(),
                genres
        );
    }

    public MediaDetailDto toDetail(
            Media m,
            List<String> genres,
            List<MediaRepository.MediaTagData> tags,
            List<MediaRepository.MediaStudioData> studios,
            List<MediaRepository.MediaExternalLinkData> externalLinks,
            List<MediaRepository.MediaRankingData> rankings,
            MediaRepository.AiringData airing,
            Double konScore,
            Integer voteCount
    ) {
        return new MediaDetailDto(
                m.id(),
                m.idMal(),
                m.type(),
                m.format(),
                m.status(),
                m.source(),
                m.countryOfOrigin(),
                m.isAdult(),
                new MediaDetailDto.TitleDto(
                        m.titleRomaji(),
                        m.titleEnglish(),
                        m.titleNative()
                ),
                List.of(),              // synonyms — ayrıca çekilecek
                m.description(),
                new MediaDetailDto.CoverImageDto(
                        m.coverImageExtraLarge(),
                        m.coverImageLarge(),
                        m.coverImageMedium(),
                        m.coverColor()
                ),
                m.bannerImage(),
                toTrailer(m),
                m.episodes(),
                m.duration(),
                m.chapters(),
                m.volumes(),
                m.season(),
                m.seasonYear(),
                toMediaFuzzyDate(m.startYear(), m.startMonth(), m.startDay()),
                toMediaFuzzyDate(m.endYear(), m.endMonth(), m.endDay()),
                new MediaDetailDto.ScoreDto(
                        m.averageScore(),
                        m.malScore(),
                        konScore,
                        voteCount != null ? voteCount : 0
                ),
                m.popularity(),
                m.favourites(),
                m.trending(),
                genres,
                tags.stream().map(this::toTag).toList(),
                studios.stream().map(this::toStudio).toList(),
                externalLinks.stream().map(this::toExternalLink).toList(),
                rankings.stream().map(this::toRanking).toList(),
                airing != null ? new MediaDetailDto.AiringDto(airing.episode(), airing.airingAt()) : null,
                m.siteUrl(),
                null    // userContext — ileride
        );
    }

    // -------------------------------------------------------------------------
    // Character
    // -------------------------------------------------------------------------

    public CharacterCardDto toCharacterCard(
            CharacterRepository.CharacterWithRole cwr,
            List<CharacterRepository.VoiceActorData> voiceActors
    ) {
        Character c = cwr.character();
        return new CharacterCardDto(
                c.id(),
                c.nameFull(),
                c.nameNative(),
                c.imageLarge(),
                cwr.role(),
                voiceActors.stream().map(va -> new CharacterCardDto.VoiceActorDto(
                        va.staffId(),
                        va.nameFull(),
                        va.language(),
                        va.imageLarge()
                )).toList()
        );
    }

    public CharacterDetailDto toCharacterDetail(
            Character c,
            List<CharacterRepository.CharacterAppearance> appearances
    ) {
        return new CharacterDetailDto(
                c.id(),
                c.nameFull(),
                c.nameNative(),
                c.nameAlternative(),
                c.imageLarge(),
                c.description(),
                c.gender(),
                c.age(),
                c.bloodType(),
                toCharacterFuzzyDate(c.birthYear(), c.birthMonth(), c.birthDay()),
                c.favourites() != null ? c.favourites() : 0,
                appearances.stream().map(a -> new CharacterDetailDto.AppearanceDto(
                        a.mediaId(),
                        a.role(),
                        a.titleRomaji(),
                        a.titleEnglish(),
                        a.coverImageMedium()
                )).toList()
        );
    }

    // -------------------------------------------------------------------------
    // Staff
    // -------------------------------------------------------------------------

    public StaffCardDto toStaffCard(StaffRepository.StaffWithRole swr) {
        Staff s = swr.staff();
        return new StaffCardDto(
                s.id(),
                s.nameFull(),
                s.nameNative(),
                s.imageLarge(),
                swr.role()
        );
    }

    // -------------------------------------------------------------------------
    // Relation
    // -------------------------------------------------------------------------

    public RelationDto toRelation(MediaRepository.MediaRelationData rel, Media related) {
        return new RelationDto(
                related.id(),
                rel.relationType(),
                related.type(),
                related.format(),
                related.status(),
                new RelationDto.TitleDto(
                        related.titleRomaji(),
                        related.titleEnglish(),
                        related.titleNative()
                ),
                new RelationDto.CoverImageDto(
                        related.coverImageLarge(),
                        related.coverImageMedium(),
                        related.coverColor()
                )
        );
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private MediaDetailDto.TrailerDto toTrailer(Media m) {
        if (m.trailerId() == null) return null;
        return new MediaDetailDto.TrailerDto(m.trailerId(), m.trailerSite(), m.trailerThumbnail());
    }

    private MediaDetailDto.FuzzyDateDto toMediaFuzzyDate(Integer year, Integer month, Integer day) {
        if (year == null && month == null && day == null) return null;
        return new MediaDetailDto.FuzzyDateDto(year, month, day);
    }

    private CharacterDetailDto.FuzzyDateDto toCharacterFuzzyDate(Integer year, Integer month, Integer day) {
        if (year == null && month == null && day == null) return null;
        return new CharacterDetailDto.FuzzyDateDto(year, month, day);
    }

    private MediaDetailDto.TagDto toTag(MediaRepository.MediaTagData t) {
        return new MediaDetailDto.TagDto(
                t.id(), t.name(), t.category(),
                t.rank(), t.isGeneralSpoiler(), t.isMediaSpoiler()
        );
    }

    private MediaDetailDto.StudioDto toStudio(MediaRepository.MediaStudioData s) {
        return new MediaDetailDto.StudioDto(
                s.id(), s.name(), s.isMain(), s.isAnimationStudio()
        );
    }

    private MediaDetailDto.ExternalLinkDto toExternalLink(MediaRepository.MediaExternalLinkData l) {
        return new MediaDetailDto.ExternalLinkDto(
                l.site(), l.url(), l.type(), l.language(), l.icon(), l.color()
        );
    }

    private MediaDetailDto.RankingDto toRanking(MediaRepository.MediaRankingData r) {
        return new MediaDetailDto.RankingDto(
                r.rank(), r.type(), r.context(), r.allTime(), r.year(), r.season()
        );
    }
}