package com.example.cartabandoned.campaign;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CampaignEnrollmentRepository extends JpaRepository<CampaignEnrollmentEntity, String> {
    List<CampaignEnrollmentEntity> findBySubjectTypeAndSubjectId(SubjectType subjectType, String subjectId);
    Optional<CampaignEnrollmentEntity> findBySubjectTypeAndSubjectIdAndStatus(SubjectType subjectType, String subjectId, EnrollmentStatus status);
}
