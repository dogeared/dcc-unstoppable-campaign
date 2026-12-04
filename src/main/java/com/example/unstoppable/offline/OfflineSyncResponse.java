package com.example.unstoppable.offline;

import java.util.List;

public record OfflineSyncResponse(List<OfflineSyncResult> results, OfflineSheet sheet) {
}
