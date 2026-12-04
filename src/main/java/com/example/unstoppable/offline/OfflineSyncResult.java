package com.example.unstoppable.offline;

import java.util.UUID;

public record OfflineSyncResult(UUID id, Status status, String message) {

    public enum Status {
        APPLIED,
        DUPLICATE,
        FAILED
    }

    public static OfflineSyncResult applied(UUID id) {
        return new OfflineSyncResult(id, Status.APPLIED, null);
    }

    public static OfflineSyncResult duplicate(UUID id) {
        return new OfflineSyncResult(id, Status.DUPLICATE, null);
    }

    public static OfflineSyncResult failed(UUID id, String message) {
        return new OfflineSyncResult(id, Status.FAILED, message);
    }
}
