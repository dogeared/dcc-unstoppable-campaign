package com.example.unstoppable.service;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.domain.CampaignInvite;
import com.example.unstoppable.domain.CampaignMembership;
import com.example.unstoppable.repository.CampaignInviteRepository;
import com.example.unstoppable.repository.CampaignMembershipRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Service
public class InviteService {

    private final CampaignInviteRepository invites;
    private final CampaignMembershipRepository memberships;
    private final CampaignAccessService access;
    private final String tokenSecret;

    public InviteService(CampaignInviteRepository invites,
            CampaignMembershipRepository memberships,
            CampaignAccessService access,
            @Value("${app.invite.token-secret}") String tokenSecret) {
        if (tokenSecret == null || tokenSecret.isBlank()) {
            throw new IllegalArgumentException("An invite token secret is required");
        }
        this.invites = invites;
        this.memberships = memberships;
        this.access = access;
        this.tokenSecret = tokenSecret;
    }

    @Transactional
    public CreatedInvite create(UUID campaignId, String subject, AccessRole role,
            boolean publicAccess, int validDays) {
        var campaignAccess = access.requireOwner(campaignId, subject);
        requireGrantableRole(role);
        UUID inviteId = UUID.randomUUID();
        String token = derivedToken(inviteId);
        Instant expiresAt = validDays > 0
                ? Instant.now().plus(validDays, ChronoUnit.DAYS)
                : null;
        CampaignInvite invite = invites.save(new CampaignInvite(
                inviteId, campaignAccess.campaign(), hash(token), role, publicAccess,
                subject, expiresAt));
        return new CreatedInvite(token, view(invite));
    }

    /**
     * Changes an existing link's role and visibility. The token itself, and so
     * the URL, never changes. Editor links must stay private.
     */
    @Transactional
    public void update(UUID campaignId, String subject, UUID inviteId,
            AccessRole role, boolean publicAccess) {
        access.requireOwner(campaignId, subject);
        CampaignInvite invite = requireInvite(campaignId, inviteId);
        requireGrantableRole(role);
        invite.update(role, publicAccess);
    }

    /**
     * Resolves a link without granting access. Used by the join view to decide
     * whether an anonymous visitor may read the sheet in place.
     */
    @Transactional(readOnly = true)
    public Optional<InviteTarget> preview(String token) {
        return invites.findByTokenHash(hash(token))
                .filter(invite -> invite.isUsable(Instant.now()))
                .map(invite -> new InviteTarget(invite.getCampaign().getId(),
                        invite.getRole(), invite.isPublicAccess()));
    }

    @Transactional(readOnly = true)
    public List<InviteView> list(UUID campaignId, String subject) {
        access.requireOwner(campaignId, subject);
        return invites.findByCampaignIdOrderByCreatedAtDesc(campaignId).stream()
                .map(this::view)
                .toList();
    }

    /**
     * Reproduces the raw token of a usable link so the owner can share it
     * again. Tokens are derived from the invite id and a server secret, so
     * nothing recoverable is stored. Links created before 1.1.0 used random
     * tokens and cannot be reconstructed; ask for a new link instead.
     */
    @Transactional(readOnly = true)
    public String recoverToken(UUID campaignId, String subject, UUID inviteId) {
        access.requireOwner(campaignId, subject);
        CampaignInvite invite = requireInvite(campaignId, inviteId);
        if (!invite.isUsable(Instant.now())) {
            throw new IllegalArgumentException("That invite link is no longer usable");
        }
        if (!isRecoverable(invite)) {
            throw new IllegalArgumentException(
                    "That link was created before links could be copied. Create a new link.");
        }
        return derivedToken(invite.getId());
    }

    @Transactional
    public void revoke(UUID campaignId, String subject, UUID inviteId) {
        access.requireOwner(campaignId, subject);
        requireInvite(campaignId, inviteId).revoke();
    }

    /**
     * Redeems an invite for the signed-in user. Reusable until revoked or expired.
     *
     * @return the campaign the user may now open
     */
    @Transactional
    public UUID accept(String token, String subject) {
        CampaignInvite invite = invites.findByTokenHash(hash(token))
                .orElseThrow(() -> new IllegalArgumentException("That invite link is not valid"));
        if (!invite.isUsable(Instant.now())) {
            throw new IllegalArgumentException("That invite link has expired or was revoked");
        }
        UUID campaignId = invite.getCampaign().getId();
        memberships.findByCampaignIdAndSubject(campaignId, subject)
                .ifPresentOrElse(
                        existing -> existing.elevate(invite.getRole()),
                        () -> memberships.save(new CampaignMembership(
                                invite.getCampaign(), subject, invite.getRole())));
        return campaignId;
    }

    private CampaignInvite requireInvite(UUID campaignId, UUID inviteId) {
        CampaignInvite invite = invites.findById(inviteId)
                .orElseThrow(() -> new IllegalArgumentException("Invite not found"));
        if (!invite.getCampaign().getId().equals(campaignId)) {
            throw new IllegalArgumentException("Invite belongs to another campaign");
        }
        return invite;
    }

    private static void requireGrantableRole(AccessRole role) {
        if (role == AccessRole.OWNER) {
            throw new IllegalArgumentException("Invites cannot grant ownership");
        }
    }

    private InviteView view(CampaignInvite invite) {
        Instant now = Instant.now();
        return new InviteView(invite.getId(), invite.getRole(), invite.isPublicAccess(),
                invite.getCreatedAt(), invite.getExpiresAt(), invite.getRevokedAt(),
                invite.status(now),
                invite.isUsable(now) && isRecoverable(invite));
    }

    /**
     * True when the stored hash matches the token derived from the invite id.
     * Links minted before tokens were derived keep working but cannot be
     * copied, because their random token was never stored.
     */
    private boolean isRecoverable(CampaignInvite invite) {
        return hash(derivedToken(invite.getId())).equals(invite.getTokenHash());
    }

    private String derivedToken(UUID inviteId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    tokenSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal(
                    inviteId.toString().getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", exception);
        }
    }

    static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(
                    digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record CreatedInvite(String token, InviteView view) {
    }

    /**
     * A usable link's destination without any membership change.
     */
    public record InviteTarget(UUID campaignId, AccessRole role, boolean publicAccess) {
    }
}
