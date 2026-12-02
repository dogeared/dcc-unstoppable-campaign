package com.example.unstoppable.preview;

import com.example.unstoppable.service.CampaignNotFoundException;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinServiceInitListener;
import com.vaadin.flow.server.communication.IndexHtmlResponse;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adds Open Graph and Twitter card metadata to Vaadin's bootstrap document for
 * public invite links. Social crawlers do not run JavaScript, so the invite
 * page has to describe itself in the initial HTML.
 *
 * <p>Private, expired, and revoked links get no tags at all.
 */
@Component
public class SocialPreviewIndexHtmlListener implements VaadinServiceInitListener {

    private static final Logger log =
            LoggerFactory.getLogger(SocialPreviewIndexHtmlListener.class);

    private static final Pattern PAGE_PATH = Pattern.compile("^/join/([^/]+)/?$");
    private static final String SITE_NAME = "Dungeon Crawler Carl: Unstoppable";

    private final CampaignSheetPreviewService previews;

    public SocialPreviewIndexHtmlListener(CampaignSheetPreviewService previews) {
        this.previews = previews;
    }

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.addIndexHtmlRequestListener(this::modifyIndexHtmlResponse);
    }

    void modifyIndexHtmlResponse(IndexHtmlResponse response) {
        Matcher page = PAGE_PATH.matcher(path(response.getVaadinRequest()));
        if (!page.matches()) {
            return;
        }

        Optional<CampaignSheetPreviewService.Meta> meta;
        try {
            meta = previews.meta(page.group(1));
        } catch (CampaignNotFoundException exception) {
            return;
        } catch (RuntimeException exception) {
            log.warn("Could not build the social preview metadata", exception);
            return;
        }
        if (meta.isEmpty()) {
            return;
        }

        Document document = response.getDocument();
        if (!document.head().getElementsByAttributeValue("property", "og:image").isEmpty()) {
            return;
        }

        String base = baseUrl(response.getVaadinRequest());
        String url = base + "/join/" + page.group(1);
        String image = url + "/preview.png";
        String title = meta.get().title();
        String description = meta.get().description();

        document.title(title);
        Element head = document.head();
        meta(head, "name", "description", description);
        meta(head, "property", "og:type", "website");
        meta(head, "property", "og:site_name", SITE_NAME);
        meta(head, "property", "og:title", title);
        meta(head, "property", "og:description", description);
        meta(head, "property", "og:url", url);
        meta(head, "property", "og:image", image);
        meta(head, "property", "og:image:type", "image/png");
        meta(head, "property", "og:image:alt", title);
        meta(head, "name", "twitter:card", "summary_large_image");
        meta(head, "name", "twitter:title", title);
        meta(head, "name", "twitter:description", description);
        meta(head, "name", "twitter:image", image);
    }

    private static void meta(Element head, String attribute, String key, String content) {
        head.appendElement("meta").attr(attribute, key).attr("content", content);
    }

    private static String path(VaadinRequest request) {
        String path = request.getPathInfo();
        if (path == null || path.isBlank()) {
            return "/";
        }
        return path.startsWith("/") ? path : "/" + path;
    }

    private static String baseUrl(VaadinRequest request) {
        String scheme = request.isSecure() ? "https" : "http";
        String host = firstHeader(request, "X-Forwarded-Host", "Host");
        if (host == null || host.isBlank()) {
            host = request.getRemoteHost();
        }
        String proto = firstHeader(request, "X-Forwarded-Proto");
        if (proto == null || proto.isBlank()) {
            proto = scheme;
        }
        String context = request.getContextPath() == null ? "" : request.getContextPath();
        return proto.toLowerCase(Locale.ROOT) + "://" + host + context;
    }

    private static String firstHeader(VaadinRequest request, String... names) {
        for (String name : names) {
            String value = request.getHeader(name);
            if (value != null && !value.isBlank()) {
                return value.split(",")[0].trim();
            }
        }
        return null;
    }
}
