package com.example.unstoppable.preview;

import com.example.unstoppable.domain.CampaignStatus;
import com.example.unstoppable.service.CampaignService;
import com.example.unstoppable.service.CampaignSheet;
import com.example.unstoppable.service.InviteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Turns a public invite token into the metadata and PNG used by social
 * previews. Private, expired, and revoked links produce nothing at all, so a
 * preview can never leak a campaign that is not intentionally public.
 */
@Service
public class CampaignSheetPreviewService {

    /** Preview PNGs are expensive to draw, so keep them briefly. */
    static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private static final int MAX_CACHE_ENTRIES = 128;

    private final InviteService invites;
    private final CampaignService campaigns;
    private final CampaignSheetPreviewRenderer renderer;
    private final Clock clock;
    private final ConcurrentMap<String, CachedPreview> cache = new ConcurrentHashMap<>();

    @Autowired
    public CampaignSheetPreviewService(InviteService invites,
            CampaignService campaigns,
            CampaignSheetPreviewRenderer renderer) {
        this(invites, campaigns, renderer, Clock.systemUTC());
    }

    CampaignSheetPreviewService(InviteService invites, CampaignService campaigns,
            CampaignSheetPreviewRenderer renderer, Clock clock) {
        this.invites = invites;
        this.campaigns = campaigns;
        this.renderer = renderer;
        this.clock = clock;
    }

    /**
     * Text for the Open Graph and Twitter tags on the invite page. Returns
     * empty unless the token is currently usable and public.
     */
    public Optional<Meta> meta(String token) {
        return publicSheet(token).map(sheet -> {
            long cleared = sheet.floors().stream()
                    .filter(CampaignSheet.FloorView::completed).count();
            int totalFloors = Math.max(1, sheet.floors().size());
            String state = sheet.status() == CampaignStatus.COMPLETED
                    ? "Completed campaign"
                    : "Campaign in progress";
            String description = state
                    + " · Final score " + sheet.totals().finalScore()
                    + " · " + cleared + " of " + totalFloors + " floors cleared"
                    + " · " + sheet.totals().availableXp() + " XP available";
            return new Meta(sheet.partyName() + " · Unstoppable campaign sheet",
                    description);
        });
    }

    /**
     * The rendered sheet for a public link, or empty when the link is not
     * public or no longer usable. Rendering is cached per token and share URL.
     */
    public Optional<RenderedPreview> preview(String token, String shareUrl) {
        Optional<InviteService.InviteTarget> target = invites.preview(token);
        if (target.isEmpty() || !target.get().publicAccess()) {
            return Optional.empty();
        }

        String cacheKey = token + '\n' + shareUrl;
        Instant now = clock.instant();
        CachedPreview cached = cache.get(cacheKey);
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return Optional.of(cached.preview());
        }

        CampaignSheet sheet = campaigns.loadPublic(target.get().campaignId());
        CampaignSheetPreviewRenderer.Rendered rendered = renderer.render(sheet, shareUrl);
        RenderedPreview preview = new RenderedPreview(rendered.png(),
                etag(rendered.png()), rendered.width(), rendered.height());
        cache.put(cacheKey, new CachedPreview(preview, now.plus(CACHE_TTL)));
        cache.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        if (cache.size() > MAX_CACHE_ENTRIES) {
            cache.clear();
        }
        return Optional.of(preview);
    }

    private Optional<CampaignSheet> publicSheet(String token) {
        return invites.preview(token)
                .filter(InviteService.InviteTarget::publicAccess)
                .map(target -> campaigns.loadPublic(target.campaignId()));
    }

    private static String etag(byte[] png) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(png);
            return '"' + HexFormat.of().formatHex(digest, 0, 8) + '"';
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record Meta(String title, String description) {
    }

    public record RenderedPreview(byte[] png, String etag, int width, int height) {

        public RenderedPreview {
            png = png.clone();
        }
    }

    private record CachedPreview(RenderedPreview preview, Instant expiresAt) {
    }
}
