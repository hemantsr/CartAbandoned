package com.example.cartabandoned.campaign;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CampaignMilestoneExecutionRepository extends JpaRepository<CampaignMilestoneExecutionEntity, String> {
    List<CampaignMilestoneExecutionEntity> findByEnrollmentId(String enrollmentId);
    Optional<CampaignMilestoneExecutionEntity> findByEnrollmentIdAndMilestoneId(String enrollmentId, String milestoneId);
    Optional<CampaignMilestoneExecutionEntity> findByEnrollmentIdAndStatus(String enrollmentId, MilestoneExecutionStatus status);
}
