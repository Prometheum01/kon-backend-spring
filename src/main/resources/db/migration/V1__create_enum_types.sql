CREATE TYPE media_type AS ENUM (
    'ANIME',
    'MANGA'
);

CREATE TYPE media_format AS ENUM (
    'TV',
    'TV_SHORT',
    'MOVIE',
    'SPECIAL',
    'OVA',
    'ONA',
    'MUSIC',
    'MANGA',
    'NOVEL',
    'ONE_SHOT'
);

CREATE TYPE media_status AS ENUM (
    'FINISHED',
    'RELEASING',
    'NOT_YET_RELEASED',
    'CANCELLED',
    'HIATUS'
);

CREATE TYPE media_season AS ENUM (
    'WINTER',
    'SPRING',
    'SUMMER',
    'FALL'
);

CREATE TYPE media_source AS ENUM (
    'ORIGINAL',
    'MANGA',
    'LIGHT_NOVEL',
    'VISUAL_NOVEL',
    'VIDEO_GAME',
    'OTHER',
    'NOVEL',
    'DOUJINSHI',
    'ANIME',
    'WEB_NOVEL',
    'LIVE_ACTION',
    'GAME',
    'COMIC',
    'MULTIMEDIA_PROJECT',
    'PICTURE_BOOK'
);

CREATE TYPE character_role AS ENUM (
    'MAIN',
    'SUPPORTING',
    'BACKGROUND'
);

CREATE TYPE media_relation AS ENUM (
    'ADAPTATION',
    'PREQUEL',
    'SEQUEL',
    'PARENT',
    'SIDE_STORY',
    'CHARACTER',
    'SUMMARY',
    'ALTERNATIVE',
    'SPIN_OFF',
    'OTHER',
    'SOURCE',
    'COMPILATION',
    'CONTAINS'
);

CREATE TYPE media_rank_type AS ENUM (
    'RATED',
    'POPULAR'
);

CREATE TYPE external_link_type AS ENUM (
    'INFO',
    'STREAMING',
    'SOCIAL',
    'OTHER'
);