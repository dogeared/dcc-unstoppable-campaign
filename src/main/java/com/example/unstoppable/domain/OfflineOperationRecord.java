package com.example.unstoppable.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Marks an offline operation as applied. The id is generated on the device
 * before the edit is queued, which makes a retried sync idempotent.
 */
@Entity
@Table(name = "offline_operation")
public class OfflineOperationRecord {

    @Id
    private UUID id;

    @Column(name = "campaign_id", nullable = false)
    private UUID campaignId;

    @Column(nullable = false, length = 128)
    private String subject;

    @Column(name = "operation_type", nullable = false, length = 40)
    private String operationType;

    @Column(name = "applied_at", nullable = false)
    private Instant appliedAt;

    protected OfflineOperationRecord() {
        // for JPA
    }

    public OfflineOperationRecord(UUID id, UUID campaignId, String subject,
            String operationType, Instant appliedAt) {
        this.id = id;
        this.campaignId = campaignId;
        this.subject = subject;
        this.operationType = operationType;
        this.appliedAt = appliedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCampaignId() {
        return campaignId;
    }

    public String getSubject() {
        return subject;
    }

    public String getOperationType() {
        return operationType;
    }

    public Instant getAppliedAt() {
        return appliedAt;
    }
}
