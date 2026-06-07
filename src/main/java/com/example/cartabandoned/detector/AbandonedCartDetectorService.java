package com.example.cartabandoned.detector;

import com.example.cartabandoned.campaign.CampaignEnrollmentEntity;
import com.example.cartabandoned.campaign.CampaignOrchestrationService;
import com.example.cartabandoned.campaign.CampaignType;
import com.example.cartabandoned.campaign.SubjectType;
import com.example.cartabandoned.cart.CartEntity;
import com.example.cartabandoned.cart.CartItem;
import com.example.cartabandoned.cart.CartRepository;
import com.example.cartabandoned.cart.CartStatus;
import com.example.cartabandoned.common.IdGenerator;
import com.example.cartabandoned.common.JsonUtils;
import com.example.cartabandoned.scheduler.ScheduledEventEntity;
import com.example.cartabandoned.scheduler.SchedulerService;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class AbandonedCartDetectorService {
    public static final String ABANDONMENT_CHECK_CALLBACK = "/detector/callbacks/abandonment-check";
    private static final TypeReference<List<CartItem>> CART_ITEMS = new TypeReference<>() {};

    private final CartRepository cartRepository;
    private final AbandonmentCheckScheduleRepository scheduleReferenceRepository;
    private final CartRecoveryMappingRepository mappingRepository;
    private final SchedulerService schedulerService;
    private final CampaignOrchestrationService campaignOrchestrationService;
    private final AbandonedCartProperties properties;
    private final JsonUtils jsonUtils;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public AbandonedCartDetectorService(
            CartRepository cartRepository,
            AbandonmentCheckScheduleRepository scheduleReferenceRepository,
            CartRecoveryMappingRepository mappingRepository,
            SchedulerService schedulerService,
            CampaignOrchestrationService campaignOrchestrationService,
            AbandonedCartProperties properties,
            JsonUtils jsonUtils,
            IdGenerator idGenerator,
            Clock clock
    ) {
        this.cartRepository = cartRepository;
        this.scheduleReferenceRepository = scheduleReferenceRepository;
        this.mappingRepository = mappingRepository;
        this.schedulerService = schedulerService;
        this.campaignOrchestrationService = campaignOrchestrationService;
        this.properties = properties;
        this.jsonUtils = jsonUtils;
        this.idGenerator = idGenerator;
        this.clock = clock;
    }

    @Transactional
    public void onCartChanged(String cartId, Instant lastUpdatedAt) {
        cancelCurrentCheck(cartId);
        ScheduledEventEntity schedule = schedulerService.create(
                lastUpdatedAt.plus(properties.inactivityDuration()),
                ABANDONMENT_CHECK_CALLBACK,
                jsonUtils.toJsonNode(Map.of("cartId", cartId, "expectedLastUpdatedAt", lastUpdatedAt.toString()))
        );
        Instant now = Instant.now(clock);
        AbandonmentCheckScheduleEntity reference = new AbandonmentCheckScheduleEntity();
        reference.setId(idGenerator.nextId());
        reference.setCartId(cartId);
        reference.setScheduleId(schedule.getId());
        reference.setExpectedLastUpdatedAt(lastUpdatedAt);
        reference.setStatus(ScheduleReferenceStatus.SCHEDULED);
        reference.setCreatedAt(now);
        reference.setUpdatedAt(now);
        scheduleReferenceRepository.save(reference);
    }

    @Transactional
    public void onCartClosed(String cartId, String reason) {
        cancelCurrentCheck(cartId);
        mappingRepository.findByCartIdAndStatus(cartId, RecoveryMappingStatus.ACTIVE).ifPresent(mapping -> {
            campaignOrchestrationService.cancelEnrollment(mapping.getCampaignEnrollmentId(), reason);
            mapping.setStatus(RecoveryMappingStatus.CANCELLED);
            mapping.setUpdatedAt(Instant.now(clock));
            mappingRepository.save(mapping);
        });
    }

    @Transactional
    public void handleAbandonmentCheck(String cartId, Instant expectedLastUpdatedAt) {
        scheduleReferenceRepository.findFirstByCartIdAndStatusOrderByCreatedAtDesc(cartId, ScheduleReferenceStatus.SCHEDULED)
                .ifPresent(reference -> {
                    reference.setStatus(ScheduleReferenceStatus.FIRED);
                    reference.setUpdatedAt(Instant.now(clock));
                    scheduleReferenceRepository.save(reference);
                });
        CartEntity cart = cartRepository.findById(cartId).orElse(null);
        if (cart == null || cart.getStatus() != CartStatus.ACTIVE) {
            return;
        }
        if (!cart.getLastUpdatedAt().equals(expectedLastUpdatedAt)) {
            return;
        }
        List<CartItem> items = jsonUtils.fromJson(cart.getItemsJson(), CART_ITEMS);
        if (items.isEmpty()) {
            return;
        }
        if (mappingRepository.findByCartIdAndStatus(cartId, RecoveryMappingStatus.ACTIVE).isPresent()) {
            return;
        }
        CampaignEnrollmentEntity enrollment = campaignOrchestrationService.enroll(
                CampaignType.ABANDONED_CART_RECOVERY,
                SubjectType.CART,
                cart.getId(),
                cart.getUserId(),
                expectedLastUpdatedAt
        );
        Instant now = Instant.now(clock);
        CartRecoveryMappingEntity mapping = new CartRecoveryMappingEntity();
        mapping.setId(idGenerator.nextId());
        mapping.setCartId(cartId);
        mapping.setCampaignEnrollmentId(enrollment.getId());
        mapping.setStatus(RecoveryMappingStatus.ACTIVE);
        mapping.setCreatedAt(now);
        mapping.setUpdatedAt(now);
        mappingRepository.save(mapping);
    }

    public List<AbandonmentCheckScheduleEntity> listChecks() {
        return scheduleReferenceRepository.findAll();
    }

    public List<CartRecoveryMappingEntity> listMappings() {
        return mappingRepository.findAll();
    }

    public DetectorDtos.AbandonmentCheckScheduleResponse toResponse(AbandonmentCheckScheduleEntity entity) {
        return new DetectorDtos.AbandonmentCheckScheduleResponse(
                entity.getId(),
                entity.getCartId(),
                entity.getScheduleId(),
                entity.getExpectedLastUpdatedAt(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    public DetectorDtos.CartRecoveryMappingResponse toResponse(CartRecoveryMappingEntity entity) {
        return new DetectorDtos.CartRecoveryMappingResponse(
                entity.getId(),
                entity.getCartId(),
                entity.getCampaignEnrollmentId(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private void cancelCurrentCheck(String cartId) {
        scheduleReferenceRepository.findFirstByCartIdAndStatusOrderByCreatedAtDesc(cartId, ScheduleReferenceStatus.SCHEDULED)
                .ifPresent(reference -> {
                    schedulerService.cancel(reference.getScheduleId());
                    reference.setStatus(ScheduleReferenceStatus.CANCELLED);
                    reference.setUpdatedAt(Instant.now(clock));
                    scheduleReferenceRepository.save(reference);
                });
    }
}
