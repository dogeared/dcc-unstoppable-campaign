package com.example.unstoppable.repository;

import com.example.unstoppable.domain.Achievement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AchievementRepository extends JpaRepository<Achievement, UUID> {

    List<Achievement> findByCampaignIdOrderByFloorNumberAscNameAsc(UUID campaignId);

    Optional<Achievement> findByCampaignIdAndNameIgnoreCase(UUID campaignId, String name);
}
