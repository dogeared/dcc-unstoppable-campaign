package com.example.unstoppable.offline;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.domain.CampaignStatus;
import com.example.unstoppable.domain.Difficulty;
import com.example.unstoppable.domain.PlayerMode;
import com.example.unstoppable.service.CampaignSheet;
import com.example.unstoppable.service.CampaignTotals;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OfflineSheetTest {

    @Test
    void mapsTheSheetAndCountsAttemptsAndAchievements() {
        UUID id = UUID.randomUUID();
        CampaignSheet.FloorView floor = new CampaignSheet.FloorView(
                3, 42, 2, 17, true, LocalDate.of(2026, 2, 1), "boss down",
                List.of(new CampaignSheet.AttemptView(
                                UUID.randomUUID(), LocalDate.of(2026, 2, 1), true, null)),
                List.of(new CampaignSheet.AchievementView(
                        UUID.randomUUID(), 3, "Big hit", 25, LocalDate.of(2026, 2, 1))));
        CampaignSheet sheet = new CampaignSheet(id, "The Brave", Difficulty.HARD,
                PlayerMode.COOP, CampaignStatus.ACTIVE, AccessRole.EDITOR,
                List.of(), List.of(floor), List.of(),
                CampaignTotals.of(60, 2, 10, Difficulty.HARD));

        OfflineSheet offline = OfflineSheet.from(sheet);

        assertThat(offline.id()).isEqualTo(id);
        assertThat(offline.partyName()).isEqualTo("The Brave");
        assertThat(offline.status()).isEqualTo("ACTIVE");
        assertThat(offline.canEdit()).isTrue();
        assertThat(offline.finalScore()).isEqualTo(60 - 6 + Difficulty.HARD.scoreBonus());
        assertThat(offline.availableXp()).isEqualTo(50);
        assertThat(offline.floors()).containsExactly(new OfflineSheet.OfflineFloor(
                3, 42, 2, 17, true, "boss down", 1, 1));
    }

    @Test
    void viewersCannotEditTheOfflineSheet() {
        CampaignSheet sheet = new CampaignSheet(UUID.randomUUID(), "The Brave",
                Difficulty.NORMAL, PlayerMode.SOLO, CampaignStatus.ACTIVE,
                AccessRole.VIEWER, List.of(), List.of(), List.of(),
                CampaignTotals.of(0, 0, 0, Difficulty.NORMAL));

        assertThat(OfflineSheet.from(sheet).canEdit()).isFalse();
    }
}
