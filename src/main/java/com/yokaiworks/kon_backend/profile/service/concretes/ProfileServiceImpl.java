package com.yokaiworks.kon_backend.profile.service.concretes;

import com.yokaiworks.kon_backend.profile.model.dto.ProfileDto;
import com.yokaiworks.kon_backend.profile.model.dto.UpdateProfileDto;
import com.yokaiworks.kon_backend.profile.model.entity.UserProfile;
import com.yokaiworks.kon_backend.profile.model.entity.UserStats;
import com.yokaiworks.kon_backend.profile.repository.abstracts.ProfileRepository;
import com.yokaiworks.kon_backend.profile.service.abstracts.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class ProfileServiceImpl implements ProfileService {

    private final ProfileRepository profileRepository;

    @Override
    public ProfileDto getProfile(String username, Long viewerUserId) {
        UserProfile profile = profileRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Kullanıcı bulunamadı: " + username
                ));

        UserStats stats = profileRepository.findStatsByUserId(profile.id())
                .orElse(null);

        Boolean isFollowing = null;
        if (viewerUserId != null && !viewerUserId.equals(profile.id())) {
            isFollowing = profileRepository.isFollowing(viewerUserId, profile.id());
        }

        return toDto(profile, stats, isFollowing);
    }

    @Override
    public ProfileDto updateProfile(Long userId, UpdateProfileDto dto) {
        profileRepository.updateProfile(
                userId,
                dto.bio(),
                dto.pronouns(),
                dto.location(),
                dto.websiteUrl(),
                dto.avatarUrl(),
                dto.bannerUrl()
        );

        UserProfile updated = profileRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Kullanıcı bulunamadı"
                ));

        UserStats stats = profileRepository.findStatsByUserId(userId).orElse(null);
        return toDto(updated, stats, null);
    }

    @Override
    public void follow(Long followerId, String targetUsername) {
        UserProfile target = profileRepository.findByUsername(targetUsername)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Kullanıcı bulunamadı: " + targetUsername
                ));

        if (target.id().equals(followerId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Kendinizi takip edemezsiniz"
            );
        }

        profileRepository.follow(followerId, target.id());
    }

    @Override
    public void unfollow(Long followerId, String targetUsername) {
        UserProfile target = profileRepository.findByUsername(targetUsername)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Kullanıcı bulunamadı: " + targetUsername
                ));

        profileRepository.unfollow(followerId, target.id());
    }

    // -------------------------------------------------------------------------
    // Mapper
    // -------------------------------------------------------------------------

    private ProfileDto toDto(UserProfile p, UserStats stats, Boolean isFollowing) {
        ProfileDto.StatsDto statsDto = stats != null
                ? new ProfileDto.StatsDto(
                stats.animeCount(),
                stats.mangaCount(),
                stats.episodesWatched(),
                stats.chaptersRead(),
                stats.meanScore()
        )
                : new ProfileDto.StatsDto(0, 0, 0, 0, BigDecimal.ZERO);

        return new ProfileDto(
                p.id(),
                p.username(),
                p.role(),
                p.avatarUrl(),
                p.bannerUrl(),
                p.bio(),
                p.pronouns(),
                p.location(),
                p.websiteUrl(),
                statsDto,
                p.createdAt(),
                isFollowing
        );
    }
}