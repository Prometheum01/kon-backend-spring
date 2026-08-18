package com.yokaiworks.kon_backend.sync.anilist;

public final class AniListQueries {

    private AniListQueries() {}

    public static final String MEDIA_PAGE = """
            query ($page: Int, $perPage: Int, $type: MediaType) {
              Page(page: $page, perPage: $perPage) {
                pageInfo {
                  currentPage
                  lastPage
                  hasNextPage
                  total
                }
                media(type: $type, sort: ID) {
                  id
                  idMal
                  type
                  format
                  status
                  source
                  countryOfOrigin
                  isAdult
                  hashtag
                  updatedAt
                  popularity
                  favourites
                  trending
                  averageScore
                  meanScore
                  episodes
                  duration
                  chapters
                  volumes
                  season
                  seasonYear
                  seasonInt
                  siteUrl
                  title {
                    romaji
                    english
                    native
                  }
                  description(asHtml: false)
                  startDate { year month day }
                  endDate { year month day }
                  coverImage {
                    extraLarge
                    large
                    medium
                    color
                  }
                  bannerImage
                  trailer {
                    id
                    site
                    thumbnail
                  }
                  synonyms
                  genres
                  tags {
                    id
                    name
                    description
                    category
                    rank
                    isGeneralSpoiler
                    isMediaSpoiler
                    isAdult
                  }
                  relations {
                    edges {
                      relationType
                      node { id }
                    }
                  }
                  studios {
                    edges {
                      isMain
                      node {
                        id
                        name
                        isAnimationStudio
                        favourites
                        siteUrl
                      }
                    }
                  }
                  externalLinks {
                    id
                    url
                    site
                    siteId
                    type
                    language
                    color
                    icon
                  }
                  rankings {
                    id
                    rank
                    type
                    format
                    year
                    season
                    allTime
                    context
                  }
                  nextAiringEpisode {
                    id
                    airingAt
                    episode
                    mediaId
                  }
                  streamingEpisodes {
                    title
                    thumbnail
                    url
                    site
                  }
                }
              }
            }
            """;

    /**
     * YENİ — Tek bir media'yı ID ile çeker.
     *
     * Bunu ekleme sebebi: SyncScheduler.dailyDeltaSync() eskiden MEDIA_PAGE'i
     * "id" değişkeniyle çağırmaya çalışıyordu, ama MEDIA_PAGE sorgusu ne $id
     * değişkeni tanımlıyor ne de media(...) çağrısında id: filtresi var.
     * Sonuç: delta sync her zaman ID sıralamasındaki ilk medyayı çekiyordu,
     * hedeflenen mediaId'yi değil. Bu sorgu id: $id filtresini gerçekten
     * kullanıyor.
     *
     * Alan seçimi MEDIA_PAGE'in media{...} bloğuyla birebir aynı — tutarlılık
     * için. variables: { id: 1 }
     */
    public static final String MEDIA_BY_ID = """
            query ($id: Int) {
              Media(id: $id) {
                id
                idMal
                type
                format
                status
                source
                countryOfOrigin
                isAdult
                hashtag
                updatedAt
                popularity
                favourites
                trending
                averageScore
                meanScore
                episodes
                duration
                chapters
                volumes
                season
                seasonYear
                seasonInt
                siteUrl
                title {
                  romaji
                  english
                  native
                }
                description(asHtml: false)
                startDate { year month day }
                endDate { year month day }
                coverImage {
                  extraLarge
                  large
                  medium
                  color
                }
                bannerImage
                trailer {
                  id
                  site
                  thumbnail
                }
                synonyms
                genres
                tags {
                  id
                  name
                  description
                  category
                  rank
                  isGeneralSpoiler
                  isMediaSpoiler
                  isAdult
                }
                relations {
                  edges {
                    relationType
                    node { id }
                  }
                }
                studios {
                  edges {
                    isMain
                    node {
                      id
                      name
                      isAnimationStudio
                      favourites
                      siteUrl
                    }
                  }
                }
                externalLinks {
                  id
                  url
                  site
                  siteId
                  type
                  language
                  color
                  icon
                }
                rankings {
                  id
                  rank
                  type
                  format
                  year
                  season
                  allTime
                  context
                }
                nextAiringEpisode {
                  id
                  airingAt
                  episode
                  mediaId
                }
                streamingEpisodes {
                  title
                  thumbnail
                  url
                  site
                }
              }
            }
            """;

    /**
     * Bir media'nın karakterlerini ve seslendirmenlerini çeker.
     * variables: { mediaId: 1, page: 1 }
     */
    public static final String MEDIA_CHARACTERS = """
            query ($mediaId: Int, $page: Int) {
              Media(id: $mediaId) {
                characters(page: $page, perPage: 25, sort: ROLE) {
                  pageInfo { hasNextPage }
                  edges {
                    role
                    node {
                      id
                      name {
                        first
                        middle
                        last
                        full
                        native
                        alternative
                        alternativeSpoiler
                      }
                      image { large medium }
                      description(asHtml: false)
                      gender
                      bloodType
                      age
                      dateOfBirth { year month day }
                      favourites
                      siteUrl
                    }
                    voiceActorRoles {
                      roleNotes
                      dubGroup
                      voiceActor {
                        id
                        name {
                          first
                          middle
                          last
                          full
                          native
                          alternative
                        }
                        languageV2
                        image { large medium }
                        description(asHtml: false)
                        primaryOccupations
                        gender
                        bloodType
                        age
                        dateOfBirth { year month day }
                        dateOfDeath { year month day }
                        homeTown
                        favourites
                        siteUrl
                      }
                    }
                  }
                }
              }
            }
            """;

    /**
     * Bir media'nın yapım ekibini çeker.
     * variables: { mediaId: 1, page: 1 }
     */
    public static final String MEDIA_STAFF = """
            query ($mediaId: Int, $page: Int) {
              Media(id: $mediaId) {
                staff(page: $page, perPage: 25) {
                  pageInfo { hasNextPage }
                  edges {
                    role
                    node {
                      id
                      name {
                        first
                        middle
                        last
                        full
                        native
                        alternative
                      }
                      languageV2
                      image { large medium }
                      description(asHtml: false)
                      primaryOccupations
                      gender
                      bloodType
                      age
                      dateOfBirth { year month day }
                      dateOfDeath { year month day }
                      homeTown
                      favourites
                      siteUrl
                    }
                  }
                }
              }
            }
            """;

    /**
     * Delta sync için — son X saniyede güncellenen media ID'lerini çeker.
     * variables: { page: 1, updatedAtGreater: 1234567890 }
     */
    public static final String UPDATED_MEDIA = """
            query ($page: Int, $updatedAtGreater: Int) {
              Page(page: $page, perPage: 50) {
                pageInfo { hasNextPage }
                media(
                  sort: UPDATED_AT_DESC,
                  updatedAt_greater: $updatedAtGreater
                ) {
                  id
                  updatedAt
                }
              }
            }
            """;
}