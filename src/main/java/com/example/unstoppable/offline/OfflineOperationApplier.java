package com.example.unstoppable.offline;

import com.example.unstoppable.domain.OfflineOperationRecord;
import com.example.unstoppable.repository.OfflineOperationRepository;
import com.example.unstoppable.service.CampaignService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Applies one queued operation in its own transaction. One bad operation must
 * not roll back the edits that were already accepted in the same sync.
 */
@Service
public class OfflineOperationApplier {

    private final CampaignService campaignService;
    private final OfflineOperationRepository operations;

    public OfflineOperationApplier(CampaignService campaignService,
            OfflineOperationRepository operations) {
        this.campaignService = campaignService;
        this.operations = operations;
    }

    @Transactional
    public OfflineSyncResult apply(UUID campaignId, String subject, OfflineOperation operation) {
        if (operation.id() == null) {
            throw new IllegalArgumentException("Offline operation id is required");
        }
        if (operations.existsById(operation.id())) {
            return OfflineSyncResult.duplicate(operation.id());
        }
        if (operation.type() == null) {
            throw new IllegalArgumentException("Offline operation type is required");
        }

        switch (operation.type()) {
            case FLOOR_UPDATE -> applyFloor(campaignId, subject, operation);
            case ATTEMPT_ADD -> applyAttempt(campaignId, subject, operation);
            case ACHIEVEMENT_ADD -> applyAchievement(campaignId, subject, operation);
        }

        operations.save(new OfflineOperationRecord(operation.id(), campaignId, subject,
                operation.type().name(), Instant.now()));
        return OfflineSyncResult.applied(operation.id());
    }

    private void applyFloor(UUID campaignId, String subject, OfflineOperation operation) {
        requireFloor(operation);
        if (operation.bossQuestXp() == null) {
            throw new IllegalArgumentException("Boss and quest XP is required");
        }
        campaignService.updateFloor(campaignId, subject, operation.floorNumber(),
                operation.bossQuestXp(), operation.notes());
    }

    private void applyAttempt(UUID campaignId, String subject, OfflineOperation operation) {
        requireFloor(operation);
        if (operation.successful() == null) {
            throw new IllegalArgumentException("Attempt result is required");
        }
        campaignService.addAttempt(campaignId, subject, operation.floorNumber(),
                operation.playedAt(), operation.successful(), operation.notes());
    }

    private void applyAchievement(UUID campaignId, String subject, OfflineOperation operation) {
        requireFloor(operation);
        if (operation.achievementName() == null || operation.achievementName().isBlank()) {
            throw new IllegalArgumentException("Achievement name is required");
        }
        if (operation.xp() == null) {
            throw new IllegalArgumentException("Achievement XP is required");
        }
        campaignService.addAchievement(campaignId, subject, operation.floorNumber(),
                operation.achievementName(), operation.xp(), operation.completedAt());
    }

    private static void requireFloor(OfflineOperation operation) {
        if (operation.floorNumber() == null) {
            throw new IllegalArgumentException("Floor number is required");
        }
    }
}
