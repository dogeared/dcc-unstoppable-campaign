package com.example.unstoppable.preview;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.service.CampaignService;
import com.example.unstoppable.service.CampaignSheet;
import com.example.unstoppable.service.InviteService;
import com.example.unstoppable.ui.UiFixtures;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CampaignSheetPreviewServiceTest {

    private final InviteService invites = mock(InviteService.class);
    private final CampaignService campaigns = mock(CampaignService.class);
    private final CampaignSheetPreviewService service = new CampaignSheetPreviewService(
            invites, campaigns, new CampaignSheetPreviewRenderer(),
            Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC));

    @Test
    void rendersPublicLinks() {
        CampaignSheet sheet = UiFixtures.richSheet(AccessRole.VIEWER);
        when(invites.preview("token")).thenReturn(Optional.of(
                new InviteService.InviteTarget(UiFixtures.CAMPAIGN_ID, AccessRole.VIEWER, true)));
        when(campaigns.loadPublic(UiFixtures.CAMPAIGN_ID)).thenReturn(sheet);

        CampaignSheetPreviewService.RenderedPreview preview = service
                .preview("token", "https://example.test/join/token").orElseThrow();

        assertThat(preview.png()).startsWith((byte) 0x89, (byte) 0x50, (byte) 0x4e,
                (byte) 0x47);
        assertThat(preview.width()).isEqualTo(1200);
        assertThat(preview.etag()).startsWith("\"").endsWith("\"");
    }

    @Test
    void cachesRenderedImagesForTheSameUrl() {
        when(invites.preview("token")).thenReturn(Optional.of(
                new InviteService.InviteTarget(UiFixtures.CAMPAIGN_ID, AccessRole.VIEWER, true)));
        when(campaigns.loadPublic(UiFixtures.CAMPAIGN_ID))
                .thenReturn(UiFixtures.richSheet(AccessRole.VIEWER));

        var first = service.preview("token", "https://example.test/join/token").orElseThrow();
        var second = service.preview("token", "https://example.test/join/token").orElseThrow();

        assertThat(second.etag()).isEqualTo(first.etag());
        verify(campaigns).loadPublic(UiFixtures.CAMPAIGN_ID);
    }

    @Test
    void refusesPrivateLinks() {
        when(invites.preview("token")).thenReturn(Optional.of(
                new InviteService.InviteTarget(UiFixtures.CAMPAIGN_ID, AccessRole.VIEWER, false)));

        assertThat(service.preview("token", "https://example.test/join/token")).isEmpty();
        assertThat(service.meta("token")).isEmpty();
        verify(campaigns, never()).loadPublic(UiFixtures.CAMPAIGN_ID);
    }

    @Test
    void refusesUnknownAndExpiredLinks() {
        when(invites.preview("token")).thenReturn(Optional.empty());

        assertThat(service.preview("token", "https://example.test/join/token")).isEmpty();
        assertThat(service.meta("token")).isEmpty();
        verify(campaigns, never()).loadPublic(UiFixtures.CAMPAIGN_ID);
    }

    @Test
    void describesThePublicSheet() {
        when(invites.preview("token")).thenReturn(Optional.of(
                new InviteService.InviteTarget(UiFixtures.CAMPAIGN_ID, AccessRole.VIEWER, true)));
        when(campaigns.loadPublic(UiFixtures.CAMPAIGN_ID))
                .thenReturn(UiFixtures.richSheet(AccessRole.VIEWER));

        CampaignSheetPreviewService.Meta meta = service.meta("token").orElseThrow();

        assertThat(meta.title()).isEqualTo("The Brave · Unstoppable campaign sheet");
        assertThat(meta.description())
                .contains("Final score")
                .contains("floors cleared")
                .contains("XP available");
    }
}
