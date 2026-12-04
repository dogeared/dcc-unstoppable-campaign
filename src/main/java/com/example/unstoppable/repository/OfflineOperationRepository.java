package com.example.unstoppable.repository;

import com.example.unstoppable.domain.OfflineOperationRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OfflineOperationRepository
        extends JpaRepository<OfflineOperationRecord, UUID> {
}
