package com.example.unstoppable.domain;

/**
 * Lifecycle state of an invite link. A revoked link stays revoked even if it
 * would otherwise have expired.
 */
public enum InviteStatus {
    USABLE,
    EXPIRED,
    REVOKED
}
