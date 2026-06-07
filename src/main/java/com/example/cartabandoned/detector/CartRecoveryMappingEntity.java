package com.example.cartabandoned.detector;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "cart_recovery_mappings")
public class CartRecoveryMappingEntity {
    @Id
    private String id;
    private String cartId;
    private String campaignEnrollmentId;
    @Enumerated(EnumType.STRING)
    private RecoveryMappingStatus status;
    private Instant createdAt;
    private Instant updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCartId() { return cartId; }
    public void setCartId(String cartId) { this.cartId = cartId; }
    public String getCampaignEnrollmentId() { return campaignEnrollmentId; }
    public void setCampaignEnrollmentId(String campaignEnrollmentId) { this.campaignEnrollmentId = campaignEnrollmentId; }
    public RecoveryMappingStatus getStatus() { return status; }
    public void setStatus(RecoveryMappingStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
