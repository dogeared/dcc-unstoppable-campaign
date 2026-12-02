package com.example.unstoppable.preview;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Optional;

import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SocialPreviewFilterTest {

    private final CampaignSheetPreviewService previews = mock(CampaignSheetPreviewService.class);
    private final SocialPreviewFilter filter = new SocialPreviewFilter(previews);

    @Test
    void servesThePngForPublicLinks() throws Exception {
        byte[] png = png();
        when(previews.preview("token", "https://dcc.example.test/join/token"))
                .thenReturn(Optional.of(new CampaignSheetPreviewService.RenderedPreview(
                        png, "\"abc\"", 1200, 900)));
        MockHttpServletRequest request = request("/join/token/preview.png");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, failingChain());

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentType()).isEqualTo("image/png");
        assertThat(response.getHeader("ETag")).isEqualTo("\"abc\"");
        assertThat(response.getHeader("Cache-Control")).startsWith("public");
        assertThat(response.getContentAsByteArray()).isEqualTo(png);
    }

    @Test
    void answersConditionalRequestsWithNotModified() throws Exception {
        when(previews.preview("token", "https://dcc.example.test/join/token"))
                .thenReturn(Optional.of(new CampaignSheetPreviewService.RenderedPreview(
                        png(), "\"abc\"", 1200, 900)));
        MockHttpServletRequest request = request("/join/token/preview.png");
        request.addHeader("If-None-Match", "\"abc\"");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, failingChain());

        assertThat(response.getStatus()).isEqualTo(304);
        assertThat(response.getContentAsByteArray()).isEmpty();
    }

    @Test
    void hidesPrivateAndUnknownImages() throws Exception {
        when(previews.preview(anyString(), anyString())).thenReturn(Optional.empty());
        MockHttpServletRequest request = request("/join/token/preview.png");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, failingChain());

        assertThat(response.getStatus()).isEqualTo(404);
    }

    @Test
    void passesEveryOtherPathThrough() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request("/join/token"), response, htmlChain());
        filter.doFilter(request("/campaigns"), response, htmlChain());

        verify(previews, never()).preview(anyString(), anyString());
        assertThat(response.getContentAsString()).contains("outlet");
    }

    private static MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setRequestURI(path);
        request.addHeader("Host", "dcc.example.test");
        request.addHeader("X-Forwarded-Host", "dcc.example.test");
        request.addHeader("X-Forwarded-Proto", "https");
        return request;
    }

    private static FilterChain htmlChain() {
        return (request, response) -> {
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write("<html><body><div id=\"outlet\"></div></body></html>");
        };
    }

    private static FilterChain failingChain() {
        return (request, response) -> {
            throw new AssertionError("The filter should not forward this request");
        };
    }

    private static byte[] png() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }
}
