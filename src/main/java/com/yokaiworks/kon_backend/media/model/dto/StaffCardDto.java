package com.yokaiworks.kon_backend.media.model.dto;

/**
 * Media'nın yapım ekibi listesinde gösterilen minimal bilgi.
 */
public record StaffCardDto(
        int    id,
        String nameFull,
        String nameNative,
        String imageLarge,
        String role          // "Director" | "Music" | "Series Composition" ...
) {}