package com.example.cartabandoned.campaign;

import com.example.cartabandoned.cart.CartEntity;
import com.example.cartabandoned.cart.CartItem;
import com.example.cartabandoned.cart.CartRepository;
import com.example.cartabandoned.common.ConflictException;
import com.example.cartabandoned.common.IdGenerator;
import com.example.cartabandoned.common.JsonUtils;
import com.example.cartabandoned.common.NotFoundException;
import com.example.cartabandoned.notification.NotificationService;
import com.example.cartabandoned.scheduler.ScheduledEventEntity;
import com.example.cartabandoned.scheduler.SchedulerService;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
public class CampaignOrchestrationService {
    public static final String MILESTONE_DUE_CALLBACK = "/campaign/callbacks/milestone-due";
    private static final TypeReference<List<CampaignMilestoneConfig>> MILESTONE_LIST = new TypeReference<>() {};
    private static final TypeReference<List<CartItem>> CART_ITEMS = new TypeReference<>() {};

    private final CampaignConfigRepository configRepository;
    private final CampaignEnrollmentRepository enrollmentRepository;
    private final CampaignMilestoneExecutionRepository executionRepository;
    private final SchedulerService schedulerService;
    private final CartRepository cartRepository;
    private final JsonUtils jsonUtils;
    private final IdGenerator idGenerator;
    private final Clock clock;
    private final TemplateRenderer templateRenderer;
    private final NotificationService notificationService;

    public CampaignOrchestrationService(
            CampaignConfigRepository configRepository,
            CampaignEnrollmentRepository enrollmentRepository,
            CampaignMilestoneExecutionRepository executionRepository,
            SchedulerService schedulerService,
            CartRepository cartRepository,
            JsonUtils jsonUtils,
            IdGenerator idGenerator,
            Clock clock,
            TemplateRenderer templateRenderer,
            NotificationService notificationService
    ) {
        this.configRepository = configRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.executionRepository = executionRepository;
        this.schedulerService = schedulerService;
        this.cartRepository = cartRepository;
        this.jsonUtils = jsonUtils;
        this.idGenerator = idGenerator;
        this.clock = clock;
        this.templateRenderer = templateRenderer;
        this.notificationService = notificationService;
    }

    @Transactional
    public CampaignConfigEntity createConfig(CampaignDtos.CreateCampaignConfigRequest request) {
        configRepository.findByCampaignTypeAndStatus(request.campaignType(), CampaignConfigStatus.ACTIVE)
                .ifPresent(existing -> { throw new ConflictException("Active campaign config already exists for " + request.campaignType()); });
        List<CampaignMilestoneConfig> milestones = request.milestones().stream()
                .map(this::toConfig)
                .sorted(Comparator.comparingInt(CampaignMilestoneConfig::sequenceNumber))
                .toList();
        validateMilestones(milestones);
        Instant now = Instant.now(clock);
        CampaignConfigEntity entity = new CampaignConfigEntity();
        entity.setId(idGenerator.nextId());
        entity.setCampaignType(request.campaignType());
        entity.setName(request.name());
        entity.setStatus(CampaignConfigStatus.ACTIVE);
        entity.setVersion(1);
        entity.setMilestonesJson(jsonUtils.toJson(milestones));
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return configRepository.save(entity);
    }

    public List<CampaignConfigEntity> listConfigs() {
        return configRepository.findAll();
    }

    public CampaignConfigEntity getConfig(String id) {
        return configRepository.findById(id).orElseThrow(() -> new NotFoundException("Campaign config not found: " + id));
    }

    public CampaignConfigEntity getActiveConfig(CampaignType campaignType) {
        return configRepository.findByCampaignTypeAndStatus(campaignType, CampaignConfigStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Active campaign config not found for " + campaignType));
    }

    @Transactional
    public CampaignEnrollmentEntity enroll(CampaignType campaignType, SubjectType subjectType, String subjectId, String userId, Instant enrolledAt) {
        enrollmentRepository.findBySubjectTypeAndSubjectIdAndStatus(subjectType, subjectId, EnrollmentStatus.ACTIVE)
                .ifPresent(existing -> { throw new ConflictException("Active enrollment already exists for subject " + subjectType + ":" + subjectId); });
        CampaignConfigEntity config = getActiveConfig(campaignType);
        Instant now = Instant.now(clock);
        CampaignEnrollmentEntity enrollment = new CampaignEnrollmentEntity();
        enrollment.setId(idGenerator.nextId());
        enrollment.setCampaignConfigId(config.getId());
        enrollment.setCampaignType(campaignType);
        enrollment.setSubjectType(subjectType);
        enrollment.setSubjectId(subjectId);
        enrollment.setUserId(userId);
        enrollment.setEnrolledAt(enrolledAt);
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setCreatedAt(now);
        enrollment.setUpdatedAt(now);
        CampaignEnrollmentEntity saved = enrollmentRepository.save(enrollment);
        scheduleNextMilestone(saved, 0);
        return saved;
    }

    @Transactional
    public CampaignEnrollmentEntity cancelEnrollment(String enrollmentId, String reason) {
        CampaignEnrollmentEntity enrollment = getEnrollment(enrollmentId);
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            return enrollment;
        }
        executionRepository.findByEnrollmentIdAndStatus(enrollmentId, MilestoneExecutionStatus.SCHEDULED)
                .ifPresent(execution -> {
                    schedulerService.cancel(execution.getScheduleId());
                    execution.setStatus(MilestoneExecutionStatus.CANCELLED);
                    execution.setUpdatedAt(Instant.now(clock));
                    executionRepository.save(execution);
                });
        enrollment.setStatus(EnrollmentStatus.CANCELLED);
        enrollment.setCancellationReason(reason);
        enrollment.setUpdatedAt(Instant.now(clock));
        return enrollmentRepository.save(enrollment);
    }

    @Transactional
    public void handleMilestoneDue(String enrollmentId, String milestoneId) {
        CampaignEnrollmentEntity enrollment = getEnrollment(enrollmentId);
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            return;
        }
        CampaignMilestoneExecutionEntity execution = executionRepository.findByEnrollmentIdAndMilestoneId(enrollmentId, milestoneId)
                .orElseThrow(() -> new NotFoundException("Milestone execution not found"));
        if (execution.getStatus() != MilestoneExecutionStatus.SCHEDULED) {
            return;
        }
        CampaignMilestoneConfig milestone = findMilestone(enrollment.getCampaignConfigId(), milestoneId);
        CartEntity cart = cartRepository.findById(enrollment.getSubjectId())
                .orElseThrow(() -> new NotFoundException("Cart not found for enrollment: " + enrollment.getSubjectId()));
        List<CartItem> items = jsonUtils.fromJson(cart.getItemsJson(), CART_ITEMS);
        String subject = templateRenderer.render(milestone.templateSubject(), enrollment.getUserId(), enrollment.getSubjectId(), items);
        String body = templateRenderer.render(milestone.templateBody(), enrollment.getUserId(), enrollment.getSubjectId(), items);
        notificationService.simulateSend(milestone.channel(), enrollment.getUserId(), enrollment.getSubjectId(), enrollmentId, milestoneId, subject, body);
        Instant now = Instant.now(clock);
        execution.setStatus(MilestoneExecutionStatus.FIRED);
        execution.setFiredAt(now);
        execution.setUpdatedAt(now);
        executionRepository.save(execution);
        boolean scheduledNext = scheduleNextMilestone(enrollment, execution.getSequenceNumber());
        if (!scheduledNext) {
            enrollment.setStatus(EnrollmentStatus.COMPLETED);
            enrollment.setCompletedAt(now);
            enrollment.setUpdatedAt(now);
            enrollmentRepository.save(enrollment);
        }
    }

    public List<CampaignEnrollmentEntity> listEnrollments(SubjectType subjectType, String subjectId) {
        if (subjectType != null && subjectId != null) {
            return enrollmentRepository.findBySubjectTypeAndSubjectId(subjectType, subjectId);
        }
        return enrollmentRepository.findAll();
    }

    public CampaignEnrollmentEntity getEnrollment(String id) {
        return enrollmentRepository.findById(id).orElseThrow(() -> new NotFoundException("Enrollment not found: " + id));
    }

    public List<CampaignMilestoneExecutionEntity> listExecutions(String enrollmentId) {
        if (enrollmentId != null) {
            return executionRepository.findByEnrollmentId(enrollmentId);
        }
        return executionRepository.findAll();
    }

    public CampaignDtos.CampaignConfigResponse toResponse(CampaignConfigEntity entity) {
        return new CampaignDtos.CampaignConfigResponse(
                entity.getId(),
                entity.getCampaignType(),
                entity.getName(),
                entity.getStatus(),
                entity.getVersion(),
                readMilestones(entity).stream().map(this::toResponse).toList(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    public CampaignDtos.EnrollmentResponse toResponse(CampaignEnrollmentEntity entity) {
        return new CampaignDtos.EnrollmentResponse(
                entity.getId(),
                entity.getCampaignConfigId(),
                entity.getCampaignType(),
                entity.getSubjectType(),
                entity.getSubjectId(),
                entity.getUserId(),
                entity.getEnrolledAt(),
                entity.getStatus(),
                entity.getCancellationReason(),
                entity.getCompletedAt()
        );
    }

    public CampaignDtos.MilestoneExecutionResponse toResponse(CampaignMilestoneExecutionEntity entity) {
        return new CampaignDtos.MilestoneExecutionResponse(
                entity.getId(),
                entity.getEnrollmentId(),
                entity.getMilestoneId(),
                entity.getSequenceNumber(),
                entity.getScheduleId(),
                entity.getScheduledAt(),
                entity.getStatus(),
                entity.getFiredAt(),
                entity.getFailureReason()
        );
    }

    private boolean scheduleNextMilestone(CampaignEnrollmentEntity enrollment, int afterSequenceNumber) {
        List<CampaignMilestoneConfig> milestones = readMilestones(getConfig(enrollment.getCampaignConfigId()));
        return milestones.stream()
                .filter(CampaignMilestoneConfig::active)
                .filter(milestone -> milestone.sequenceNumber() > afterSequenceNumber)
                .min(Comparator.comparingInt(CampaignMilestoneConfig::sequenceNumber))
                .map(milestone -> {
                    Instant now = Instant.now(clock);
                    Instant target = enrollment.getEnrolledAt().plus(milestone.delayFromEnrollment());
                    Instant scheduledAt = target.isBefore(now) ? now : target;
                    ScheduledEventEntity schedule = schedulerService.create(
                            scheduledAt,
                            MILESTONE_DUE_CALLBACK,
                            jsonUtils.toJsonNode(Map.of("enrollmentId", enrollment.getId(), "milestoneId", milestone.milestoneId()))
                    );
                    CampaignMilestoneExecutionEntity execution = new CampaignMilestoneExecutionEntity();
                    execution.setId(idGenerator.nextId());
                    execution.setEnrollmentId(enrollment.getId());
                    execution.setMilestoneId(milestone.milestoneId());
                    execution.setSequenceNumber(milestone.sequenceNumber());
                    execution.setScheduleId(schedule.getId());
                    execution.setScheduledAt(scheduledAt);
                    execution.setStatus(MilestoneExecutionStatus.SCHEDULED);
                    execution.setCreatedAt(now);
                    execution.setUpdatedAt(now);
                    executionRepository.save(execution);
                    return true;
                })
                .orElse(false);
    }

    private CampaignMilestoneConfig findMilestone(String configId, String milestoneId) {
        return readMilestones(getConfig(configId)).stream()
                .filter(milestone -> milestone.milestoneId().equals(milestoneId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Milestone config not found: " + milestoneId));
    }

    private List<CampaignMilestoneConfig> readMilestones(CampaignConfigEntity config) {
        return jsonUtils.fromJson(config.getMilestonesJson(), MILESTONE_LIST);
    }

    private CampaignMilestoneConfig toConfig(CampaignDtos.CampaignMilestoneConfigRequest request) {
        Duration delay = Duration.parse(request.delayDuration());
        if (delay.isZero() || delay.isNegative()) {
            throw new IllegalArgumentException("delayDuration must be positive");
        }
        return new CampaignMilestoneConfig(
                request.milestoneId() == null || request.milestoneId().isBlank() ? idGenerator.nextId() : request.milestoneId(),
                request.sequenceNumber(),
                delay,
                request.channel(),
                request.templateSubject(),
                request.templateBody(),
                request.active()
        );
    }

    private void validateMilestones(List<CampaignMilestoneConfig> milestones) {
        if (milestones.isEmpty()) {
            throw new IllegalArgumentException("Campaign must contain at least one milestone");
        }
        long uniqueIds = milestones.stream().map(CampaignMilestoneConfig::milestoneId).distinct().count();
        long uniqueSequences = milestones.stream().map(CampaignMilestoneConfig::sequenceNumber).distinct().count();
        if (uniqueIds != milestones.size()) {
            throw new IllegalArgumentException("Milestone IDs must be unique");
        }
        if (uniqueSequences != milestones.size()) {
            throw new IllegalArgumentException("Milestone sequence numbers must be unique");
        }
    }

    private CampaignDtos.CampaignMilestoneConfigResponse toResponse(CampaignMilestoneConfig milestone) {
        return new CampaignDtos.CampaignMilestoneConfigResponse(
                milestone.milestoneId(),
                milestone.sequenceNumber(),
                milestone.delayFromEnrollment().toString(),
                milestone.channel(),
                milestone.templateSubject(),
                milestone.templateBody(),
                milestone.active()
        );
    }
}
