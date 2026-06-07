package com.example.cartabandoned.detector;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "abandonment_check_schedules")
public class AbandonmentCheckScheduleEntity {
    @Id
    private String id;
    private String cartId;
    private String scheduleId;
    private Instant expectedLastUpdatedAt;
    @Enumerated(EnumType.STRING)
    private ScheduleReferenceStatus status;
    private Instant createdAt;
    private Instant updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCartId() { return cartId; }
    public void setCartId(String cartId) { this.cartId = cartId; }
    public String getScheduleId() { return scheduleId; }
    public void setScheduleId(String scheduleId) { this.scheduleId = scheduleId; }
    public Instant getExpectedLastUpdatedAt() { return expectedLastUpdatedAt; }
    public void setExpectedLastUpdatedAt(Instant expectedLastUpdatedAt) { this.expectedLastUpdatedAt = expectedLastUpdatedAt; }
    public ScheduleReferenceStatus getStatus() { return status; }
    public void setStatus(ScheduleReferenceStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
