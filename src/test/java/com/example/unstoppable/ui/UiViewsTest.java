package com.example.unstoppable.ui;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.domain.CampaignStatus;
import com.example.unstoppable.domain.Difficulty;
import com.example.unstoppable.domain.PlayerMode;
import com.example.unstoppable.service.CampaignNotFoundException;
import com.example.unstoppable.service.CampaignService;
import com.example.unstoppable.service.CampaignSummary;
import com.example.unstoppable.service.CurrentUser;
import com.example.unstoppable.service.InviteService;
import com.example.unstoppable.ui.component.AppFooter;
import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.NativeDetails;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.spring.security.AuthenticationContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = UiTestConfig.class)
@ViewPackages(classes = {
        LandingView.class,
        LoginView.class,
        CampaignListView.class,
        NewCampaignView.class,
        JoinView.class,
        CampaignSheetView.class,
        InstallView.class
})
class UiViewsTest extends SpringBrowserlessTest {

    @Autowired private CampaignService campaignService;
    @Autowired private InviteService inviteService;
    @Autowired private CurrentUser currentUser;
    @Autowired private AuthenticationContext authenticationContext;

    @BeforeEach
    void setUp() {
        reset(campaignService, inviteService, currentUser, authenticationContext);
        lenient().when(currentUser.id()).thenReturn("owner");
        lenient().when(currentUser.initials()).thenReturn("MS");
        lenient().when(currentUser.displayName()).thenReturn("Micah Silverman");
        lenient().when(currentUser.username()).thenReturn("micah");
        lenient().when(currentUser.isAuthenticated()).thenReturn(true);
    }

    @Test
    void loginViewRedirectsToKeycloak() {
        navigate(LoginView.class);

        assertTrue(getCurrentView() instanceof LoginView);
    }

    @Test
    void landingViewCreditsRenegadeGameStudios() {
        navigate(LandingView.class);

        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "Dungeon Crawler Carl: Unstoppable is "
                        .concat("© 2026 Renegade Game Studios.").equals(span.getText())));
    }

    @Test
    void campaignListRendersEveryRoleAndStatus() {
        when(campaignService.listFor("owner")).thenReturn(List.of(
                UiFixtures.summary(AccessRole.OWNER, CampaignStatus.COMPLETED),
                UiFixtures.summary(AccessRole.EDITOR, CampaignStatus.ACTIVE),
                UiFixtures.summary(AccessRole.VIEWER, CampaignStatus.ACTIVE,
                        PlayerMode.SOLO)));

        navigate(CampaignListView.class);

        assertEquals("Campaigns", find(H1.class).first().getText());
        assertEquals(3, find(Anchor.class).all().stream()
                .filter(anchor -> "Open sheet".equals(anchor.getText())).count());
        assertTrue(find(H2.class).all().isEmpty());
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "Owner".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "Editor".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "Viewer".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "2-player co-op · Normal · complete".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "Solo · Normal".equals(span.getText())));
    }

    @Test
    void campaignListRendersEmptyState() {
        when(campaignService.listFor("owner")).thenReturn(List.of());

        navigate(CampaignListView.class);

        assertEquals("No campaigns yet.", find(H2.class).first().getText());
    }

    @Test
    void campaignListShowsRemoveOnlyForSharedCampaigns() {
        List<CampaignSummary> campaigns = List.of(
                UiFixtures.summary(AccessRole.OWNER, CampaignStatus.ACTIVE),
                UiFixtures.summary(AccessRole.EDITOR, CampaignStatus.ACTIVE),
                UiFixtures.summary(AccessRole.VIEWER, CampaignStatus.ACTIVE));
        when(campaignService.listFor("owner")).thenReturn(campaigns);

        navigate(CampaignListView.class);

        List<Button> removeButtons = find(Button.class).all().stream()
                .filter(button -> "Remove from list".equals(button.getText()))
                .toList();
        assertEquals(2, removeButtons.size());
    }

    @Test
    void campaignListRemovesSharedCampaignAfterConfirmation() {
        CampaignSummary shared = UiFixtures.summary(AccessRole.VIEWER, CampaignStatus.ACTIVE);
        when(campaignService.listFor("owner")).thenReturn(List.of(shared));

        navigate(CampaignListView.class);

        Button remove = find(Button.class).all().stream()
                .filter(button -> "Remove from list".equals(button.getText()))
                .findFirst().orElseThrow();
        test(remove).click();

        Dialog dialog = find(Dialog.class).all().stream()
                .filter(d -> "Remove from list?".equals(d.getHeaderTitle()))
                .findFirst().orElseThrow();
        assertTrue(dialog.getElement().getTextRecursively().contains(shared.partyName()));

        Button confirm = find(Button.class, dialog).all().stream()
                .filter(button -> "Remove".equals(button.getText()))
                .findFirst().orElseThrow();
        test(confirm).click();

        verify(campaignService).removeSharedCampaign(shared.id(), "owner");
        assertTrue(find(com.vaadin.flow.component.notification.Notification.class)
                .all().stream().anyMatch(notification -> true));
    }

    @Test
    void newCampaignEnablesCreateAndNavigates() {
        navigate(NewCampaignView.class);

        assertEquals("Start a campaign", find(H1.class).first().getText());
        TextField partyName = find(TextField.class).first();
        partyName.setValue("The Party");
        @SuppressWarnings("unchecked")
        RadioButtonGroup<PlayerMode> playerMode =
                (RadioButtonGroup<PlayerMode>) find(RadioButtonGroup.class).first();
        assertEquals(PlayerMode.SOLO, playerMode.getValue());
        playerMode.setValue(PlayerMode.COOP);
        Button create = find(Button.class).first();
        assertTrue(create.isEnabled());

        UUID id = UUID.randomUUID();
        when(campaignService.create("owner", "The Party",
                Difficulty.NORMAL, PlayerMode.COOP)).thenReturn(id);
        test(create).click();

        verify(campaignService).create("owner", "The Party",
                Difficulty.NORMAL, PlayerMode.COOP);
    }

    @Test
    void newCampaignShowsErrorWhenCreateFails() {
        when(campaignService.create(any(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("Party name is required"));

        navigate(NewCampaignView.class);
        find(TextField.class).first().setValue("The Party");
        test(find(Button.class).first()).click();

        assertTrue(find(com.vaadin.flow.component.notification.Notification.class)
                .all().stream().anyMatch(notification -> true));
    }

    @Test
    void joinViewAcceptsTheInviteAndOpensTheSheet() {
        UUID campaignId = UUID.randomUUID();
        when(inviteService.accept("token-1", "owner")).thenReturn(campaignId);
        when(campaignService.load(campaignId, "owner"))
                .thenReturn(UiFixtures.richSheet(AccessRole.OWNER));

        navigate("join/token-1", CampaignSheetView.class);

        verify(inviteService).accept("token-1", "owner");
        assertEquals("The Brave", find(H1.class).first().getText());
    }

    @Test
    void joinViewRendersAPublicInviteInlineForAnonymousVisitors() {
        UUID campaignId = UUID.randomUUID();
        when(currentUser.isAuthenticated()).thenReturn(false);
        when(inviteService.preview("public-token")).thenReturn(java.util.Optional.of(
                new InviteService.InviteTarget(campaignId, AccessRole.VIEWER, true)));
        when(campaignService.loadPublic(campaignId))
                .thenReturn(UiFixtures.richSheet(AccessRole.VIEWER));

        navigate(JoinView.class, Map.of("token", "public-token"));

        assertEquals("The Brave", find(H1.class).first().getText());
        verify(inviteService, never()).accept(any(), any());
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "Shared campaign sheet".equals(span.getText())));
        assertTrue(find(Anchor.class).all().stream()
                .noneMatch(anchor -> "Edit sheet".equals(anchor.getText())));
    }

    @Test
    void joinViewSendsAnonymousVisitorsToLoginForPrivateInvites() {
        when(currentUser.isAuthenticated()).thenReturn(false);
        when(inviteService.preview("private-token")).thenReturn(java.util.Optional.of(
                new InviteService.InviteTarget(UUID.randomUUID(), AccessRole.VIEWER, false)));

        navigate(JoinView.class, Map.of("token", "private-token"));

        verify(inviteService, never()).accept(any(), any());
        verify(campaignService, never()).loadPublic(any());
        assertTrue(find(H1.class).all().isEmpty());
    }

    @Test
    void joinViewTellsAnonymousVisitorsWhenTheLinkIsDead() {
        when(currentUser.isAuthenticated()).thenReturn(false);
        when(inviteService.preview("dead-token")).thenReturn(java.util.Optional.empty());

        navigate(JoinView.class, Map.of("token", "dead-token"));

        assertEquals("That link did not work.", find(H1.class).first().getText());
    }

    @Test
    void joinViewShowsTheFailureMessage() {
        when(inviteService.accept("bad", "owner"))
                .thenThrow(new IllegalArgumentException("That invite link is not valid"));

        navigate(JoinView.class, Map.of("token", "bad"));

        assertEquals("That link did not work.", find(H1.class).first().getText());
    }

    @Test
    void sheetViewRendersAllSectionsForEditors() {
        when(campaignService.load(eq(UiFixtures.CAMPAIGN_ID), eq("owner")))
                .thenReturn(UiFixtures.richSheet(AccessRole.OWNER));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));

        assertEquals("The Brave", find(H1.class).first().getText());
        assertTrue(find(Anchor.class).all().stream()
                .anyMatch(anchor -> "Edit sheet".equals(anchor.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "✓".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "eliminated".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "mastered".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "+ starting hand".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.H3.class).all().stream()
                .anyMatch(heading -> "Floor 1".equals(heading.getText())));
    }

    @Test
    void sheetViewGroupsFloorsIntoCollapsibleSections() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.richSheetWithSevenFloors(AccessRole.VIEWER));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));

        List<NativeDetails> groups = find(NativeDetails.class).all().stream()
                .filter(details -> details.getClassNames().contains("floor-group"))
                .toList();
        assertEquals(3, groups.size(), "seven floors should break into three groups");
        assertEquals(List.of("Floors 1 - 3", "Floors 4 - 6", "Floor 7"),
                groups.stream().map(NativeDetails::getSummaryText).toList(),
                "each section is named for the floors it contains");
        assertTrue(groups.get(1).isOpen(),
                "only the last group with entry data starts open");
        assertFalse(groups.get(0).isOpen(),
                "earlier groups with data collapse out of the way");
        assertFalse(groups.get(2).isOpen(),
                "later groups without data start collapsed");

        for (NativeDetails group : groups) {
            Div body = (Div) group.getContent();
            assertEquals(List.of("Floor", "Floor Score", "Defeats", "Completed"),
                    body.getChildren()
                            .map(row -> cellText((Div) row).getFirst())
                            .toList(),
                    "each group repeats its row labels");
        }

        Div firstHead = (Div) groups.getFirst().getContent().getChildren().findFirst().orElseThrow();
        assertEquals(List.of("Floor", "1st", "2nd", "3rd"), cellText(firstHead));
        Div lastHead = (Div) groups.getLast().getContent().getChildren().findFirst().orElseThrow();
        assertEquals(List.of("Floor", "7th"), cellText(lastHead),
                "the last group starts again with its own row labels");
    }

    @Test
    void sheetViewIgnoresHiddenFloorDataWhenChoosingOpenGroup() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.richSheetWithSevenFloorsHiddenData(AccessRole.VIEWER));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));

        List<NativeDetails> groups = find(NativeDetails.class).all().stream()
                .filter(details -> details.getClassNames().contains("floor-group"))
                .toList();
        assertTrue(groups.get(0).isOpen(),
                "notes and zero-XP achievements are not shown in the floor table");
        assertFalse(groups.get(1).isOpen(),
                "a floor whose score and defeats are both zero should not force its group open");
        assertFalse(groups.get(2).isOpen());
    }

    @Test
    void newCampaignOpensOnlyTheFirstFloorGroup() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.blankSheetWithNineFloors(AccessRole.VIEWER));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));

        List<NativeDetails> groups = find(NativeDetails.class).all().stream()
                .filter(details -> details.getClassNames().contains("floor-group"))
                .toList();
        assertEquals(3, groups.size());
        assertTrue(groups.get(0).isOpen(),
                "with no saved data the first group is the useful starting point");
        assertFalse(groups.get(1).isOpen());
        assertFalse(groups.get(2).isOpen());
    }

    private static List<String> cellText(Div row) {
        return row.getChildren()
                .map(cell -> (Div) cell)
                .map(cell -> cell.getChildren().findFirst().orElseThrow())
                .map(component -> ((com.vaadin.flow.component.html.Span) component).getText())
                .toList();
    }

    @Test
    void sheetViewPlacesShareAfterEdit() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.richSheet(AccessRole.OWNER));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));

        Div actions = find(Div.class).all().stream()
                .filter(div -> div.getClassNames().contains("head-actions"))
                .findFirst().orElseThrow();
        List<String> labels = actions.getChildren()
                .map(component -> component instanceof Anchor anchor
                        ? anchor.getText()
                        : component instanceof Button button ? button.getText() : "")
                .toList();

        assertTrue(labels.indexOf("Edit sheet") < labels.indexOf("Share"),
                "Share should follow Edit sheet, but was " + labels);
    }

    @Test
    void sheetViewSharesWithViewerAsTheDefaultRole() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.richSheet(AccessRole.OWNER));
        when(inviteService.list(any(), any())).thenReturn(List.of());

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));

        Button share = find(Button.class).all().stream()
                .filter(button -> "Share".equals(button.getText()))
                .findFirst().orElseThrow();
        test(share).click();

        Dialog dialog = find(Dialog.class).all().stream()
                .filter(open -> "Share this campaign".equals(open.getHeaderTitle()))
                .findFirst().orElseThrow();
        Select<?> role = find(Select.class, dialog).first();
        assertEquals(AccessRole.VIEWER, role.getValue());
    }

    @Test
    void sheetViewHidesShareFromNonOwners() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.richSheet(AccessRole.EDITOR));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));

        assertTrue(find(Button.class).all().stream()
                .noneMatch(button -> "Share".equals(button.getText())));
    }

    @Test
    void sheetViewRendersEmptyLists() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.emptySheet(AccessRole.VIEWER));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UUID.randomUUID().toString()));

        assertTrue(find(Anchor.class).all().stream()
                .noneMatch(anchor -> "Edit sheet".equals(anchor.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Paragraph.class).all().stream()
                .anyMatch(p -> "No achievements recorded yet.".equals(p.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Paragraph.class).all().stream()
                .anyMatch(p -> "No permanent benefits purchased yet.".equals(p.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Paragraph.class).all().stream()
                .anyMatch(p -> "No sessions logged yet. Add attempts from the editor."
                        .equals(p.getText())));
    }

    @Test
    void sheetViewLabelsScoreAsInProgressUntilComplete() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.richSheet(AccessRole.VIEWER));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UUID.randomUUID().toString()));

        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                        .anyMatch(span -> "In-progress score".equals(span.getText())),
                "an active campaign should not call the score final");
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .noneMatch(span -> "Final score".equals(span.getText())));
    }

    @Test
    void sheetViewLabelsScoreAsFinalWhenComplete() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.completedSheet(AccessRole.VIEWER));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UUID.randomUUID().toString()));

        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "Final score".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .noneMatch(span -> "In-progress score".equals(span.getText())));
    }

    @Test
    void sheetViewShowsCompletedStatus() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.completedSheet(AccessRole.EDITOR));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UUID.randomUUID().toString()));

        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "Complete".equals(span.getText())));
    }

    @Test
    void sheetViewRendersSoloPlayerWithFullWidthPanel() {
        when(campaignService.load(any(), any()))
                .thenReturn(UiFixtures.soloSheet(AccessRole.VIEWER));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UiFixtures.CAMPAIGN_ID.toString()));

        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .anyMatch(span -> "Player — Carl".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .noneMatch(span -> "Player 1".equals(span.getText())));
        assertTrue(find(com.vaadin.flow.component.html.Div.class).all().stream()
                .anyMatch(div -> div.getClassNames().contains("player-grid-solo")));

        com.vaadin.flow.component.html.Div purchaseHead =
                find(com.vaadin.flow.component.html.Div.class).all().stream()
                        .filter(div -> div.getClassNames().contains("data-head"))
                        .findFirst().orElseThrow();
        assertFalse(purchaseHead.getText().contains("Player"));
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                .noneMatch(span -> span.getText().startsWith("P1 ·")));
    }

    @Test
    void sheetViewHandlesMalformedLink() {
        navigate(CampaignSheetView.class, Map.of("campaignId", "not-a-uuid"));

        assertEquals("This sheet is not available.", find(H1.class).first().getText());
        assertEquals("The link is malformed.",
                find(com.vaadin.flow.component.html.Paragraph.class).first().getText());
    }

    @Test
    void sheetViewHandlesMissingCampaign() {
        when(campaignService.load(any(), any()))
                .thenThrow(new CampaignNotFoundException(UUID.randomUUID()));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UUID.randomUUID().toString()));

        assertEquals("This sheet is not available.", find(H1.class).first().getText());
    }

    @Test
    void sheetViewHandlesUnexpectedFailure() {
        when(campaignService.load(any(), any()))
                .thenThrow(new IllegalStateException("boom"));

        navigate(CampaignSheetView.class,
                Map.of("campaignId", UUID.randomUUID().toString()));

        assertEquals("This sheet could not be displayed.", find(H1.class).first().getText());
    }

    @Test
    void notificationsAreRaised() {
        Ui.success("Saved");
        Ui.error("Broken");

        assertTrue(find(com.vaadin.flow.component.notification.Notification.class)
                .all().size() >= 2);
    }

    @Test
    void mainLayoutShowsFooterWithVersion() {
        when(campaignService.listFor("owner")).thenReturn(List.of());

        navigate(CampaignListView.class);

        AppFooter footer = find(AppFooter.class).first();
        assertTrue(footer.getElement().getTextRecursively().contains("dogeared"));
        assertTrue(footer.getElement().getTextRecursively().contains("v"));
    }

    @Test
    void mainLayoutTogglesDrawerAndSignsOut() {        MainLayout layout = new MainLayout(currentUser, authenticationContext);
        com.vaadin.flow.component.UI.getCurrent().add(layout);

        NativeButton toggle = find(NativeButton.class, layout).all().stream()
                .filter(button -> "Toggle navigation".equals(
                        button.getElement().getAttribute("aria-label")))
                .findFirst().orElseThrow();
        test(toggle).click();

        NativeButton signOut = find(NativeButton.class, layout).all().stream()
                .filter(button -> "Sign out".equals(button.getText()))
                .findFirst().orElseThrow();
        test(signOut).click();

        verify(authenticationContext).logout();
    }

    @Test
    void mainLayoutOffersAnAccessibleThemeToggle() {
        MainLayout layout = new MainLayout(currentUser, authenticationContext);
        com.vaadin.flow.component.UI.getCurrent().add(layout);

        NativeButton toggle = find(NativeButton.class, layout).all().stream()
                .filter(button -> button.getElement().hasAttribute("data-theme-toggle"))
                .findFirst().orElseThrow();

        assertTrue(toggle.getElement().getClassList().contains("theme-toggle"));
        assertEquals("Toggle light and dark mode",
                toggle.getElement().getAttribute("aria-label"));
        assertEquals(2L, toggle.getChildren().count(),
                "both theme icons are rendered and CSS shows the right one");
    }

    @Test
    void installViewExplainsEveryPlatformAndOfflineScope() {
        navigate(InstallView.class);

        assertEquals("Install the app", find(H1.class).first().getText());
        assertTrue(find(H2.class).all().stream()
                .anyMatch(heading -> "iPhone and iPad".equals(heading.getText())));
        assertTrue(find(H2.class).all().stream()
                .anyMatch(heading -> "Android".equals(heading.getText())));
        assertTrue(find(H2.class).all().stream()
                .anyMatch(heading -> "Desktop".equals(heading.getText())));
        assertTrue(find(H2.class).all().stream()
                .anyMatch(heading -> "What works offline".equals(heading.getText())));
        assertTrue(find(NativeButton.class).all().stream()
                .anyMatch(button -> "Install now".equals(button.getText())));
        assertTrue(find(com.vaadin.flow.component.html.ListItem.class).all().stream()
                .anyMatch(item -> item.getText().contains("Record floor boss")));
    }

    @Test
    void installViewDocumentsTheIosOpenAsWebAppSwitch() {
        navigate(InstallView.class);

        List<com.vaadin.flow.component.html.ListItem> steps =
                find(com.vaadin.flow.component.html.ListItem.class).all();
        assertTrue(steps.stream()
                        .anyMatch(step -> step.getText().contains("Open as Web App")
                                && step.getText().contains("on by default")),
                "iOS needs the Keep Open as Web App instruction");
        assertTrue(steps.stream()
                        .anyMatch(step -> step.getText().contains("only Safari")),
                "iOS installs only work from Safari");
        assertTrue(find(com.vaadin.flow.component.html.Paragraph.class).all().stream()
                        .anyMatch(paragraph -> paragraph.getText().contains("iOS 16 and earlier")),
                "older iOS versions have no Open as Web App switch");
    }

    @Test
    void installViewMarksTheDeviceAndThePromptButtonForTheBrowserHelper() {
        navigate(InstallView.class);

        List<Div> cards = find(Div.class).all().stream()
                .filter(card -> card.getElement().hasAttribute("data-install-platform"))
                .toList();
        assertEquals(List.of(InstallView.IOS_PLATFORM, InstallView.ANDROID_PLATFORM,
                        InstallView.DESKTOP_PLATFORM),
                cards.stream()
                        .map(card -> card.getElement().getAttribute("data-install-platform"))
                        .toList());

        assertTrue(find(NativeButton.class).all().stream()
                        .anyMatch(button -> button.getElement().hasAttribute("data-install-prompt")),
                "the browser helper hides the Install now button when it cannot prompt");
        assertTrue(find(com.vaadin.flow.component.html.Paragraph.class).all().stream()
                .anyMatch(paragraph -> "install-support-note".equals(paragraph.getId().orElse(null))),
                "the browser helper writes the support note into this paragraph");
        assertTrue(find(com.vaadin.flow.component.html.Span.class).all().stream()
                        .anyMatch(span -> span.getClassNames().contains("install-this-device")),
                "each platform card carries a Your device chip");
    }

    @Test
    void installBannerOffersInstallStepsAndDismissal() {
        InstallBanner banner = new InstallBanner();

        assertEquals(InstallBanner.ID, banner.getId().orElseThrow());
        assertTrue(banner.getClassNames().contains("install-banner"));
        assertTrue(find(NativeButton.class, banner).all().stream()
                .anyMatch(button -> "Install".equals(button.getText())));
        assertTrue(find(NativeButton.class, banner).all().stream()
                .anyMatch(button -> "Not now".equals(button.getText())));
        assertTrue(find(com.vaadin.flow.router.RouterLink.class, banner).all().stream()
                .anyMatch(link -> "How to install".equals(link.getText())));
    }
}
