package com.example.unstoppable.ui;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.domain.Benefit;
import com.example.unstoppable.domain.CampaignStatus;
import com.example.unstoppable.domain.CharacterPreset;
import com.example.unstoppable.domain.Difficulty;
import com.example.unstoppable.domain.InviteStatus;
import com.example.unstoppable.domain.PlayerMode;
import com.example.unstoppable.service.CampaignSheet;
import com.example.unstoppable.service.CampaignSummary;
import com.example.unstoppable.service.CampaignTotals;
import com.example.unstoppable.service.InviteView;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Read-model fixtures shared by the browserless Vaadin view tests.
 */
public final class UiFixtures {

    public static final UUID CAMPAIGN_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private UiFixtures() {
    }

    public static CampaignTotals totals() {
        return CampaignTotals.of(40, 1, 9, Difficulty.NORMAL);
    }

    public static CampaignSheet richSheet(AccessRole role) {
        return richSheet(role, null);
    }

    public static CampaignSheet richSheet(AccessRole role, CharacterPreset preset) {
        CampaignSheet.DeckSlotView strike = new CampaignSheet.DeckSlotView(
                UUID.randomUUID(), 1, "Strike", "Strike +1", true, "Sharpened",
                true, true, "crossed out");
        CampaignSheet.DeckSlotView rest = new CampaignSheet.DeckSlotView(
                UUID.randomUUID(), 2, "Rest", null, false, null, false, false, null);
        CampaignSheet.DeckSlotView mastered = new CampaignSheet.DeckSlotView(
                UUID.randomUUID(), 3, "Character Card A", "Character Card A",
                false, null, false, true, null);

        CampaignSheet.PlayerView player1 = new CampaignSheet.PlayerView(
                UUID.randomUUID(), 1, preset == null ? "Carl" : preset.label(),
                "Human", "Crawler", 20, 10, 5,
                "Signature A", "Signature B", preset,
                List.of(strike, rest, mastered));
        CampaignSheet.PlayerView player2 = new CampaignSheet.PlayerView(
                UUID.randomUUID(), 2, " ", "", "", 15, 5, 0, null, null, null,
                List.of());

        CampaignSheet.AttemptView win = new CampaignSheet.AttemptView(
                UUID.randomUUID(), LocalDate.of(2026, 1, 2), true, "cleared it");
        CampaignSheet.AttemptView loss = new CampaignSheet.AttemptView(
                UUID.randomUUID(), LocalDate.of(2026, 1, 1), false, null);
        CampaignSheet.AchievementView achievement = new CampaignSheet.AchievementView(
                UUID.randomUUID(), 1, "First blood", 10, LocalDate.of(2026, 1, 2));

        CampaignSheet.FloorView floor1 = new CampaignSheet.FloorView(
                1, 25, 1, 15, true, LocalDate.of(2026, 1, 2), "boss down",
                List.of(win, loss), List.of(achievement));
        CampaignSheet.FloorView floor2 = new CampaignSheet.FloorView(
                2, 0, 0, 0, false, null, null, List.of(), List.of());

        CampaignSheet.PurchaseView purchase = new CampaignSheet.PurchaseView(
                UUID.randomUUID(), player1.id(), 1, "Carl", Benefit.KEEP_STRIKE_UPGRADE,
                5, 4, "Strike", "Sharpened", "kept", Instant.parse("2026-01-03T12:00:00Z"));
        CampaignSheet.PurchaseView second = new CampaignSheet.PurchaseView(
                UUID.randomUUID(), player2.id(), 2, null, Benefit.ELIMINATE_STARTING,
                5, null, null, null, null, null);

        return new CampaignSheet(CAMPAIGN_ID, "The Brave", Difficulty.NORMAL,
                PlayerMode.COOP, CampaignStatus.ACTIVE, role, List.of(player1, player2),
                List.of(floor1, floor2), List.of(purchase, second), totals());
    }

    /** Floor 1 has data, floor 2 is empty, and floor 3 has data. */
    public static CampaignSheet richSheetWithThirdFloor(AccessRole role) {
        CampaignSheet rich = richSheet(role);
        CampaignSheet.FloorView third = new CampaignSheet.FloorView(
                3, 18, 0, 8, false, null, "scouted the stairs",
                List.of(), List.of());
        return new CampaignSheet(rich.id(), rich.partyName(), rich.difficulty(),
                rich.playerMode(), rich.status(), role, rich.players(),
                List.of(rich.floors().get(0), rich.floors().get(1), third),
                rich.purchases(), rich.totals());
    }

    public static CampaignSheet richSheetWithSevenFloors(AccessRole role) {
        CampaignSheet rich = richSheet(role);
        List<CampaignSheet.FloorView> floors = new java.util.ArrayList<>(rich.floors());
        while (floors.size() < 7) {
            int number = floors.size() + 1;
            floors.add(new CampaignSheet.FloorView(
                    number, number == 5 ? 9 : 0, 0, 0, false, null, null,
                    List.of(), List.of()));
        }
        return new CampaignSheet(rich.id(), rich.partyName(), rich.difficulty(),
                rich.playerMode(), rich.status(), role, rich.players(),
                List.copyOf(floors), rich.purchases(), rich.totals());
    }

    public static CampaignSheet richSheetWithSevenFloorsHiddenData(AccessRole role) {
        CampaignSheet rich = richSheetWithSevenFloors(role);
        List<CampaignSheet.FloorView> floors = new java.util.ArrayList<>(rich.floors());
        CampaignSheet.AchievementView zeroXp = new CampaignSheet.AchievementView(
                UUID.randomUUID(), 5, "Zero XP note", 0, LocalDate.of(2026, 1, 4));
        floors.set(4, new CampaignSheet.FloorView(
                5, 0, 0, 0, false, null, "scouted the fifth floor",
                List.of(), List.of(zeroXp)));
        return new CampaignSheet(rich.id(), rich.partyName(), rich.difficulty(),
                rich.playerMode(), rich.status(), role, rich.players(),
                List.copyOf(floors), rich.purchases(), rich.totals());
    }

    public static CampaignSheet blankSheetWithNineFloors(AccessRole role) {
        CampaignSheet empty = emptySheet(role);
        List<CampaignSheet.FloorView> floors = java.util.stream.IntStream.rangeClosed(1, 9)
                .mapToObj(number -> new CampaignSheet.FloorView(
                        number, 0, 0, 0, false, null, null, List.of(), List.of()))
                .toList();
        return new CampaignSheet(empty.id(), empty.partyName(), empty.difficulty(),
                empty.playerMode(), empty.status(), role, empty.players(),
                floors, empty.purchases(), empty.totals());
    }

    public static CampaignSheet completedSheet(AccessRole role) {
        CampaignSheet rich = richSheet(role);
        return new CampaignSheet(rich.id(), rich.partyName(), rich.difficulty(),
                rich.playerMode(), CampaignStatus.COMPLETED, role, rich.players(),
                rich.floors(), rich.purchases(), rich.totals());
    }

    public static CampaignSheet emptySheet(AccessRole role) {
        CampaignSheet.PlayerView player = new CampaignSheet.PlayerView(
                UUID.randomUUID(), 1, null, null, null, 0, 0, 0,
                null, null, null, List.of());
        CampaignSheet.FloorView floor = new CampaignSheet.FloorView(
                1, 0, 0, 0, false, null, null, List.of(), List.of());
        return new CampaignSheet(UUID.randomUUID(), "Empty", Difficulty.HARD,
                PlayerMode.COOP, CampaignStatus.ACTIVE, role, List.of(player),
                List.of(floor), List.of(), CampaignTotals.of(0, 0, 0, Difficulty.HARD));
    }

    public static CampaignSheet soloSheet(AccessRole role) {
        CampaignSheet rich = richSheet(role);
        return new CampaignSheet(rich.id(), rich.partyName(), rich.difficulty(),
                PlayerMode.SOLO, rich.status(), role, List.of(rich.players().getFirst()),
                rich.floors(), rich.purchases().stream()
                        .filter(purchase -> purchase.seat() == 1).toList(),
                rich.totals());
    }

    public static CampaignSummary summary(AccessRole role, CampaignStatus status) {
        return summary(role, status, PlayerMode.COOP);
    }

    public static CampaignSummary summary(AccessRole role, CampaignStatus status,
            PlayerMode playerMode) {
        return new CampaignSummary(UUID.randomUUID(), "Party " + role, Difficulty.NORMAL,
                playerMode, status, role, 3, 42, 17, Instant.now());
    }

    public static InviteView invite(boolean usable) {
        return invite(usable ? InviteStatus.USABLE : InviteStatus.EXPIRED, usable);
    }

    public static InviteView invite(InviteStatus status, boolean copyable) {
        Instant created = Instant.parse("2026-01-01T00:00:00Z");
        Instant expires = status == InviteStatus.EXPIRED
                ? Instant.parse("2026-01-15T00:00:00Z") : null;
        Instant revoked = status == InviteStatus.REVOKED
                ? Instant.parse("2026-01-10T00:00:00Z") : null;
        return new InviteView(UUID.randomUUID(), AccessRole.EDITOR, false,
                created, expires, revoked, status, copyable);
    }

    public static InviteView revokedInvite() {
        return invite(InviteStatus.REVOKED, false);
    }

    public static InviteView legacyInvite() {
        return invite(InviteStatus.USABLE, false);
    }

    public static InviteView publicInvite(boolean usable) {
        InviteView invite = invite(usable);
        return new InviteView(invite.id(), AccessRole.VIEWER, true, invite.createdAt(),
                invite.expiresAt(), invite.revokedAt(), invite.status(), invite.copyable());
    }
}
