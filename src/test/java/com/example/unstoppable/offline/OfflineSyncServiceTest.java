package com.example.unstoppable.offline;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.domain.CampaignStatus;
import com.example.unstoppable.domain.Difficulty;
import com.example.unstoppable.domain.PlayerMode;
import com.example.unstoppable.service.CampaignService;
import com.example.unstoppable.service.CampaignSheet;
import com.example.unstoppable.service.CampaignTotals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OfflineSyncServiceTest {

    @Mock private CampaignService campaignService;
    @Mock private OfflineOperationApplier applier;

    private OfflineSyncService service;
    private UUID campaignId;

    @BeforeEach
    void setUp() {
        service = new OfflineSyncService(campaignService, applier);
        campaignId = UUID.randomUUID();
        when(campaignService.load(campaignId, "owner")).thenReturn(sheet(campaignId));
    }

    @Test
    void keepsGoingWhenOneOperationFails() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        OfflineOperation first = new OfflineOperation(firstId,
                OfflineOperationType.FLOOR_UPDATE, 1, 5, null,
                null, null, null, null, null);
        OfflineOperation second = new OfflineOperation(secondId,
                OfflineOperationType.ATTEMPT_ADD, 1, null, null,
                null, true, null, null, null);
        when(applier.apply(campaignId, "owner", first))
                .thenReturn(OfflineSyncResult.applied(firstId));
        when(applier.apply(campaignId, "owner", second))
                .thenThrow(new IllegalArgumentException("That floor is locked"));

        OfflineSyncResponse response = service.sync(campaignId, "owner",
                java.util.Arrays.asList(first, second, null));

        assertThat(response.results()).containsExactly(
                new OfflineSyncResult(firstId, OfflineSyncResult.Status.APPLIED, null),
                new OfflineSyncResult(secondId, OfflineSyncResult.Status.FAILED,
                        "That floor is locked"),
                new OfflineSyncResult(null, OfflineSyncResult.Status.FAILED,
                        "Offline operation is empty"));
        assertThat(response.sheet().partyName()).isEqualTo("The Brave");
    }

    @Test
    void usesAGenericMessageWhenTheFailureHasNone() {
        UUID id = UUID.randomUUID();
        OfflineOperation operation = new OfflineOperation(id,
                OfflineOperationType.FLOOR_UPDATE, 1, 5, null,
                null, null, null, null, null);
        when(applier.apply(campaignId, "owner", operation))
                .thenThrow(new IllegalStateException());

        OfflineSyncResponse response = service.sync(campaignId, "owner",
                List.of(operation));

        assertThat(response.results().getFirst().message())
                .isEqualTo("That change could not be saved");
    }

    @Test
    void treatsAMissingQueueAsAnEmptySync() {
        OfflineSyncResponse response = service.sync(campaignId, "owner", null);

        assertThat(response.results()).isEmpty();
        verify(campaignService).load(campaignId, "owner");
    }

    @Test
    void sheetLoadsTheCurrentReadModel() {
        OfflineSheet sheet = service.sheet(campaignId, "owner");

        assertThat(sheet.id()).isEqualTo(campaignId);
        assertThat(sheet.canEdit()).isTrue();
    }

    private static CampaignSheet sheet(UUID id) {
        return new CampaignSheet(id, "The Brave", Difficulty.NORMAL,
                PlayerMode.COOP, CampaignStatus.ACTIVE, AccessRole.OWNER,
                List.of(), List.of(), List.of(),
                CampaignTotals.of(40, 1, 9, Difficulty.NORMAL));
    }
}
