package com.yokaiworks.kon_backend.sync;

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
}