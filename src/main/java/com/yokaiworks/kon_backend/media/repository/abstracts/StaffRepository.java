package com.yokaiworks.kon_backend.media.repository.abstracts;

import com.yokaiworks.kon_backend.media.model.entity.Staff;

import java.util.List;
import java.util.Optional;

public interface StaffRepository {

    /** Media'nın yapım ekibi (sayfalı). */
    List<StaffWithRole> findByMediaId(int mediaId, int limit, int offset);

    /** Toplam staff sayısı (bir media için). */
    int countByMediaId(int mediaId);

    /** ID ile staff detayı. */
    Optional<Staff> findById(int id);

    record StaffWithRole(
            Staff  staff,
            String role    // "Director" | "Music" | "Series Composition" ...
    ) {}
}