package com.example.unstoppable.ui;

import com.example.unstoppable.service.CurrentUser;
import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.html.Anchor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = UiTestConfig.class)
@ViewPackages(classes = LandingView.class)
class LandingViewTest extends SpringBrowserlessTest {

    @Autowired private CurrentUser currentUser;

    @BeforeEach
    void anonymousVisitor() {
        // The mock is a shared Spring bean; another test class may have left it
        // signed in, which would render the campaign actions instead.
        reset(currentUser);
        when(currentUser.isAuthenticated()).thenReturn(false);
    }

    @Test
    void anonymousVisitorSeesLoginAndRegister() {
        // Render the view directly instead of navigating to its route: the
        // mocked router can keep the previous test's view when the route is
        // already current, which hides the state this test is asserting on.
        LandingView view = new LandingView(currentUser);

        List<Anchor> anchors = find(Anchor.class, view).all().stream()
                .filter(anchor -> anchor.getHref() != null
                        && anchor.getHref().startsWith("/oauth2/authorization/keycloak"))
                .toList();
        assertEquals(List.of("Log in", "Register"),
                anchors.stream().map(Anchor::getText).toList());
        assertEquals("/oauth2/authorization/keycloak", anchors.getFirst().getHref());
        assertEquals("/oauth2/authorization/keycloak?mode=register",
                anchors.get(1).getHref());
    }
}
