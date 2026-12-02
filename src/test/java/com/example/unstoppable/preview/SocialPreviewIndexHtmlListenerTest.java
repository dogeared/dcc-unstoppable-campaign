package com.example.unstoppable.preview;

import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinResponse;
import com.vaadin.flow.server.communication.IndexHtmlResponse;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SocialPreviewIndexHtmlListenerTest {

    private static final String HTML = "<!DOCTYPE html><html><head>"
            + "<meta charset=\"UTF-8\" /></head><body><div id=\"outlet\"></div></body></html>";

    private final CampaignSheetPreviewService previews = mock(CampaignSheetPreviewService.class);
    private final SocialPreviewIndexHtmlListener listener =
            new SocialPreviewIndexHtmlListener(previews);

    @Test
    void addsOpenGraphAndTwitterTagsForPublicLinks() {
        when(previews.meta("token")).thenReturn(Optional.of(
                new CampaignSheetPreviewService.Meta("The <Brave> & \"Doomed\"",
                        "Final score 42 · 3 of 9 floors cleared")));
        VaadinRequest request = request("/join/token");
        Document document = Jsoup.parse(HTML);

        listener.modifyIndexHtmlResponse(new IndexHtmlResponse(request,
                mock(VaadinResponse.class), document));

        assertThat(document.title()).isEqualTo("The <Brave> & \"Doomed\"");
        assertThat(document.head().getElementsByAttributeValue("property", "og:image"))
                .singleElement()
                .satisfies(element -> assertThat(element.attr("content"))
                        .isEqualTo("https://dcc.example.test/join/token/preview.png"));
        assertThat(document.head().getElementsByAttributeValue("property", "og:title"))
                .singleElement()
                .satisfies(element -> assertThat(element.attr("content"))
                        .isEqualTo("The <Brave> & \"Doomed\""));
        assertThat(document.head().getElementsByAttributeValue("name", "twitter:card"))
                .singleElement()
                .satisfies(element -> assertThat(element.attr("content"))
                        .isEqualTo("summary_large_image"));
        assertThat(document.head().getElementsByAttributeValue("name", "description"))
                .singleElement()
                .satisfies(element -> assertThat(element.attr("content"))
                        .contains("Final score 42"));
    }

    @Test
    void leavesPrivateLinksWithoutTags() {
        when(previews.meta("token")).thenReturn(Optional.empty());
        Document document = Jsoup.parse(HTML);

        listener.modifyIndexHtmlResponse(new IndexHtmlResponse(request("/join/token"),
                mock(VaadinResponse.class), document));

        assertThat(document.head().getElementsByAttributeValue("property", "og:image"))
                .isEmpty();
        assertThat(document.title()).isEmpty();
    }

    @Test
    void ignoresOtherPages() {
        Document document = Jsoup.parse(HTML);

        listener.modifyIndexHtmlResponse(new IndexHtmlResponse(request("/campaigns"),
                mock(VaadinResponse.class), document));

        verify(previews, never()).meta("campaigns");
        assertThat(document.head().getElementsByAttributeValue("property", "og:image"))
                .isEmpty();
    }

    @Test
    void doesNotDuplicateTagsWhenAppliedTwice() {
        when(previews.meta("token")).thenReturn(Optional.of(
                new CampaignSheetPreviewService.Meta("The Brave", "A campaign")));
        Document document = Jsoup.parse(HTML);
        IndexHtmlResponse response = new IndexHtmlResponse(request("/join/token"),
                mock(VaadinResponse.class), document);

        listener.modifyIndexHtmlResponse(response);
        listener.modifyIndexHtmlResponse(response);

        assertThat(document.head().getElementsByAttributeValue("property", "og:image"))
                .hasSize(1);
    }

    private static VaadinRequest request(String path) {
        VaadinRequest request = mock(VaadinRequest.class);
        when(request.getPathInfo()).thenReturn(path);
        when(request.getHeader("Host")).thenReturn("dcc.example.test");
        when(request.getHeader("X-Forwarded-Host")).thenReturn("dcc.example.test");
        when(request.getHeader("X-Forwarded-Proto")).thenReturn("https");
        when(request.getContextPath()).thenReturn("");
        return request;
    }
}
