package com.example.unstoppable.preview;

import com.example.unstoppable.service.CampaignNotFoundException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Serves the rendered PNG behind {@code /join/{token}/preview.png}. The Open
 * Graph and Twitter tags for the invite page itself are added by
 * {@link SocialPreviewIndexHtmlListener}, which can edit Vaadin's bootstrap
 * document without buffering the whole response.
 *
 * <p>Only usable, public invite tokens get an image. Everything else returns
 * 404, so private campaigns never leak through a preview.
 */
@Component
public class SocialPreviewFilter extends OncePerRequestFilter {

    private static final Pattern IMAGE_PATH = Pattern.compile("^/join/([^/]+)/preview\\.png$");

    private static final String IMAGE_CACHE_CONTROL = "public, max-age=300";

    private final CampaignSheetPreviewService previews;

    public SocialPreviewFilter(CampaignSheetPreviewService previews) {
        this.previews = previews;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }

        Matcher image = IMAGE_PATH.matcher(pathWithinApplication(request));
        if (!image.matches()) {
            chain.doFilter(request, response);
            return;
        }

        serveImage(request, response, image.group(1));
    }

    private void serveImage(HttpServletRequest request, HttpServletResponse response,
            String token) throws IOException {
        String base = baseUrl(request);
        String shareUrl = base + "/join/" + token;
        Optional<CampaignSheetPreviewService.RenderedPreview> rendered;
        try {
            rendered = previews.preview(token, shareUrl);
        } catch (CampaignNotFoundException exception) {
            rendered = Optional.empty();
        }

        if (rendered.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.setContentType("text/plain");
            response.setContentLength(0);
            return;
        }

        CampaignSheetPreviewService.RenderedPreview preview = rendered.get();
        response.setHeader("ETag", preview.etag());
        response.setHeader("Cache-Control", IMAGE_CACHE_CONTROL);
        if (preview.etag().equals(request.getHeader("If-None-Match"))) {
            response.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
            return;
        }

        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("image/png");
        response.setContentLength(preview.png().length);
        response.setHeader("Content-Disposition",
                "inline; filename=\"campaign-preview.png\"");
        response.getOutputStream().write(preview.png());
        response.flushBuffer();
    }

    // ---- request helpers ---------------------------------------------------

    private static String pathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String context = request.getContextPath();
        if (context != null && !context.isEmpty() && uri.startsWith(context)) {
            uri = uri.substring(context.length());
        }
        return uri.isEmpty() ? "/" : uri;
    }

    private static String baseUrl(HttpServletRequest request) {
        String scheme = request.isSecure() ? "https" : "http";
        String host = firstHeader(request, "X-Forwarded-Host", "Host");
        if (host == null || host.isBlank()) {
            int port = request.getServerPort();
            host = request.getServerName();
            if (!(port == 80 && "http".equals(scheme))
                    && !(port == 443 && "https".equals(scheme))) {
                host += ":" + port;
            }
        }
        String proto = firstHeader(request, "X-Forwarded-Proto");
        if (proto == null || proto.isBlank()) {
            proto = scheme;
        }
        String context = request.getContextPath() == null ? "" : request.getContextPath();
        return proto.toLowerCase(Locale.ROOT) + "://" + host + context;
    }

    private static String firstHeader(HttpServletRequest request, String... names) {
        for (String name : names) {
            String value = request.getHeader(name);
            if (value != null && !value.isBlank()) {
                return value.split(",")[0].trim();
            }
        }
        return null;
    }
}
