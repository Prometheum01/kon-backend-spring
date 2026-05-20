package com.yokaiworks.kon_backend.watchparty.service.abstracts;

import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;
import com.yokaiworks.kon_backend.watchparty.model.dto.WatchPartyDto;

public interface WatchPartyService {

    /** Aktif public party listesi */
    PageResultDto<WatchPartyDto> getActiveParties(int page, int perPage);

    /** Tek party detayı */
    WatchPartyDto getParty(String roomId);
}