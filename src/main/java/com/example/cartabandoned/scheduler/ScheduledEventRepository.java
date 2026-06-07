package com.example.cartabandoned.scheduler;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface ScheduledEventRepository extends JpaRepository<ScheduledEventEntity, String> {
    List<ScheduledEventEntity> findByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
            ScheduledEventStatus status,
            Instant scheduledAt
    );
}
