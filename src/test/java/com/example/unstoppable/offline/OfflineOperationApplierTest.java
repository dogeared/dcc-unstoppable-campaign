package com.example.unstoppable.offline;

import com.example.unstoppable.domain.OfflineOperationRecord;
import com.example.unstoppable.repository.OfflineOperationRepository;
import com.example.unstoppable.service.CampaignService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OfflineOperationApplierTest {

    @Mock private CampaignService campaignService;
    @Mock private OfflineOperationRepository operations;

    private OfflineOperationApplier applier;
    private UUID campaignId;

    @BeforeEach
    void setUp() {
        applier = new OfflineOperationApplier(campaignService, operations);
        campaignId = UUID.randomUUID();
    }

    @Test
    void appliesAFloorUpdateAndRecordsIt() {
        UUID operationId = UUID.randomUUID();
        OfflineOperation operation = new OfflineOperation(operationId,
                OfflineOperationType.FLOOR_UPDATE, 2, 15, "boss down",
                null, null, null, null, null);

        OfflineSyncResult result = applier.apply(campaignId, "owner", operation);

        assertThat(result.status()).isEqualTo(OfflineSyncResult.Status.APPLIED);
        assertThat(result.id()).isEqualTo(operationId);
        verify(campaignService).updateFloor(campaignId, "owner", 2, 15, "boss down");
        ArgumentCaptor<OfflineOperationRecord> saved =
                ArgumentCaptor.forClass(OfflineOperationRecord.class);
        verify(operations).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(operationId);
        assertThat(saved.getValue().getOperationType()).isEqualTo("FLOOR_UPDATE");
        assertThat(saved.getValue().getSubject()).isEqualTo("owner");
        assertThat(saved.getValue().getCampaignId()).isEqualTo(campaignId);
    }

    @Test
    void appliesAnAttempt() {
        UUID operationId = UUID.randomUUID();
        LocalDate playedAt = LocalDate.of(2026, 3, 4);
        OfflineOperation operation = new OfflineOperation(operationId,
                OfflineOperationType.ATTEMPT_ADD, 4, null, "lost badly",
                playedAt, false, null, null, null);

        OfflineSyncResult result = applier.apply(campaignId, "owner", operation);

        assertThat(result.status()).isEqualTo(OfflineSyncResult.Status.APPLIED);
        verify(campaignService).addAttempt(campaignId, "owner", 4, playedAt, false,
                "lost badly");
        verify(operations).save(any(OfflineOperationRecord.class));
    }

    @Test
    void appliesAnAchievement() {
        UUID operationId = UUID.randomUUID();
        LocalDate completedAt = LocalDate.of(2026, 3, 5);
        OfflineOperation operation = new OfflineOperation(operationId,
                OfflineOperationType.ACHIEVEMENT_ADD, 4, null, null,
                null, null, "Big hit", 25, completedAt);

        OfflineSyncResult result = applier.apply(campaignId, "owner", operation);

        assertThat(result.status()).isEqualTo(OfflineSyncResult.Status.APPLIED);
        verify(campaignService).addAchievement(campaignId, "owner", 4, "Big hit", 25,
                completedAt);
    }

    @Test
    void reportsADuplicateWithoutApplyingItAgain() {
        UUID operationId = UUID.randomUUID();
        OfflineOperation operation = new OfflineOperation(operationId,
                OfflineOperationType.FLOOR_UPDATE, 1, 5, null,
                null, null, null, null, null);
        when(operations.existsById(operationId)).thenReturn(true);

        OfflineSyncResult result = applier.apply(campaignId, "owner", operation);

        assertThat(result.status()).isEqualTo(OfflineSyncResult.Status.DUPLICATE);
        verify(campaignService, never()).updateFloor(any(), any(), anyInt(),
                anyInt(), any());
        verify(operations, never()).save(any());
    }

    @Test
    void requiresAnOperationId() {
        OfflineOperation operation = new OfflineOperation(null,
                OfflineOperationType.FLOOR_UPDATE, 1, 5, null,
                null, null, null, null, null);

        assertThatThrownBy(() -> applier.apply(campaignId, "owner", operation))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("operation id");
    }

    @Test
    void requiresAnOperationType() {
        OfflineOperation operation = new OfflineOperation(UUID.randomUUID(),
                null, 1, 5, null, null, null, null, null, null);

        assertThatThrownBy(() -> applier.apply(campaignId, "owner", operation))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("operation type");
    }

    @Test
    void validatesFloorUpdates() {
        OfflineOperation missingFloor = new OfflineOperation(UUID.randomUUID(),
                OfflineOperationType.FLOOR_UPDATE, null, 5, null,
                null, null, null, null, null);
        OfflineOperation missingXp = new OfflineOperation(UUID.randomUUID(),
                OfflineOperationType.FLOOR_UPDATE, 1, null, null,
                null, null, null, null, null);

        assertThatThrownBy(() -> applier.apply(campaignId, "owner", missingFloor))
                .hasMessageContaining("Floor number");
        assertThatThrownBy(() -> applier.apply(campaignId, "owner", missingXp))
                .hasMessageContaining("Boss and quest XP");
        verify(operations, never()).save(any());
    }

    @Test
    void validatesAttempts() {
        OfflineOperation missingResult = new OfflineOperation(UUID.randomUUID(),
                OfflineOperationType.ATTEMPT_ADD, 1, null, null,
                LocalDate.now(), null, null, null, null);

        assertThatThrownBy(() -> applier.apply(campaignId, "owner", missingResult))
                .hasMessageContaining("Attempt result");
    }

    @Test
    void validatesAchievements() {
        OfflineOperation missingName = new OfflineOperation(UUID.randomUUID(),
                OfflineOperationType.ACHIEVEMENT_ADD, 1, null, null,
                null, null, " ", 5, LocalDate.now());
        OfflineOperation missingXp = new OfflineOperation(UUID.randomUUID(),
                OfflineOperationType.ACHIEVEMENT_ADD, 1, null, null,
                null, null, "Big hit", null, LocalDate.now());

        assertThatThrownBy(() -> applier.apply(campaignId, "owner", missingName))
                .hasMessageContaining("Achievement name");
        assertThatThrownBy(() -> applier.apply(campaignId, "owner", missingXp))
                .hasMessageContaining("Achievement XP");
    }
}
