package com.example.cartabandoned.detector;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AbandonmentCheckScheduleRepository extends JpaRepository<AbandonmentCheckScheduleEntity, String> {
    Optional<AbandonmentCheckScheduleEntity> findFirstByCartIdAndStatusOrderByCreatedAtDesc(String cartId, ScheduleReferenceStatus status);
    Optional<AbandonmentCheckScheduleEntity> findByScheduleId(String scheduleId);
}
