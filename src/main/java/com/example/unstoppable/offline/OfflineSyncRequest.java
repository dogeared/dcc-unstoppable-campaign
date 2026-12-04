package com.example.unstoppable.offline;

import java.util.List;
import java.util.UUID;

public record OfflineSyncRequest(UUID campaignId, List<OfflineOperation> operations) {
}
