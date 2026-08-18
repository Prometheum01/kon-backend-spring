package com.yokaiworks.kon_backend.media.service.abstracts;

import com.yokaiworks.kon_backend.media.model.dto.*;

public interface MediaService {

    /** Filtreli ve sayfalı media listesi. */
    PageResultDto<MediaCardDto> getMediaList(MediaFilterDto filter);

    /** Tek media detayı. */
    MediaDetailDto getMediaDetail(int id);

    /** Media'nın karakter listesi (sayfalı). */
    PageResultDto<CharacterCardDto> getCharacters(int mediaId, int page, int perPage);

    /** Media'nın yapım ekibi (sayfalı). */
    PageResultDto<StaffCardDto> getStaff(int mediaId, int page, int perPage);

    /** Media'nın ilişkili animeleri. */
    java.util.List<RelationDto> getRelations(int mediaId);

    /** Tüm genre'ların listesi. */
    java.util.List<String> getAllGenres();
}