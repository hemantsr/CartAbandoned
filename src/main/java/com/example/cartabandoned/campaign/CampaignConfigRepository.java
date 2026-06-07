package com.example.cartabandoned.campaign;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CampaignConfigRepository extends JpaRepository<CampaignConfigEntity, String> {
    Optional<CampaignConfigEntity> findByCampaignTypeAndStatus(CampaignType campaignType, CampaignConfigStatus status);
}
