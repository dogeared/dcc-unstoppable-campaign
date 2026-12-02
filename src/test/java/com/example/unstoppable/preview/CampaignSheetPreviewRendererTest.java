package com.example.unstoppable.preview;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.domain.Difficulty;
import com.example.unstoppable.domain.PlayerMode;
import com.example.unstoppable.domain.CampaignStatus;
import com.example.unstoppable.service.CampaignSheet;
import com.example.unstoppable.service.CampaignTotals;
import com.example.unstoppable.ui.UiFixtures;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.List;

import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class CampaignSheetPreviewRendererTest {

    private final CampaignSheetPreviewRenderer renderer = new CampaignSheetPreviewRenderer();

    @Test
    void rendersAFullSheetAsPng() throws Exception {
        CampaignSheetPreviewRenderer.Rendered rendered = renderer.render(
                UiFixtures.richSheet(AccessRole.VIEWER), "https://example.test/join/token");

        assertThat(rendered.png()).startsWith((byte) 0x89, (byte) 0x50, (byte) 0x4e,
                (byte) 0x47);
        assertThat(rendered.width()).isEqualTo(CampaignSheetPreviewRenderer.WIDTH);

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(rendered.png()));
        assertThat(image).isNotNull();
        assertThat(image.getWidth()).isEqualTo(CampaignSheetPreviewRenderer.WIDTH);
        assertThat(image.getHeight()).isEqualTo(rendered.height());
        assertThat(rendered.height()).isGreaterThanOrEqualTo(630);
    }

    @Test
    void handlesASheetWithNoFloors() {
        CampaignSheet sheet = new CampaignSheet(UiFixtures.CAMPAIGN_ID, "No floors",
                Difficulty.NORMAL, PlayerMode.SOLO, CampaignStatus.ACTIVE,
                AccessRole.VIEWER, List.of(), List.of(), List.of(),
                CampaignTotals.of(0, 0, 0, Difficulty.NORMAL));

        assertThatCode(() -> renderer.render(sheet, "https://example.test/join/token"))
                .doesNotThrowAnyException();
    }

    @Test
    void handlesASoloSheetWithEmptyDeck() {
        CampaignSheet sheet = UiFixtures.soloSheet(AccessRole.VIEWER);

        assertThatCode(() -> renderer.render(sheet, "https://example.test/join/token"))
                .doesNotThrowAnyException();
    }
}
