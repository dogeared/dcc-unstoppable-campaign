package com.example.unstoppable.offline;

import com.example.unstoppable.service.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.web.csrf.CsrfToken;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OfflineSyncControllerTest {

    @Mock private OfflineSyncService service;
    @Mock private CurrentUser currentUser;

    private OfflineSyncController controller;
    private UUID campaignId;

    @BeforeEach
    void setUp() {
        controller = new OfflineSyncController(service, currentUser);
        campaignId = UUID.randomUUID();
        lenient().when(currentUser.id()).thenReturn("owner");
    }

    @Test
    void handsOutTheCsrfTokenToTheOfflinePage() {
        CsrfToken token = org.mockito.Mockito.mock(CsrfToken.class);
        when(token.getToken()).thenReturn("token-123");

        assertThat(controller.csrf(token)).containsEntry("token", "token-123");
    }

    @Test
    void loadsTheSheetForTheSignedInSubject() {
        OfflineSheet sheet = new OfflineSheet(campaignId, "The Brave", "ACTIVE",
                true, 10, 4, List.of());
        when(service.sheet(campaignId, "owner")).thenReturn(sheet);

        assertThat(controller.sheet(campaignId)).isSameAs(sheet);
    }

    @Test
    void syncsTheQueuedOperations() {
        OfflineOperation operation = new OfflineOperation(UUID.randomUUID(),
                OfflineOperationType.FLOOR_UPDATE, 1, 5, null,
                null, null, null, null, null);
        OfflineSyncResponse response = new OfflineSyncResponse(List.of(), null);
        when(service.sync(campaignId, "owner", List.of(operation)))
                .thenReturn(response);

        assertThat(controller.sync(new OfflineSyncRequest(campaignId,
                List.of(operation)))).isSameAs(response);
    }

    @Test
    void treatsMissingOperationsAsAnEmptyQueue() {
        controller.sync(new OfflineSyncRequest(campaignId, null));

        verify(service).sync(campaignId, "owner", List.of());
    }

    @Test
    void requiresACampaign() {
        assertThatThrownBy(() -> controller.sync(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("campaign");
        assertThatThrownBy(() -> controller.sync(new OfflineSyncRequest(null,
                List.of())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("campaign");
    }
}
