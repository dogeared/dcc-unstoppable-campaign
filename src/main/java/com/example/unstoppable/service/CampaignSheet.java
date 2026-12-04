package com.example.unstoppable.service;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.domain.Benefit;
import com.example.unstoppable.domain.CampaignStatus;
import com.example.unstoppable.domain.CharacterPreset;
import com.example.unstoppable.domain.Difficulty;
import com.example.unstoppable.domain.PlayerMode;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Fully materialised read model for the sheet and editor. UI code never touches
 * lazy JPA associations.
 */
public record CampaignSheet(
        UUID id,
        String partyName,
        Difficulty difficulty,
        PlayerMode playerMode,
        CampaignStatus status,
        AccessRole role,
        List<PlayerView> players,
        List<FloorView> floors,
        List<PurchaseView> purchases,
        CampaignTotals totals) {

    public boolean canEdit() {
        return role.canEdit();
    }

    public record PlayerView(
            UUID id,
            int seat,
            String crawler,
            String race,
            String crawlerClass,
            int startingHealth,
            int startingMana,
            int startingGold,
            String signatureLevel1,
            String signatureLevel2,
            CharacterPreset characterPreset,
            List<DeckSlotView> deck) {
    }

    public record DeckSlotView(
            UUID id,
            int position,
            String baseCard,
            String cardName,
            boolean eliminated,
            String upgradeName,
            boolean extraStartingHand,
            boolean mastered,
            String notes) {
    }

    public record FloorView(
            int floorNumber,
            int floorScore,
            int defeats,
            int bossQuestXp,
            boolean completed,
            LocalDate completedAt,
            String notes,
            List<AttemptView> attempts,
            List<AchievementView> achievements) {

        /** True when the floor has anything a player has entered or logged. */
        public boolean hasData() {
            return completed
                    || bossQuestXp > 0
                    || floorScore > 0
                    || (notes != null && !notes.isBlank())
                    || (attempts != null && !attempts.isEmpty())
                    || (achievements != null && !achievements.isEmpty());
        }

        /**
         * True when the floor table itself shows something: a score, defeats,
         * or a cleared mark. Notes and zero-XP achievements are real data, but
         * they are not visible in the sheet's floor groups.
         */
        public boolean hasDisplayedData() {
            return completed || floorScore != 0 || defeats > 0;
        }
    }

    public record AttemptView(
            UUID id,
            LocalDate playedAt,
            boolean successful,
            String notes) {
    }

    public record AchievementView(
            UUID id,
            int floorNumber,
            String name,
            int xp,
            LocalDate completedAt) {
    }

    public record PurchaseView(
            UUID id,
            UUID participantId,
            int seat,
            String crawler,
            Benefit benefit,
            int cost,
            Integer xValue,
            String targetCard,
            String upgradeName,
            String notes,
            Instant purchasedAt) {
    }
}
