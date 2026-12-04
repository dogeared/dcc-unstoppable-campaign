package com.example.unstoppable.offline;

import java.time.LocalDate;
import java.util.UUID;

/**
 * One queued offline edit. Fields not used by a given type stay null.
 * The id is generated on the device so a retried sync is idempotent.
 */
public record OfflineOperation(
        UUID id,
        OfflineOperationType type,
        Integer floorNumber,
        Integer bossQuestXp,
        String notes,
        LocalDate playedAt,
        Boolean successful,
        String achievementName,
        Integer xp,
        LocalDate completedAt) {
}
