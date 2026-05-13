package com.yokaiworks.kon_backend.profile.repository.abstracts;

import com.yokaiworks.kon_backend.profile.model.entity.UserProfile;
import com.yokaiworks.kon_backend.profile.model.entity.UserStats;

import java.util.Optional;

public interface ProfileRepository {

    Optional<UserProfile> findByUsername(String username);
    Optional<UserProfile> findById(Long userId);

    void updateProfile(Long userId, String bio, String pronouns,
                       String location, String websiteUrl,
                       String avatarUrl, String bannerUrl);

    // İstatistikler
    Optional<UserStats> findStatsByUserId(Long userId);
    void recalculateStats(Long userId);

    // Takip sistemi
    void follow(Long followerId, Long followingId);
    void unfollow(Long followerId, Long followingId);
    boolean isFollowing(Long followerId, Long followingId);
    int getFollowerCount(Long userId);
    int getFollowingCount(Long userId);
}