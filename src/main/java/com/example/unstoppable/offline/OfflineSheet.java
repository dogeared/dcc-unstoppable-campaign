package com.example.unstoppable.offline;

import com.example.unstoppable.service.CampaignSheet;

import java.util.List;
import java.util.UUID;

/**
 * The subset of a campaign sheet the offline page needs. Keeping this separate
 * from CampaignSheet gives the cached JSON a stable shape.
 */
public record OfflineSheet(
        UUID id,
        String partyName,
        String status,
        boolean canEdit,
        int finalScore,
        int availableXp,
        List<OfflineFloor> floors) {

    public record OfflineFloor(
            int floorNumber,
            int floorScore,
            int defeats,
            int bossQuestXp,
            boolean completed,
            String notes,
            int attemptCount,
            int achievementCount) {
    }

    public static OfflineSheet from(CampaignSheet sheet) {
        List<OfflineFloor> floors = sheet.floors().stream()
                .map(floor -> new OfflineFloor(floor.floorNumber(), floor.floorScore(),
                        floor.defeats(), floor.bossQuestXp(), floor.completed(),
                        floor.notes(), floor.attempts().size(),
                        floor.achievements().size()))
                .toList();
        return new OfflineSheet(sheet.id(), sheet.partyName(), sheet.status().name(),
                sheet.canEdit(), sheet.totals().finalScore(),
                sheet.totals().availableXp(), floors);
    }
}
