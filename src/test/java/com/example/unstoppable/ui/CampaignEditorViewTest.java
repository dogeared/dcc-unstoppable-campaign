package com.example.unstoppable.ui;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.domain.CharacterPreset;
import com.example.unstoppable.domain.PlayerMode;
import com.example.unstoppable.service.CampaignNotFoundException;
import com.example.unstoppable.service.CampaignService;
import com.example.unstoppable.service.CurrentUser;
import com.example.unstoppable.service.InviteService;
import com.example.unstoppable.service.InviteView;
import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.accordion.Accordion;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = UiTestConfig.class)
@ViewPackages(classes = CampaignEditorView.class)
class CampaignEditorViewTest extends SpringBrowserlessTest {

    @Autowired private CampaignService campaignService;
    @Autowired private InviteService inviteService;
    @Autowired private CurrentUser currentUser;

    @BeforeEach
    void setUp() {
        reset(campaignService, inviteService, currentUser);
        lenient().when(currentUser.id()).thenReturn("owner");
        lenient().when(inviteService.list(any(), any())).thenReturn(List.of());
    }

    private void openEditor(CampaignSheetFixture fixture) {
        when(campaignService.load(any(), any())).thenReturn(fixture.sheet());
        navigate(CampaignEditorView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));
    }

    private record CampaignSheetFixture(com.example.unstoppable.service.CampaignSheet sheet) {
    }

    private Button button(String text) {
        return find(Button.class).all().stream()
                .filter(button -> text.equals(button.getText()))
                .findFirst().orElseThrow();
    }

    private List<Button> buttons(String text) {
        return find(Button.class).all().stream()
                .filter(button -> text.equals(button.getText()))
                .toList();
    }

    private Grid gridWithHeader(String header) {
        return find(Grid.class).all().stream()
                .filter(grid -> header.equals(((Grid.Column<?>) grid.getColumns()
                        .getFirst()).getHeaderText()))
                .findFirst().orElseThrow();
    }

    @Test
    void editorRendersEveryTabAndGridRowActions() {
        when(inviteService.list(any(), any()))
                .thenReturn(List.of(UiFixtures.invite(true), UiFixtures.invite(false)));
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        assertEquals("The Brave", find(H1.class).first().getText());
        TabSheet tabs = find(TabSheet.class).first();
        assertEquals(7, tabs.getTabCount());

        test(tabs).select("Deck lists");
        Grid decks = gridWithHeader("#");
        Component deckActions = test(decks).renderCellComponent(0, 4);
        assertTrue(deckActions instanceof Button);
        test((Button) deckActions).click();
        assertTrue(find(Dialog.class).all().stream()
                .anyMatch(dialog -> dialog.getHeaderTitle() != null
                        && dialog.getHeaderTitle().contains("Deck slot")));

        test(find(TabSheet.class).first()).select("Achievements");
        Grid achievements = gridWithHeader("Floor");
        Component achievementActions = test(achievements).renderCellComponent(0, 4);
        List<Button> achievementButtons = find(Button.class, achievementActions).all();
        test(achievementButtons.get(0)).click();
        assertTrue(find(Dialog.class).all().stream()
                .anyMatch(dialog -> "Edit achievement".equals(dialog.getHeaderTitle())));

        test(find(TabSheet.class).first()).select("Purchases");
        Grid purchases = gridWithHeader("Player");
        Component purchaseActions = test(purchases).renderCellComponent(0, 4);
        test((Button) purchaseActions).click();
        Dialog confirm = find(Dialog.class).all().stream()
                .filter(dialog -> "Delete this purchase?".equals(dialog.getHeaderTitle()))
                .findFirst().orElseThrow();
        Button delete = find(Button.class, confirm).all().stream()
                .filter(button -> "Delete".equals(button.getText()))
                .findFirst().orElseThrow();
        test(delete).click();
        verify(campaignService).deletePurchase(eq(UiFixtures.CAMPAIGN_ID), eq("owner"),
                any());

        test(find(TabSheet.class).first()).select("Share");
        Grid invites = gridWithHeader("Role");
        Component inviteActions = test(invites).renderCellComponent(0, 5);
        Button revokeButtonInCell = find(Button.class, inviteActions).all().stream()
                .filter(button -> "Revoke".equals(button.getText()))
                .findFirst().orElseThrow();
        test(revokeButtonInCell).click();
        Dialog revoke = find(Dialog.class).all().stream()
                .filter(dialog -> "Revoke this link?".equals(dialog.getHeaderTitle()))
                .findFirst().orElseThrow();
        Button revokeButton = find(Button.class, revoke).all().stream()
                .filter(button -> "Delete".equals(button.getText()))
                .findFirst().orElseThrow();
        test(revokeButton).click();
        verify(inviteService).revoke(eq(UiFixtures.CAMPAIGN_ID), eq("owner"), any());
    }

    @Test
    void editorSavesPartyPlayersAndFloors() {
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        TabSheet tabs = find(TabSheet.class).first();
        test(tabs).select("Party");
        test(button("Save party")).click();
        verify(campaignService).updateParty(eq(UiFixtures.CAMPAIGN_ID), eq("owner"),
                eq("The Brave"), any(), eq(PlayerMode.COOP));

        test(find(TabSheet.class).first()).select("Players");
        TextField crawler = find(TextField.class).all().stream()
                .filter(field -> "Carl".equals(field.getValue()))
                .findFirst().orElseThrow();
        crawler.setValue("Carl the Crawler");
        test(buttons("Save player").getFirst()).click();
        verify(campaignService).updatePlayer(eq(UiFixtures.CAMPAIGN_ID), eq("owner"),
                eq(1), eq("Carl the Crawler"), eq("Human"), eq("Crawler"),
                eq(20), eq(10), eq(5), eq("Signature A"), eq("Signature B"));

        test(find(TabSheet.class).first()).select("Floors");
        IntegerField bossXp = find(IntegerField.class).all().stream()
                .filter(field -> "Boss & quest XP".equals(field.getLabel()))
                .findFirst().orElseThrow();
        bossXp.setValue(30);
        test(buttons("Save floor").getFirst()).click();
        verify(campaignService).updateFloor(eq(UiFixtures.CAMPAIGN_ID), eq("owner"),
                eq(1), eq(30), any());
    }

    @Test
    void savingAClearedNumberFieldNamesTheEmptyField() {
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Players");
        integerField("Starting gold").clear();
        test(buttons("Save player").getFirst()).click();
        verify(campaignService, never()).updatePlayer(any(), any(), anyInt(), any(),
                any(), any(), anyInt(), anyInt(), anyInt(), any(), any());
        assertTrue(notificationShown("Starting gold is required"));

        test(find(TabSheet.class).first()).select("Floors");
        integerField("Boss & quest XP").clear();
        test(buttons("Save floor").getFirst()).click();
        verify(campaignService, never()).updateFloor(any(), any(), anyInt(), anyInt(),
                any());
        assertTrue(notificationShown("Boss & quest XP is required"));
    }

    private IntegerField integerField(String label) {
        return find(IntegerField.class).all().stream()
                .filter(field -> label.equals(field.getLabel()))
                .findFirst().orElseThrow();
    }

    private boolean notificationShown(String text) {
        return find(Notification.class).all().stream()
                .anyMatch(notification -> text.equals(test(notification).getText()));
    }

    @Test
    void floorsTabOpensHighestFloorWithData() {
        openEditor(new CampaignSheetFixture(
                UiFixtures.richSheetWithThirdFloor(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Floors");

        Accordion accordion = find(Accordion.class).first();
        assertEquals(2, accordion.getOpenedIndex().orElse(-1),
                "floor 3 has data, so it should be the one expanded");
    }

    @Test
    void savingFloorKeepsThatFloorOpenAndShowsSavedChip() {
        openEditor(new CampaignSheetFixture(
                UiFixtures.richSheetWithThirdFloor(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Floors");
        assertEquals(2, find(Accordion.class).first().getOpenedIndex().orElse(-1));

        test(buttons("Save floor").get(2)).click();

        assertEquals(2, find(Accordion.class).first().getOpenedIndex().orElse(-1),
                "saving floor 3 should keep floor 3 expanded");
        assertTrue(find(Span.class).all().stream()
                .anyMatch(span -> "saved".equals(span.getText())),
                "the saved floor should show a saved chip");
    }

    @Test
    void editorAppliesCharacterPresetFromDropdownImmediately() {
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.richSheet(AccessRole.OWNER, CharacterPreset.DONUT));

        TabSheet tabs = find(TabSheet.class).first();
        test(tabs).select("Players");
        Select<CharacterPreset> preset = find(Select.class).all().stream()
                .filter(combo -> "Starting character".equals(combo.getLabel()))
                .findFirst()
                .map(combo -> (Select<CharacterPreset>) combo)
                .orElseThrow();

        preset.setValue(CharacterPreset.DONUT);

        verify(campaignService).applyCharacterPreset(eq(UiFixtures.CAMPAIGN_ID),
                eq("owner"), eq(1), eq(CharacterPreset.DONUT));

        Select<CharacterPreset> reloadedPreset = find(Select.class).all().stream()
                .filter(combo -> "Starting character".equals(combo.getLabel()))
                .findFirst()
                .map(combo -> (Select<CharacterPreset>) combo)
                .orElseThrow();
        TextField crawler = find(TextField.class).all().stream()
                .filter(field -> "Crawler".equals(field.getLabel()))
                .findFirst().orElseThrow();
        assertEquals(CharacterPreset.DONUT, reloadedPreset.getValue());
        assertEquals("Donut", crawler.getValue());
        assertTrue(crawler.isReadOnly());
    }

    @Test
    void editorLoadsStoredCharacterPresetWithReadOnlyCrawler() {
        openEditor(new CampaignSheetFixture(
                UiFixtures.richSheet(AccessRole.OWNER, CharacterPreset.DONUT)));

        TabSheet tabs = find(TabSheet.class).first();
        test(tabs).select("Players");
        Select<CharacterPreset> preset = find(Select.class).all().stream()
                .filter(combo -> "Starting character".equals(combo.getLabel()))
                .findFirst()
                .map(combo -> (Select<CharacterPreset>) combo)
                .orElseThrow();
        TextField crawler = find(TextField.class).all().stream()
                .filter(field -> "Crawler".equals(field.getLabel()))
                .findFirst().orElseThrow();

        assertEquals(CharacterPreset.DONUT, preset.getValue());
        assertEquals("Donut", crawler.getValue());
        assertTrue(crawler.isReadOnly());

        test(buttons("Save player").getFirst()).click();
        verify(campaignService, never()).applyCharacterPreset(any(), any(), anyInt(), any());
    }

    @Test
    void editorClearingCharacterPresetUnlocksCrawlerAndClearsCards() {
        openEditor(new CampaignSheetFixture(
                UiFixtures.richSheet(AccessRole.OWNER, CharacterPreset.CARL)));
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.emptySheet(AccessRole.OWNER));

        TabSheet tabs = find(TabSheet.class).first();
        test(tabs).select("Players");
        Select<CharacterPreset> preset = find(Select.class).all().stream()
                .filter(combo -> "Starting character".equals(combo.getLabel()))
                .findFirst()
                .map(combo -> (Select<CharacterPreset>) combo)
                .orElseThrow();

        preset.setValue(null);

        verify(campaignService).clearCharacterPreset(eq(UiFixtures.CAMPAIGN_ID),
                eq("owner"), eq(1));

        Select<CharacterPreset> reloadedPreset = find(Select.class).all().stream()
                .filter(combo -> "Starting character".equals(combo.getLabel()))
                .findFirst()
                .map(combo -> (Select<CharacterPreset>) combo)
                .orElseThrow();
        TextField crawler = find(TextField.class).all().stream()
                .filter(field -> "Crawler".equals(field.getLabel()))
                .findFirst().orElseThrow();
        assertEquals(null, reloadedPreset.getValue());
        assertEquals("", crawler.getValue());
        assertFalse(crawler.isReadOnly());
    }

    @Test
    void soloEditorUsesPlayerTabLabel() {
        openEditor(new CampaignSheetFixture(UiFixtures.soloSheet(AccessRole.OWNER)));

        TabSheet tabs = find(TabSheet.class).first();
        assertEquals("Player", tabs.getTabAt(1).getLabel());
        assertTrue(find(H2.class).all().stream()
                .noneMatch(heading -> "Player 2".equals(heading.getText())));

        test(tabs).select("Deck lists");
        assertTrue(find(H2.class).all().stream()
                .anyMatch(heading -> "Player — Carl".equals(heading.getText())));

        test(find(TabSheet.class).first()).select("Purchases");
        Grid purchases = find(Grid.class).all().stream()
                .filter(grid -> grid.getColumns().stream()
                        .anyMatch(column -> "Benefit".equals(
                                ((Grid.Column<?>) column).getHeaderText())))
                .findFirst().orElseThrow();
        assertTrue(purchases.getColumns().stream()
                .noneMatch(column -> "Player".equals(
                        ((Grid.Column<?>) column).getHeaderText())));
    }

    @Test
    void switchingCoopToSoloWarnsBeforeDeletingPlayerTwo() {
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        TabSheet tabs = find(TabSheet.class).first();
        test(tabs).select("Party");
        @SuppressWarnings("unchecked")
        RadioButtonGroup<PlayerMode> playerMode =
                (RadioButtonGroup<PlayerMode>) find(RadioButtonGroup.class).first();
        playerMode.setValue(PlayerMode.SOLO);
        test(button("Save party")).click();

        verify(campaignService, never()).updateParty(any(), any(), any(), any(), any());
        Dialog dialog = find(Dialog.class).all().stream()
                .filter(open -> "Switch to solo?".equals(open.getHeaderTitle()))
                .findFirst().orElseThrow();
        Button switchToSolo = find(Button.class, dialog).all().stream()
                .filter(candidate -> "Switch to solo".equals(candidate.getText()))
                .findFirst().orElseThrow();
        test(switchToSolo).click();

        verify(campaignService).updateParty(eq(UiFixtures.CAMPAIGN_ID), eq("owner"),
                eq("The Brave"), any(), eq(PlayerMode.SOLO));
    }

    @Test
    void editorTogglesCampaignStatus() {
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        TabSheet tabs = find(TabSheet.class).first();
        test(tabs).select("Party");
        test(button("Mark complete")).click();
        verify(campaignService).completeCampaign(UiFixtures.CAMPAIGN_ID, "owner");

        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.completedSheet(AccessRole.OWNER));
        navigate(CampaignEditorView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));
        test(find(TabSheet.class).first()).select("Party");
        test(button("Reopen campaign")).click();
        verify(campaignService).reopenCampaign(UiFixtures.CAMPAIGN_ID, "owner");
    }

    @Test
    void editorCreatesAndShowsAnInviteLink() {
        AtomicInteger reloads = new AtomicInteger();
        when(campaignService.load(any(), any())).thenAnswer(invocation -> {
            reloads.incrementAndGet();
            return UiFixtures.richSheet(AccessRole.OWNER);
        });
        when(inviteService.create(any(), any(), any(), anyBoolean(), anyInt()))
                .thenReturn(new InviteService.CreatedInvite("token-1",
                        UiFixtures.invite(true)));

        navigate(CampaignEditorView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));
        test(find(TabSheet.class).first()).select("Share");
        test(button("Create invite link")).click();

        verify(inviteService).create(eq(UiFixtures.CAMPAIGN_ID), eq("owner"),
                eq(AccessRole.VIEWER), eq(false), anyInt());
        Dialog link = find(Dialog.class).all().stream()
                .filter(dialog -> "Invite link ready".equals(dialog.getHeaderTitle()))
                .findFirst().orElseThrow();
        TextField url = find(TextField.class, link).first();
        assertTrue(url.getValue().endsWith("/join/token-1"));

        Button copy = find(Button.class, link).all().stream()
                .filter(button -> "Copy link".equals(button.getText()))
                .findFirst().orElseThrow();
        test(copy).click();
        Button close = find(Button.class, link).all().stream()
                .filter(button -> "Close".equals(button.getText()))
                .findFirst().orElseThrow();
        test(close).click();
        assertFalse(test(link).isOpen());
    }

    @Test
    void shareTabDefaultsToViewerRole() {
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Share");
        Select<?> role = find(Select.class).all().stream()
                .filter(combo -> "Role".equals(combo.getLabel()))
                .findFirst().orElseThrow();

        assertEquals(AccessRole.VIEWER, role.getValue());
    }

    @Test
    void shareTabDefaultsToPrivateViewerLinks() {
        when(inviteService.list(any(), any())).thenReturn(List.of());
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Share");
        Select<?> role = find(Select.class).all().stream()
                .filter(combo -> "Role".equals(combo.getLabel()))
                .findFirst().orElseThrow();
        Checkbox publicLink = find(Checkbox.class).all().stream()
                .filter(box -> "Public link".equals(box.getLabel()))
                .findFirst().orElseThrow();

        assertEquals(AccessRole.VIEWER, role.getValue());
        assertFalse(publicLink.getValue());
        assertTrue(publicLink.isEnabled());
    }

    @Test
    void choosingTheEditorRoleClearsAndLocksPublicVisibility() {
        when(inviteService.list(any(), any())).thenReturn(List.of());
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Share");
        Select<AccessRole> role = find(Select.class).all().stream()
                .filter(combo -> "Role".equals(combo.getLabel()))
                .findFirst().map(combo -> (Select<AccessRole>) combo)
                .orElseThrow();
        Checkbox publicLink = find(Checkbox.class).all().stream()
                .filter(box -> "Public link".equals(box.getLabel()))
                .findFirst().orElseThrow();

        publicLink.setValue(true);
        role.setValue(AccessRole.EDITOR);

        assertFalse(publicLink.isEnabled());
        assertFalse(publicLink.getValue());

        role.setValue(AccessRole.VIEWER);
        assertTrue(publicLink.isEnabled());
    }

    @Test
    void shareGridShowsVisibilityAndEditsAnExistingLink() {
        InviteView invite = UiFixtures.invite(true);
        when(inviteService.list(any(), any())).thenReturn(List.of(invite));
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Share");
        Grid invites = gridWithHeader("Role");
        Component visibility = test(invites).renderCellComponent(0, 1);
        assertEquals("private", ((com.vaadin.flow.component.html.Span) visibility).getText());

        Component inviteActions = test(invites).renderCellComponent(0, 5);
        Button edit = find(Button.class, inviteActions).all().stream()
                .filter(button -> "Edit".equals(button.getText()))
                .findFirst().orElseThrow();
        test(edit).click();

        Dialog dialog = find(Dialog.class).all().stream()
                .filter(open -> "Edit invite link".equals(open.getHeaderTitle()))
                .findFirst().orElseThrow();
        Select<AccessRole> role = find(Select.class, dialog).first();
        assertEquals(AccessRole.EDITOR, role.getValue());

        role.setValue(AccessRole.VIEWER);
        Checkbox publicLink = find(Checkbox.class, dialog).first();
        publicLink.setValue(true);
        Button save = find(Button.class, dialog).all().stream()
                .filter(button -> "Save".equals(button.getText()))
                .findFirst().orElseThrow();
        test(save).click();

        verify(inviteService).update(eq(UiFixtures.CAMPAIGN_ID), eq("owner"),
                eq(invite.id()), eq(AccessRole.VIEWER), eq(true));
    }

    @Test
    void shareGridLabelsExpiredAndRevokedLinksSeparately() {
        InviteView usable = UiFixtures.invite(true);
        InviteView expired = UiFixtures.invite(false);
        InviteView revoked = UiFixtures.revokedInvite();
        when(inviteService.list(any(), any())).thenReturn(List.of(usable, expired, revoked));
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Share");
        Grid invites = gridWithHeader("Role");
        Span usableStatus = (Span) test(invites).renderCellComponent(0, 4);
        Span expiredStatus = (Span) test(invites).renderCellComponent(1, 4);
        Span revokedStatus = (Span) test(invites).renderCellComponent(2, 4);

        assertEquals("usable", usableStatus.getText());
        assertTrue(usableStatus.getClassNames().contains("chip-accent"));
        assertEquals("expired", expiredStatus.getText());
        assertTrue(expiredStatus.getClassNames().contains("chip-warn"));
        assertEquals("revoked", revokedStatus.getText());
        assertTrue(revokedStatus.getClassNames().contains("chip-danger"));
    }

    @Test
    void shareGridCopiesAUsableLinkAgain() {
        InviteView invite = UiFixtures.invite(true);
        when(inviteService.list(any(), any())).thenReturn(List.of(invite));
        when(inviteService.recoverToken(eq(UiFixtures.CAMPAIGN_ID), eq("owner"),
                eq(invite.id()))).thenReturn("recovered-token");
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Share");
        Grid invites = gridWithHeader("Role");
        Component actions = test(invites).renderCellComponent(0, 5);
        Button copy = find(Button.class, actions).all().stream()
                .filter(button -> "Copy link".equals(button.getText()))
                .findFirst().orElseThrow();
        assertTrue(copy.isEnabled());
        test(copy).click();

        verify(inviteService).recoverToken(UiFixtures.CAMPAIGN_ID, "owner", invite.id());
        Dialog dialog = find(Dialog.class).all().stream()
                .filter(open -> "Invite link ready".equals(open.getHeaderTitle()))
                .findFirst().orElseThrow();
        TextField url = find(TextField.class, dialog).first();
        assertTrue(url.getValue().endsWith("/join/recovered-token"));
    }

    @Test
    void shareGridCannotCopyLegacyLinks() {
        InviteView legacy = UiFixtures.legacyInvite();
        when(inviteService.list(any(), any())).thenReturn(List.of(legacy));
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Share");
        Grid invites = gridWithHeader("Role");
        Component actions = test(invites).renderCellComponent(0, 5);
        Button copy = find(Button.class, actions).all().stream()
                .filter(button -> "Copy link".equals(button.getText()))
                .findFirst().orElseThrow();
        assertFalse(copy.isEnabled());
    }

    @Test
    void shareGridOffersCopyImageForPublicLinks() {
        InviteView invite = UiFixtures.publicInvite(true);
        when(inviteService.list(any(), any())).thenReturn(List.of(invite));
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Share");
        Grid invites = gridWithHeader("Role");
        Component actions = test(invites).renderCellComponent(0, 5);

        List<String> labels = find(Button.class, actions).all().stream()
                .map(Button::getText).toList();
        assertTrue(labels.contains("Copy link"), "Expected a Copy link action, got " + labels);
        assertTrue(labels.contains("Copy image"), "Expected a Copy image action, got " + labels);
    }

    @Test
    void shareGridHidesCopyImageForPrivateLinks() {
        InviteView invite = UiFixtures.invite(true);
        when(inviteService.list(any(), any())).thenReturn(List.of(invite));
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));

        test(find(TabSheet.class).first()).select("Share");
        Grid invites = gridWithHeader("Role");
        Component actions = test(invites).renderCellComponent(0, 5);

        assertTrue(find(Button.class, actions).all().stream()
                .noneMatch(button -> "Copy image".equals(button.getText())));
    }

    @Test
    void editorShowsThePreviewImageUrlForANewPublicLink() {
        when(inviteService.create(any(), any(), any(), anyBoolean(), anyInt()))
                .thenReturn(new InviteService.CreatedInvite("public-token",
                        UiFixtures.publicInvite(true)));

        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.OWNER)));
        test(find(TabSheet.class).first()).select("Share");
        Checkbox publicLink = find(Checkbox.class).all().stream()
                .filter(box -> "Public link".equals(box.getLabel()))
                .findFirst().orElseThrow();
        publicLink.setValue(true);
        test(button("Create invite link")).click();

        Dialog link = find(Dialog.class).all().stream()
                .filter(dialog -> "Invite link ready".equals(dialog.getHeaderTitle()))
                .findFirst().orElseThrow();
        List<TextField> fields = find(TextField.class, link).all();

        assertEquals(2, fields.size(), "Expected link and image URL fields");
        assertTrue(fields.get(0).getValue().endsWith("/join/public-token"));
        assertTrue(fields.get(1).getValue().endsWith("/join/public-token/preview.png"),
                "Preview URL was " + fields.get(1).getValue());
        assertTrue(find(Button.class, link).all().stream()
                .anyMatch(button -> "Copy image".equals(button.getText())));
    }

    @Test
    void editorRejectsViewers() {
        openEditor(new CampaignSheetFixture(UiFixtures.richSheet(AccessRole.VIEWER)));

        assertEquals("You can view this campaign but not edit it.",
                find(H1.class).first().getText());
        assertTrue(find(TabSheet.class).all().isEmpty());
    }

    @Test
    void editorHandlesMalformedAndMissingCampaigns() {
        navigate(CampaignEditorView.class, Map.of("campaignId", "nope"));
        assertEquals("This sheet is not available.", find(H1.class).first().getText());

        org.mockito.Mockito.doThrow(new CampaignNotFoundException(UUID.randomUUID()))
                .when(campaignService).load(any(), any());
        navigate(CampaignEditorView.class,
                Map.of("campaignId", UUID.randomUUID().toString()));
        assertEquals("This sheet is not available.", find(H1.class).first().getText());

        org.mockito.Mockito.doThrow(new IllegalStateException("boom"))
                .when(campaignService).load(any(), any());
        navigate(CampaignEditorView.class,
                Map.of("campaignId", UUID.randomUUID().toString()));
        assertEquals("This sheet could not be displayed.", find(H1.class).first().getText());
    }
}
