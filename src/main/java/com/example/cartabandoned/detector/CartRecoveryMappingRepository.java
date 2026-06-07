package com.example.cartabandoned.detector;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CartRecoveryMappingRepository extends JpaRepository<CartRecoveryMappingEntity, String> {
    Optional<CartRecoveryMappingEntity> findByCartIdAndStatus(String cartId, RecoveryMappingStatus status);
}
