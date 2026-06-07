package com.example.cartabandoned.campaign;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "campaign_configs")
public class CampaignConfigEntity {
    @Id
    private String id;
    @Enumerated(EnumType.STRING)
    private CampaignType campaignType;
    private String name;
    @Enumerated(EnumType.STRING)
    private CampaignConfigStatus status;
    private int version;
    @Lob
    private String milestonesJson;
    private Instant createdAt;
    private Instant updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public CampaignType getCampaignType() { return campaignType; }
    public void setCampaignType(CampaignType campaignType) { this.campaignType = campaignType; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public CampaignConfigStatus getStatus() { return status; }
    public void setStatus(CampaignConfigStatus status) { this.status = status; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public String getMilestonesJson() { return milestonesJson; }
    public void setMilestonesJson(String milestonesJson) { this.milestonesJson = milestonesJson; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
