package com.yokaiworks.kon_backend.profile.service.abstracts;

import com.yokaiworks.kon_backend.profile.model.dto.ProfileDto;
import com.yokaiworks.kon_backend.profile.model.dto.UpdateProfileDto;

public interface ProfileService {

    /** Kullanıcı adına göre public profil. */
    ProfileDto getProfile(String username, Long viewerUserId);

    /** Kendi profilini güncelle. */
    ProfileDto updateProfile(Long userId, UpdateProfileDto dto);

    /** Birini takip et. */
    void follow(Long followerId, String targetUsername);

    /** Takibi bırak. */
    void unfollow(Long followerId, String targetUsername);
}