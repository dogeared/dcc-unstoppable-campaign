package com.example.unstoppable.service;

import com.example.unstoppable.domain.AccessRole;
import com.example.unstoppable.domain.InviteStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * An invite as the owner sees it. {@code copyable} is true only when the link
 * is usable and its token can be reproduced for re-sharing.
 */
public record InviteView(
        UUID id,
        AccessRole role,
        boolean publicAccess,
        Instant createdAt,
        Instant expiresAt,
        Instant revokedAt,
        InviteStatus status,
        boolean copyable) {

    public boolean usable() {
        return status == InviteStatus.USABLE;
    }
}
