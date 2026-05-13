package com.yokaiworks.kon_backend.sync.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.yokaiworks.kon_backend.sync.anilist.AniListClient;
import com.yokaiworks.kon_backend.sync.anilist.AniListQueries;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Karakter ve staff verilerini AniList'ten çekip DB'ye yazar.
 *
 * Özellikler:
 * - Atomic: bir media için ya hepsi girer ya hiçbiri (transaction)
 * - Resumable: kaldığı yerden devam eder (media_sync_status tablosu)
 * - Rate limit safe: RateLimiter üzerinden istek atar
 * - Hata toleranslı: bir media başarısız olursa diğerleri etkilenmez
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CharacterSyncService {

    private final AniListClient aniListClient;
    private final JdbcTemplate  jdbc;

    private final AtomicBoolean running = new AtomicBoolean(false);

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    @Async
    public void startSync() {
        if (!running.compareAndSet(false, true)) {
            log.warn("[CharSync] Zaten çalışıyor.");
            return;
        }

        log.info("[CharSync] Başlatıldı...");

        try {
            // Sadece henüz sync edilmemiş veya hata vermiş media'lar
            // (max 5 hata vermiş olanları artık deneme — sürekli tekrar etmesin)
            List<Integer> pending = jdbc.queryForList("""
                    SELECT mss.media_id
                    FROM media_sync_status mss
                    WHERE (mss.characters_synced = false OR mss.staff_synced = false)
                      AND mss.error_count < 5
                    ORDER BY
                        mss.error_count ASC,           -- az hatalıları önce
                        mss.last_attempted_at ASC NULLS FIRST  -- hiç denenmemişleri önce
                    """, Integer.class);

            log.info("[CharSync] {} media işlenecek", pending.size());

            int success = 0, failed = 0;

            for (Integer mediaId : pending) {
                try {
                    syncMedia(mediaId);
                    success++;
                    if (success % 10 == 0) {
                        log.info("[CharSync] İlerleme: {}/{}", success + failed, pending.size());
                    }
                } catch (Exception e) {
                    failed++;
                    recordError(mediaId, e.getMessage());
                    log.warn("[CharSync] media={} başarısız ({}): {}", mediaId, failed, e.getMessage());
                }
            }

            log.info("[CharSync] Tamamlandı. başarılı={}, başarısız={}", success, failed);

        } finally {
            running.set(false);
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    // -------------------------------------------------------------------------
    // Tek media için atomic sync
    // -------------------------------------------------------------------------

    /**
     * Bir media için karakter ve staff verilerini çekip DB'ye yazar.
     * Transaction içinde — hata olursa hiçbir şey yazılmaz.
     */
    @Transactional
    public void syncMedia(int mediaId) throws Exception {
        markAttempt(mediaId);

        // Önce tüm veriyi AniList'ten çek (henüz DB'ye yazmıyoruz)
        List<CharacterData> characters = fetchAllCharacters(mediaId);
        List<StaffData>     staff      = fetchAllStaff(mediaId);

        // Hepsi başarıyla çekildiyse DB'ye yaz
        for (CharacterData cd : characters) {
            upsertCharacter(cd.character());
            upsertMediaCharacter(mediaId, cd.character().path("id").asInt(), cd.role());
            for (VoiceActorData va : cd.voiceActors()) {
                upsertStaff(va.staff());
                upsertVoiceActor(mediaId, cd.character().path("id").asInt(),
                        va.staff().path("id").asInt(), va.language(),
                        va.roleNotes(), va.dubGroup());
            }
        }

        for (StaffData sd : staff) {
            upsertStaff(sd.staff());
            upsertMediaStaff(mediaId, sd.staff().path("id").asInt(), sd.role());
        }

        // Başarılı — durumu güncelle
        markSuccess(mediaId, !characters.isEmpty(), !staff.isEmpty() || characters.isEmpty());
    }

    // -------------------------------------------------------------------------
    // Veri çekme — DB'ye yazmadan önce hepsini toplar
    // -------------------------------------------------------------------------

    private List<CharacterData> fetchAllCharacters(int mediaId) throws Exception {
        List<CharacterData> result = new ArrayList<>();
        int page = 1;

        while (true) {
            JsonNode response = aniListClient.query(
                    AniListQueries.MEDIA_CHARACTERS,
                    Map.of("mediaId", mediaId, "page", page)
            ).block();

            if (response == null) break;

            JsonNode errors = response.path("errors");
            if (errors.isArray() && !errors.isEmpty()) {
                // AniList'ten hata geldi — exception fırlat, transaction rollback olsun
                throw new SyncException("AniList karakter hatası media=" + mediaId + ": " + errors);
            }

            JsonNode characters = response.path("data").path("Media").path("characters");

            for (JsonNode edge : characters.path("edges")) {
                JsonNode node = edge.path("node");
                String role   = edge.path("role").asText("SUPPORTING");

                List<VoiceActorData> vas = new ArrayList<>();
                for (JsonNode vaRole : edge.path("voiceActorRoles")) {
                    JsonNode va = vaRole.path("voiceActor");
                    if (!va.isMissingNode() && !va.isNull() && va.path("id").asInt() != 0) {
                        vas.add(new VoiceActorData(
                                va,
                                va.path("languageV2").asText("Japanese"),
                                vaRole.path("roleNotes").asText(null),
                                vaRole.path("dubGroup").asText(null)
                        ));
                    }
                }
                result.add(new CharacterData(node, role, vas));
            }

            boolean hasNext = characters.path("pageInfo").path("hasNextPage").asBoolean(false);
            if (!hasNext) break;
            page++;
        }

        return result;
    }

    private List<StaffData> fetchAllStaff(int mediaId) throws Exception {
        List<StaffData> result = new ArrayList<>();
        int page = 1;

        while (true) {
            JsonNode response = aniListClient.query(
                    AniListQueries.MEDIA_STAFF,
                    Map.of("mediaId", mediaId, "page", page)
            ).block();

            if (response == null) break;

            JsonNode errors = response.path("errors");
            if (errors.isArray() && !errors.isEmpty()) {
                throw new SyncException("AniList staff hatası media=" + mediaId + ": " + errors);
            }

            JsonNode staff = response.path("data").path("Media").path("staff");

            for (JsonNode edge : staff.path("edges")) {
                JsonNode node = edge.path("node");
                String role   = edge.path("role").asText();
                if (node.path("id").asInt() != 0 && !role.isBlank()) {
                    result.add(new StaffData(node, role));
                }
            }

            boolean hasNext = staff.path("pageInfo").path("hasNextPage").asBoolean(false);
            if (!hasNext) break;
            page++;
        }

        return result;
    }

    // -------------------------------------------------------------------------
    // DB upsert
    // -------------------------------------------------------------------------

    private void upsertCharacter(JsonNode c) {
        int id = c.path("id").asInt();
        if (id == 0) return;

        jdbc.update("""
                INSERT INTO characters (
                    id, name_first, name_middle, name_last, name_full, name_native,
                    name_alternative, name_alternative_spoiler,
                    image_large, image_medium, description,
                    gender, blood_type, age,
                    birth_year, birth_month, birth_day,
                    favourites, site_url, synced_at
                ) VALUES (
                    ?, ?, ?, ?, ?, ?,
                    ?::text[], ?::text[],
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, NOW()
                )
                ON CONFLICT (id) DO UPDATE SET
                    name_full    = EXCLUDED.name_full,
                    image_large  = EXCLUDED.image_large,
                    description  = EXCLUDED.description,
                    favourites   = EXCLUDED.favourites,
                    synced_at    = NOW()
                """,
                id,
                textOrNull(c.path("name").path("first")),
                textOrNull(c.path("name").path("middle")),
                textOrNull(c.path("name").path("last")),
                textOrNull(c.path("name").path("full")),
                textOrNull(c.path("name").path("native")),
                toSqlArray(c.path("name").path("alternative")),
                toSqlArray(c.path("name").path("alternativeSpoiler")),
                textOrNull(c.path("image").path("large")),
                textOrNull(c.path("image").path("medium")),
                textOrNull(c.path("description")),
                textOrNull(c.path("gender")),
                truncate(textOrNull(c.path("bloodType")), 20),
                textOrNull(c.path("age")),
                intOrNull(c.path("dateOfBirth").path("year")),
                intOrNull(c.path("dateOfBirth").path("month")),
                intOrNull(c.path("dateOfBirth").path("day")),
                intOrNull(c.path("favourites")),
                textOrNull(c.path("siteUrl"))
        );
    }

    private void upsertMediaCharacter(int mediaId, int characterId, String role) {
        if (characterId == 0) return;
        jdbc.update("""
                INSERT INTO media_characters (media_id, character_id, role)
                VALUES (?, ?, ?::character_role)
                ON CONFLICT (media_id, character_id) DO UPDATE SET role = EXCLUDED.role
                """, mediaId, characterId, role);
    }

    private void upsertStaff(JsonNode s) {
        int id = s.path("id").asInt();
        if (id == 0) return;

        jdbc.update("""
                INSERT INTO staff (
                    id, name_first, name_middle, name_last, name_full, name_native,
                    name_alternative, language, image_large, image_medium,
                    description, primary_occupations, gender, blood_type, age,
                    birth_year, birth_month, birth_day,
                    death_year, death_month, death_day,
                    home_town, favourites, site_url, synced_at
                ) VALUES (
                    ?, ?, ?, ?, ?, ?,
                    ?::text[], ?, ?, ?,
                    ?, ?::text[], ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?, NOW()
                )
                ON CONFLICT (id) DO UPDATE SET
                    name_full           = EXCLUDED.name_full,
                    image_large         = EXCLUDED.image_large,
                    primary_occupations = EXCLUDED.primary_occupations,
                    favourites          = EXCLUDED.favourites,
                    synced_at           = NOW()
                """,
                id,
                textOrNull(s.path("name").path("first")),
                textOrNull(s.path("name").path("middle")),
                textOrNull(s.path("name").path("last")),
                textOrNull(s.path("name").path("full")),
                textOrNull(s.path("name").path("native")),
                toSqlArray(s.path("name").path("alternative")),
                textOrNull(s.path("languageV2")),
                textOrNull(s.path("image").path("large")),
                textOrNull(s.path("image").path("medium")),
                textOrNull(s.path("description")),
                toSqlArray(s.path("primaryOccupations")),
                textOrNull(s.path("gender")),
                truncate(textOrNull(s.path("bloodType")), 20),
                intOrNull(s.path("age")),
                intOrNull(s.path("dateOfBirth").path("year")),
                intOrNull(s.path("dateOfBirth").path("month")),
                intOrNull(s.path("dateOfBirth").path("day")),
                intOrNull(s.path("dateOfDeath").path("year")),
                intOrNull(s.path("dateOfDeath").path("month")),
                intOrNull(s.path("dateOfDeath").path("day")),
                textOrNull(s.path("homeTown")),
                intOrNull(s.path("favourites")),
                textOrNull(s.path("siteUrl"))
        );
    }

    private void upsertMediaStaff(int mediaId, int staffId, String role) {
        if (staffId == 0 || role == null || role.isBlank()) return;
        jdbc.update("""
                INSERT INTO media_staff (media_id, staff_id, role)
                VALUES (?, ?, ?)
                ON CONFLICT (media_id, staff_id, role) DO NOTHING
                """, mediaId, staffId, role);
    }

    private void upsertVoiceActor(int mediaId, int characterId, int staffId,
                                  String language, String roleNotes, String dubGroup) {
        if (staffId == 0 || characterId == 0) return;
        jdbc.update("""
                INSERT INTO character_voice_actors
                    (media_id, character_id, staff_id, language, role_notes, dub_group)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (media_id, character_id, staff_id, language) DO NOTHING
                """, mediaId, characterId, staffId, language, roleNotes, dubGroup);
    }

    // -------------------------------------------------------------------------
    // Sync status yönetimi
    // -------------------------------------------------------------------------

    private void markAttempt(int mediaId) {
        jdbc.update("""
                INSERT INTO media_sync_status (media_id, last_attempted_at)
                VALUES (?, NOW())
                ON CONFLICT (media_id) DO UPDATE SET last_attempted_at = NOW()
                """, mediaId);
    }

    private void markSuccess(int mediaId, boolean charsSynced, boolean staffSynced) {
        jdbc.update("""
                UPDATE media_sync_status SET
                    characters_synced    = ?,
                    staff_synced         = ?,
                    characters_synced_at = CASE WHEN ? THEN NOW() ELSE characters_synced_at END,
                    staff_synced_at      = CASE WHEN ? THEN NOW() ELSE staff_synced_at END,
                    error_count          = 0,
                    last_error           = NULL
                WHERE media_id = ?
                """, charsSynced, staffSynced, charsSynced, staffSynced, mediaId);
    }

    private void recordError(int mediaId, String error) {
        jdbc.update("""
                INSERT INTO media_sync_status (media_id, error_count, last_error, last_attempted_at)
                VALUES (?, 1, ?, NOW())
                ON CONFLICT (media_id) DO UPDATE SET
                    error_count       = media_sync_status.error_count + 1,
                    last_error        = EXCLUDED.last_error,
                    last_attempted_at = NOW()
                """, mediaId, error != null ? error.substring(0, Math.min(error.length(), 500)) : null);
    }

    // -------------------------------------------------------------------------
    // Data records
    // -------------------------------------------------------------------------

    private record CharacterData(JsonNode character, String role, List<VoiceActorData> voiceActors) {}
    private record VoiceActorData(JsonNode staff, String language, String roleNotes, String dubGroup) {}
    private record StaffData(JsonNode staff, String role) {}

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private String toSqlArray(JsonNode node) {
        if (!node.isArray() || node.isEmpty()) return "{}";
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < node.size(); i++) {
            if (i > 0) sb.append(",");
            String val = node.get(i).asText("").replace("\\", "\\\\").replace("\"", "\\\"");
            sb.append("\"").append(val).append("\"");
        }
        return sb.append("}").toString();
    }

    private String textOrNull(JsonNode node) {
        return (node.isNull() || node.isMissingNode()) ? null : node.asText();
    }

    private Integer intOrNull(JsonNode node) {
        return (node.isNull() || node.isMissingNode()) ? null : node.asInt();
    }

    private String truncate(String value, int maxLength) {
        if (value == null) return null;
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    public static class SyncException extends RuntimeException {
        public SyncException(String message) { super(message); }
    }
}