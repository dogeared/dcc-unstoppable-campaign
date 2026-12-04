package com.example.unstoppable.ui.component;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.domain.CampaignStatus;
import com.example.unstoppable.domain.PlayerMode;
import com.example.unstoppable.service.CampaignSheet;
import com.example.unstoppable.service.CurrentUser;
import com.example.unstoppable.service.InviteService;
import com.example.unstoppable.ui.Ui;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.NativeDetails;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;

import java.util.List;

/**
 * The read-only campaign sheet itself. Shared by the authenticated sheet route
 * and by public invite links, which render it outside the app shell.
 */
public class CampaignSheetContent extends Div {

    private static final String[] FLOOR_ORDINALS =
            {"1st", "2nd", "3rd", "4th", "5th", "6th", "7th", "8th", "9th"};

    private static final int FLOORS_PER_GROUP = 3;

    private final CampaignSheet sheet;
    private final InviteService inviteService;
    private final CurrentUser currentUser;
    private final boolean shared;

    /**
     * @param shared true for an anonymous public link: no campaign list, share,
     *               or edit actions are offered.
     */
    public CampaignSheetContent(CampaignSheet sheet, InviteService inviteService,
            CurrentUser currentUser, boolean shared) {
        this.sheet = sheet;
        this.inviteService = inviteService;
        this.currentUser = currentUser;
        this.shared = shared;
        addClassName("sheet-content");
        add(header());
        add(scoreboard());
        add(section("Side A — campaign sheet", paper()));
        add(section("Achievements", achievements()));
        add(section("Purchases", purchases()));
        add(section("Attempt log", attempts()));
    }

    private Div header() {
        Div head = new Div();
        head.addClassName("page-head");

        Div copy = new Div();
        copy.addClassName("page-head-copy");
        Span eyebrow = new Span(shared ? "Shared campaign sheet" : "Campaign sheet");
        eyebrow.addClassName("eyebrow");
        copy.add(eyebrow);
        copy.add(new H1(sheet.partyName()));
        Div badges = new Div();
        badges.addClassName("badge-row");
        badges.add(chip(sheet.difficulty().label(), "chip-accent"));
        badges.add(chip(sheet.status() == CampaignStatus.COMPLETED ? "Complete" : "In progress",
                "chip-quiet"));
        badges.add(chip(sheet.role().name().toLowerCase(), "chip-quiet"));
        copy.add(badges);
        head.add(copy);

        if (!shared) {
            Div actions = new Div();
            actions.addClassName("head-actions");
            Anchor back = new Anchor("campaigns", "All campaigns");
            back.addClassName("btn-ghost");
            actions.add(back);
            if (sheet.canEdit()) {
                Anchor edit = new Anchor("campaigns/" + sheet.id() + "/edit", "Edit sheet");
                edit.addClassName(sheet.role() == AccessRole.OWNER ? "btn-ghost" : "btn-primary");
                actions.add(edit);
            }
            if (sheet.role() == AccessRole.OWNER) {
                Button share = new Button("Share", event -> openShareDialog());
                share.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
                actions.add(share);
            }
            head.add(actions);
        }
        return head;
    }

    private void openShareDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Share this campaign");
        dialog.setWidth("min(760px, 96vw)");
        dialog.add(new SharePanel(inviteService, currentUser, sheet.id()));
        Button close = new Button("Close", event -> dialog.close());
        dialog.getFooter().add(close);
        dialog.open();
    }

    private Div scoreboard() {
        Div grid = new Div();
        grid.addClassName("stat-grid");
        grid.add(statCard("Available XP", Integer.toString(sheet.totals().availableXp()),
                "Spendable campaign XP", true));
        String scoreLabel = sheet.status() == CampaignStatus.COMPLETED
                ? "Final score" : "In-progress score";
        grid.add(statCard(scoreLabel, Integer.toString(sheet.totals().finalScore()),
                "Includes difficulty bonus", false));
        grid.add(statCard("Floor XP", Integer.toString(sheet.totals().floorScoreTotal()),
                "Earned across all floors", false));
        grid.add(statCard("Spent XP", Integer.toString(sheet.totals().spentXp()),
                "Permanent benefits", false));
        grid.add(statCard("Defeats", Integer.toString(sheet.totals().totalDefeats()),
                "−3 each on final score", false));
        return grid;
    }

    private Div statCard(String label, String value, String hint, boolean accent) {
        Div card = new Div();
        card.addClassName("stat-card");
        if (accent) {
            card.addClassName("stat-card-accent");
        }
        Span labelSpan = new Span(label);
        labelSpan.addClassName("stat-label");
        Span valueSpan = new Span(value);
        valueSpan.addClassName("stat-value");
        Span hintSpan = new Span(hint);
        hintSpan.addClassName("stat-hint");
        card.add(labelSpan, valueSpan, hintSpan);
        return card;
    }

    private Div section(String title, Div body) {
        Div section = new Div();
        section.addClassName("sheet-section");
        H2 heading = new H2(title);
        heading.addClassName("section-title");
        section.add(heading, body);
        return section;
    }

    private Div paper() {
        Div paper = new Div();
        paper.addClassName("paper");

        Div title = new Div();
        title.addClassName("paper-title");
        title.add(new Span("Campaign Sheet (Side A)"));
        paper.add(title);

        Div scroll = new Div();
        scroll.addClassName("paper-scroll");
        scroll.add(floorGrid());
        paper.add(scroll);
        paper.add(floorGroups());

        paper.add(partyStrip());

        Div players = new Div();
        players.addClassName("player-grid");
        if (sheet.playerMode() == PlayerMode.SOLO) {
            players.addClassName("player-grid-solo");
        }
        for (CampaignSheet.PlayerView player : sheet.players()) {
            players.add(playerPanel(player));
        }
        paper.add(players);
        return paper;
    }

    private Div floorGrid() {
        Div grid = new Div();
        grid.addClassName("floor-grid");

        Div head = new Div();
        head.addClassName("floor-row");
        head.addClassName("floor-head");
        head.add(cell("Floor", "floor-label"));
        for (String ordinal : FLOOR_ORDINALS) {
            head.add(cell(ordinal, "floor-cell"));
        }
        grid.add(head);

        Div scores = new Div();
        scores.addClassName("floor-row");
        scores.add(cell("Floor Score", "floor-label"));
        for (CampaignSheet.FloorView floor : sheet.floors()) {
            scores.add(cell(Integer.toString(floor.floorScore()), "floor-cell"));
        }
        grid.add(scores);

        Div defeats = new Div();
        defeats.addClassName("floor-row");
        defeats.add(cell("Defeats (−3 each)", "floor-label"));
        for (CampaignSheet.FloorView floor : sheet.floors()) {
            defeats.add(cell(Integer.toString(floor.defeats()), "floor-cell"));
        }
        grid.add(defeats);

        Div status = new Div();
        status.addClassName("floor-row");
        status.add(cell("Completed", "floor-label"));
        for (CampaignSheet.FloorView floor : sheet.floors()) {
            status.add(completedCell(floor));
        }
        grid.add(status);
        return grid;
    }

    /**
     * Narrow-screen version of the floor table. Floors are grouped so the row
     * labels repeat instead of scrolling off to the left, and each group is a
     * native disclosure so long sheets can be collapsed down.
     */
    private Div floorGroups() {
        Div groups = new Div();
        groups.addClassName("floor-groups");
        List<CampaignSheet.FloorView> floors = sheet.floors();
        int openGroup = preferredFloorGroup(floors);
        for (int start = 0, group = 0; start < floors.size();
                start += FLOORS_PER_GROUP, group++) {
            List<CampaignSheet.FloorView> chunk =
                    floors.subList(start, Math.min(start + FLOORS_PER_GROUP, floors.size()));
            groups.add(floorGroup(chunk, start, group == openGroup));
        }
        return groups;
    }

    /**
     * Opens the last group whose floor table shows data, matching the editor's
     * floor tab. Hidden notes or zero-XP achievements do not count, and before
     * anything is entered the first group is open instead.
     */
    private static int preferredFloorGroup(List<CampaignSheet.FloorView> floors) {
        int group = 0;
        for (int index = 0; index < floors.size(); index++) {
            if (floors.get(index).hasDisplayedData()) {
                group = index / FLOORS_PER_GROUP;
            }
        }
        return group;
    }

    private NativeDetails floorGroup(List<CampaignSheet.FloorView> floors, int startIndex,
            boolean open) {
        NativeDetails group = new NativeDetails();
        group.addClassName("floor-group");
        group.setSummaryText(floorGroupTitle(floors));
        group.setOpen(open);

        Div body = new Div();
        body.addClassName("floor-group-body");
        body.getStyle().set("--floor-count", Integer.toString(floors.size()));

        Div head = floorGroupRow("Floor", "floor-head");
        for (int i = 0; i < floors.size(); i++) {
            head.add(cell(FLOOR_ORDINALS[startIndex + i], "floor-cell"));
        }
        body.add(head);

        Div scores = floorGroupRow("Floor Score", null);
        for (CampaignSheet.FloorView floor : floors) {
            scores.add(cell(Integer.toString(floor.floorScore()), "floor-cell"));
        }
        body.add(scores);

        Div defeats = floorGroupRow("Defeats", null);
        for (CampaignSheet.FloorView floor : floors) {
            defeats.add(cell(Integer.toString(floor.defeats()), "floor-cell"));
        }
        body.add(defeats);

        Div status = floorGroupRow("Completed", null);
        for (CampaignSheet.FloorView floor : floors) {
            status.add(completedCell(floor));
        }
        body.add(status);

        group.setContent(body);
        return group;
    }

    private static String floorGroupTitle(List<CampaignSheet.FloorView> floors) {
        int first = floors.getFirst().floorNumber();
        int last = floors.getLast().floorNumber();
        return first == last ? "Floor " + first : "Floors " + first + " - " + last;
    }

    private Div floorGroupRow(String label, String extraClass) {
        Div row = new Div();
        row.addClassName("floor-group-row");
        if (extraClass != null) {
            row.addClassName(extraClass);
        }
        row.add(cell(label, "floor-label"));
        return row;
    }

    private Div completedCell(CampaignSheet.FloorView floor) {
        Div cell = cell("", "floor-cell");
        if (floor.completed()) {
            Span done = new Span("✓");
            done.addClassName("tick");
            cell.add(done);
        } else {
            cell.add(new Span("—"));
        }
        return cell;
    }

    private Div partyStrip() {
        Div strip = new Div();
        strip.addClassName("party-strip");
        strip.add(field("Party Name", sheet.partyName(), true));
        strip.add(field("Difficulty", sheet.difficulty().label(), false));
        strip.add(field("XP", Integer.toString(sheet.totals().availableXp()), true));
        return strip;
    }

    private Div playerPanel(CampaignSheet.PlayerView player) {
        Div panel = new Div();
        panel.addClassName("player-panel");

        Div head = new Div();
        head.addClassName("player-head");
        Span title = new Span(playerLabel(player)
                + (player.crawler() == null || player.crawler().isBlank()
                        ? "" : " — " + player.crawler()));
        head.add(title);
        panel.add(head);

        Div fields = new Div();
        fields.addClassName("field-grid");
        fields.add(field("Crawler", player.crawler(), false));
        fields.add(field("Race", player.race(), false));
        fields.add(field("Class", player.crawlerClass(), false));
        fields.add(field("Starting Health", Integer.toString(player.startingHealth()), false));
        fields.add(field("Starting Mana", Integer.toString(player.startingMana()), false));
        fields.add(field("Starting Gold", Integer.toString(player.startingGold()), false));
        fields.add(field("Signature Card (level 1)", player.signatureLevel1(), false));
        fields.add(field("Signature Card (level 2)", player.signatureLevel2(), false));
        panel.add(fields);

        Div deckHead = new Div();
        deckHead.addClassName("deck-title");
        deckHead.add(new Span("Deck list"), new Span("· record changes after each session"));
        panel.add(deckHead);
        panel.add(deck(player));
        return panel;
    }

    private String playerLabel(CampaignSheet.PlayerView player) {
        return sheet.playerMode() == PlayerMode.SOLO
                ? "Player" : "Player " + player.seat();
    }

    private Div deck(CampaignSheet.PlayerView player) {
        Div table = new Div();
        table.addClassName("deck-table");

        Div header = new Div();
        header.addClassName("deck-row");
        header.addClassName("deck-head");
        header.add(cell("#", "deck-pos"));
        header.add(cell("Base", "deck-base"));
        header.add(cell("Card / upgrade", "deck-name"));
        header.add(cell("State", "deck-flags"));
        table.add(header);

        for (CampaignSheet.DeckSlotView slot : player.deck()) {
            Div row = new Div();
            row.addClassName("deck-row");
            if (slot.eliminated()) {
                row.addClassName("deck-eliminated");
            }
            row.add(cell(Integer.toString(slot.position()), "deck-pos"));
            row.add(cell(slot.baseCard(), "deck-base"));
            Div name = new Div();
            name.addClassName("deck-name");
            if (slot.cardName() != null && !slot.cardName().isBlank()
                    && !slot.cardName().equals(slot.baseCard())) {
                name.add(new Span(slot.cardName()));
            }
            if (slot.upgradeName() != null && !slot.upgradeName().isBlank()) {
                Span upgrade = new Span("↑ " + slot.upgradeName());
                upgrade.addClassName("deck-upgrade");
                name.add(upgrade);
            }
            if (name.getChildren().findAny().isEmpty()) {
                name.add(new Span("—"));
            }
            row.add(name);

            Div flags = new Div();
            flags.addClassName("deck-flags");
            if (slot.eliminated()) {
                flags.add(chip("eliminated", "chip-danger"));
            }
            if (slot.mastered()) {
                flags.add(chip("mastered", "chip-quiet"));
            }
            if (slot.extraStartingHand()) {
                flags.add(chip("+ starting hand", "chip-accent"));
            }
            if (flags.getChildren().findAny().isEmpty()) {
                flags.add(new Span("—"));
            }
            row.add(flags);
            table.add(row);
        }
        return table;
    }

    private Div achievements() {
        Div wrap = new Div();
        wrap.addClassName("list-stack");
        boolean any = false;
        for (CampaignSheet.FloorView floor : sheet.floors()) {
            if (floor.achievements().isEmpty()) {
                continue;
            }
            any = true;
            Div card = new Div();
            card.addClassName("list-card");
            Div head = new Div();
            head.addClassName("list-head");
            head.add(new H3("Floor " + floor.floorNumber()));
            head.add(new Span(achievementXp(floor) + " XP recorded"));
            card.add(head);
            for (CampaignSheet.AchievementView achievement : floor.achievements()) {
                Div row = new Div();
                row.addClassName("list-row");
                row.add(new Span(achievement.name()));
                row.add(new Span(Ui.signed(achievement.xp()) + " XP"));
                row.add(new Span(Ui.date(achievement.completedAt())));
                card.add(row);
            }
            wrap.add(card);
        }
        if (!any) {
            wrap.add(new Paragraph("No achievements recorded yet."));
        }
        return wrap;
    }

    private static int achievementXp(CampaignSheet.FloorView floor) {
        return floor.achievements().stream()
                .mapToInt(CampaignSheet.AchievementView::xp).sum();
    }

    private Div purchases() {
        Div wrap = new Div();
        wrap.addClassName("list-stack");
        if (sheet.purchases().isEmpty()) {
            wrap.add(new Paragraph("No permanent benefits purchased yet."));
            return wrap;
        }
        Div table = new Div();
        table.addClassName("data-table");
        Div header = new Div();
        header.addClassName("data-row");
        header.addClassName("data-head");
        boolean showPlayer = sheet.playerMode() != PlayerMode.SOLO;
        if (showPlayer) {
            header.add(cell("Player", "data-cell"));
        }
        header.add(cell("Benefit", "data-cell data-wide"));
        header.add(cell("Cost", "data-cell"));
        header.add(cell("Target", "data-cell"));
        header.add(cell("When", "data-cell"));
        table.add(header);
        for (CampaignSheet.PurchaseView purchase : sheet.purchases()) {
            Div row = new Div();
            row.addClassName("data-row");
            if (showPlayer) {
                row.add(cell("P" + purchase.seat()
                        + (purchase.crawler() == null ? "" : " · " + purchase.crawler()),
                        "data-cell"));
            }
            String benefit = purchase.benefit().label();
            if (purchase.xValue() != null) {
                benefit += " (X = " + purchase.xValue() + ")";
            }
            row.add(cell(benefit, "data-cell data-wide"));
            row.add(cell(Integer.toString(purchase.cost()), "data-cell"));
            String target = Ui.blank(purchase.targetCard());
            if (purchase.upgradeName() != null && !purchase.upgradeName().isBlank()) {
                target += " ↑ " + purchase.upgradeName();
            }
            row.add(cell(target, "data-cell"));
            row.add(cell(Ui.date(purchase.purchasedAt()), "data-cell"));
            table.add(row);
        }
        wrap.add(table);
        return wrap;
    }

    private Div attempts() {
        Div wrap = new Div();
        wrap.addClassName("list-stack");
        boolean any = false;
        for (CampaignSheet.FloorView floor : sheet.floors()) {
            if (floor.attempts().isEmpty()) {
                continue;
            }
            any = true;
            Div card = new Div();
            card.addClassName("list-card");
            Div head = new Div();
            head.addClassName("list-head");
            head.add(new H3("Floor " + floor.floorNumber()));
            head.add(new Span(floor.attempts().size() + " attempt"
                    + (floor.attempts().size() == 1 ? "" : "s")
                    + " · " + floor.defeats() + " defeat"
                    + (floor.defeats() == 1 ? "" : "s")));
            card.add(head);
            for (CampaignSheet.AttemptView attempt : floor.attempts()) {
                Div row = new Div();
                row.addClassName("list-row");
                Span result = chip(attempt.successful() ? "cleared" : "defeat",
                        attempt.successful() ? "chip-accent" : "chip-danger");
                row.add(new Span(Ui.date(attempt.playedAt())));
                row.add(result);
                row.add(new Span(Ui.blank(attempt.notes())));
                card.add(row);
            }
            wrap.add(card);
        }
        if (!any) {
            wrap.add(new Paragraph("No sessions logged yet. Add attempts from the editor."));
        }
        return wrap;
    }

    private static Div cell(String text, String className) {
        Div cell = new Div();
        cell.addClassNames(className.split("\\s+"));
        if (!text.isEmpty()) {
            cell.add(new Span(text));
        }
        return cell;
    }

    private static Span chip(String text, String className) {
        Span chip = new Span(text);
        chip.addClassName("chip");
        chip.addClassName(className);
        return chip;
    }

    private static Div field(String label, String value, boolean accent) {
        Div field = new Div();
        field.addClassName("sheet-field");
        if (accent) {
            field.addClassName("sheet-field-accent");
        }
        Span labelSpan = new Span(label);
        labelSpan.addClassName("sheet-field-label");
        Span valueSpan = new Span(Ui.blank(value));
        valueSpan.addClassName("sheet-field-value");
        field.add(labelSpan, valueSpan);
        return field;
    }
}
