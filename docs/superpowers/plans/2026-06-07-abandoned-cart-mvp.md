# Abandoned Cart MVP Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a Spring Boot + H2 MVP that detects abandoned carts, schedules generic callback events, enrolls eligible carts into a campaign journey, progresses milestones sequentially, and logs simulated personalized recovery communications.

**Architecture:** Implement a modular monolith with packages matching the HLD boundaries: cart, detector, campaign, scheduler, and notification. The MVP uses direct in-process service calls instead of Kafka, a generic scheduler table with opaque JSON payloads, and explicit `process-due?asOf=...` calls for deterministic demos.

**Tech Stack:** Java 17, Maven, Spring Boot Web, Spring Data JPA, H2, Bean Validation, Jackson, JUnit/Spring Boot Test.

---

## Reference Docs

- Requirements: `docs/requirements.md`
- Checkpoint: `docs/checkpoint.md`
- Architecture diagram: `diagrams/abandoned-cart-architecture.mmd`

The current workspace is not a git repository. Do not include commit steps unless a later session initializes git.

## File Structure

Create this project structure:

```text
pom.xml
README.md
src/main/java/com/example/cartabandoned/CartAbandonedApplication.java
src/main/java/com/example/cartabandoned/common/
src/main/java/com/example/cartabandoned/cart/
src/main/java/com/example/cartabandoned/detector/
src/main/java/com/example/cartabandoned/campaign/
src/main/java/com/example/cartabandoned/scheduler/
src/main/java/com/example/cartabandoned/notification/
src/main/resources/application.yml
src/test/java/com/example/cartabandoned/
```

Use DTOs at controller boundaries. Do not expose JPA entities directly.

## Task 1: Bootstrap Spring Boot Project

**Files:**
- Create: `pom.xml`
- Create: `src/main/java/com/example/cartabandoned/CartAbandonedApplication.java`
- Create: `src/main/resources/application.yml`

- [ ] Create `pom.xml` with Java 17, Spring Boot parent, and dependencies: `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `h2`, `spring-boot-starter-test`.
- [ ] Create `CartAbandonedApplication` with standard `SpringApplication.run(...)`.
- [ ] Configure H2 and JPA in `application.yml`:

```yaml
spring:
  datasource:
    url: jdbc:h2:file:./data/cart-abandoned;MODE=PostgreSQL;DATABASE_TO_UPPER=false
    driver-class-name: org.h2.Driver
    username: sa
    password:
  h2:
    console:
      enabled: true
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
    properties:
      hibernate:
        format_sql: true

abandoned-cart:
  inactivity-duration: PT30M
```

- [ ] Run `mvn test`.
- [ ] Expected: build succeeds with no tests or generated context test only.

## Task 2: Common Infrastructure

**Files:**
- Create: `src/main/java/com/example/cartabandoned/common/ApiError.java`
- Create: `src/main/java/com/example/cartabandoned/common/GlobalExceptionHandler.java`
- Create: `src/main/java/com/example/cartabandoned/common/ClockConfig.java`
- Create: `src/main/java/com/example/cartabandoned/common/IdGenerator.java`
- Create: `src/main/java/com/example/cartabandoned/common/JsonUtils.java`

- [ ] Create `ApiError(String error, String message)`.
- [ ] Create `GlobalExceptionHandler` returning:

```json
{
  "error": "VALIDATION_FAILED",
  "message": "Cart must contain at least one item"
}
```

- [ ] Map validation errors to `400`, missing resources to `404`, invalid state/conflict to `409`, and unexpected failures to `500`.
- [ ] Create `ClockConfig` exposing `Clock.systemUTC()`.
- [ ] Create `IdGenerator` using `UUID.randomUUID().toString()`.
- [ ] Create `JsonUtils` wrapping Jackson `ObjectMapper` for JSON string serialization/deserialization.
- [ ] Run `mvn test`.

## Task 3: Cart Domain

**Files:**
- Create: `src/main/java/com/example/cartabandoned/cart/CartStatus.java`
- Create: `src/main/java/com/example/cartabandoned/cart/CartItem.java`
- Create: `src/main/java/com/example/cartabandoned/cart/CartEntity.java`
- Create: `src/main/java/com/example/cartabandoned/cart/CartRepository.java`
- Create: `src/main/java/com/example/cartabandoned/cart/CartDtos.java`
- Create: `src/main/java/com/example/cartabandoned/cart/CartService.java`
- Create: `src/main/java/com/example/cartabandoned/cart/CartController.java`
- Test: `src/test/java/com/example/cartabandoned/cart/CartServiceTest.java`

- [ ] Implement `CartStatus { ACTIVE, CHECKED_OUT, EMPTIED }`.
- [ ] Implement `CartItem(sku, name, quantity, unitPrice)` as a DTO/value object.
- [ ] Implement `CartEntity` with `id`, `userId`, `status`, `itemsJson`, `createdAt`, `lastUpdatedAt`.
- [ ] Implement `CartRepository extends JpaRepository<CartEntity, String>`.
- [ ] Implement DTOs: `CreateCartRequest`, `UpdateCartItemsRequest`, `CartResponse`, `CartItemDto`.
- [ ] Implement `CartService` APIs:
  - `createCart(CreateCartRequest)`
  - `getCart(String cartId)`
  - `listCarts()`
  - `replaceItems(String cartId, UpdateCartItemsRequest)`
  - `checkout(String cartId)`
- [ ] Validation rules:
  - `userId` required.
  - Create requires at least one item.
  - Item `sku` and `name` required.
  - `quantity > 0`.
  - `unitPrice >= 0`.
  - Cannot update or checkout non-`ACTIVE` cart.
  - Empty item replacement sets status `EMPTIED`.
- [ ] Temporarily keep detector integration as a no-op interface/stub if detector package is not implemented yet; Task 7 wires real behavior.
- [ ] Implement controller endpoints:

```http
POST /carts
GET /carts
GET /carts/{cartId}
PUT /carts/{cartId}/items
POST /carts/{cartId}/checkout
```

- [ ] Test cart create, item replacement, empty cart, checkout, and invalid state errors.
- [ ] Run `mvn test`.

## Task 4: Generic Scheduler

**Files:**
- Create: `src/main/java/com/example/cartabandoned/scheduler/ScheduledEventStatus.java`
- Create: `src/main/java/com/example/cartabandoned/scheduler/ScheduledEventEntity.java`
- Create: `src/main/java/com/example/cartabandoned/scheduler/ScheduledEventRepository.java`
- Create: `src/main/java/com/example/cartabandoned/scheduler/SchedulerDtos.java`
- Create: `src/main/java/com/example/cartabandoned/scheduler/ScheduleCallbackHandler.java`
- Create: `src/main/java/com/example/cartabandoned/scheduler/ScheduleCallbackRegistry.java`
- Create: `src/main/java/com/example/cartabandoned/scheduler/SchedulerService.java`
- Create: `src/main/java/com/example/cartabandoned/scheduler/SchedulerController.java`
- Test: `src/test/java/com/example/cartabandoned/scheduler/SchedulerServiceTest.java`

- [ ] Implement `ScheduledEventStatus { SCHEDULED, FIRED, CANCELLED, FAILED }`.
- [ ] Implement `ScheduledEventEntity` fields:
  - `id`
  - `scheduledAt`
  - `callbackUrl`
  - `payloadJson`
  - `status`
  - `failureReason`
  - `createdAt`
  - `updatedAt`
- [ ] Implement repository query for due events: `status = SCHEDULED AND scheduledAt <= :asOf`.
- [ ] Implement generic CRUD:
  - create schedule
  - read schedule
  - list schedules
  - update schedule only when `SCHEDULED`
  - cancel schedule by marking `CANCELLED`
- [ ] Implement `ScheduleCallbackHandler`:

```java
public interface ScheduleCallbackHandler {
    String callbackUrl();
    void handle(JsonNode payload);
}
```

- [ ] Implement `ScheduleCallbackRegistry` mapping `callbackUrl` to handler.
- [ ] Implement `processDue(Instant asOf)`:
  - Find due `SCHEDULED` events.
  - Dispatch to callback handler by `callbackUrl`.
  - Mark `FIRED` on success.
  - Mark `FAILED` with `failureReason` on exception.
- [ ] Implement controller endpoints:

```http
POST /scheduler/schedules
GET /scheduler/schedules
GET /scheduler/schedules/{scheduleId}
PUT /scheduler/schedules/{scheduleId}
DELETE /scheduler/schedules/{scheduleId}
POST /scheduler/schedules/process-due?asOf=2026-06-07T10:00:30Z
```

- [ ] Test create/read/update/cancel/process-due success/process-due failure.
- [ ] Run `mvn test`.

## Task 5: Campaign Configuration and Enrollment

**Files:**
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignEnums.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignMilestoneConfig.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignConfigEntity.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignConfigRepository.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignEnrollmentEntity.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignEnrollmentRepository.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignDtos.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignOrchestrationService.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignOrchestrationController.java`
- Test: `src/test/java/com/example/cartabandoned/campaign/CampaignConfigServiceTest.java`

- [ ] Implement enums:
  - `CampaignConfigStatus { ACTIVE, INACTIVE }`
  - `CampaignType { ABANDONED_CART_RECOVERY }`
  - `SubjectType { CART }`
  - `Channel { EMAIL }`
  - `EnrollmentStatus { ACTIVE, CANCELLED, COMPLETED }`
- [ ] Implement `CampaignMilestoneConfig` with `milestoneId`, `sequenceNumber`, `delayFromEnrollment`, `channel`, `templateSubject`, `templateBody`, `active`.
- [ ] Store milestones as JSON in `CampaignConfigEntity.milestonesJson`.
- [ ] Implement `CampaignConfigEntity` with `id`, `campaignType`, `name`, `status`, `version`, `milestonesJson`, `createdAt`, `updatedAt`.
- [ ] Implement `CampaignEnrollmentEntity` with `id`, `campaignConfigId`, `campaignType`, `subjectType`, `subjectId`, `userId`, `enrolledAt`, `status`, `cancellationReason`, `completedAt`, `createdAt`, `updatedAt`.
- [ ] Implement `POST /campaign-configs`:
  - Request excludes status.
  - System sets `ACTIVE`.
  - System sets `version = 1`.
  - Reject active duplicate by `campaignType` with `409`.
- [ ] Implement read APIs:

```http
GET /campaign-configs
GET /campaign-configs/{id}
GET /campaign-configs/active?campaignType=ABANDONED_CART_RECOVERY
GET /campaign/enrollments
GET /campaign/enrollments/{id}
GET /campaign/enrollments?subjectType=CART&subjectId=cart-123
POST /campaign/enrollments/{id}/cancel
```

- [ ] Do not expose `POST /campaign/enrollments`.
- [ ] Test create config, reject duplicate active config, read active config, and enrollment query methods.
- [ ] Run `mvn test`.

## Task 6: Campaign Milestone Progression and Notification Simulation

**Files:**
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignMilestoneExecutionEntity.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignMilestoneExecutionRepository.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/TemplateRenderer.java`
- Create: `src/main/java/com/example/cartabandoned/campaign/CampaignMilestoneDueCallbackHandler.java`
- Create: `src/main/java/com/example/cartabandoned/notification/NotificationService.java`
- Test: `src/test/java/com/example/cartabandoned/campaign/CampaignOrchestrationServiceTest.java`
- Test: `src/test/java/com/example/cartabandoned/campaign/TemplateRendererTest.java`

- [ ] Implement `MilestoneExecutionStatus { SCHEDULED, FIRED, CANCELLED, FAILED }`.
- [ ] Implement `CampaignMilestoneExecutionEntity` with `id`, `enrollmentId`, `milestoneId`, `sequenceNumber`, `scheduleId`, `scheduledAt`, `status`, `firedAt`, `failureReason`, `createdAt`, `updatedAt`.
- [ ] Implement `CampaignOrchestrationService.enroll(...)` as internal service method only:
  - Find active campaign config by campaign type.
  - Create `CampaignEnrollmentEntity`.
  - Schedule only first active milestone.
  - Create one `CampaignMilestoneExecutionEntity` in `SCHEDULED`.
  - Store Scheduler `scheduleId`.
- [ ] Schedule milestone callback with:

```json
{
  "enrollmentId": "enr-123",
  "milestoneId": "m1"
}
```

- [ ] Implement `POST /campaign/callbacks/milestone-due` and `CampaignMilestoneDueCallbackHandler`.
- [ ] On milestone callback:
  - Load enrollment.
  - Verify enrollment is `ACTIVE`.
  - Load scheduled execution by enrollment and milestone.
  - Fetch milestone config from enrollment’s `campaignConfigId`.
  - Fetch latest cart details for `subjectType = CART`.
  - Render template.
  - Call `NotificationService.simulateSend(...)`.
  - Mark execution `FIRED`.
  - Schedule next active milestone, or mark enrollment `COMPLETED` if no next milestone exists.
- [ ] Implement `TemplateRenderer` placeholders:
  - `{{userId}}`
  - `{{cartId}}`
  - `{{itemCount}}`
  - `{{itemNames}}`
  - `{{cartValue}}`
- [ ] Unknown placeholders remain unchanged.
- [ ] `NotificationService.simulateSend(...)` logs channel, userId, cartId, enrollmentId, milestoneId, rendered subject, and rendered body.
- [ ] Test first milestone only scheduled at enrollment.
- [ ] Test first milestone firing schedules second milestone.
- [ ] Test final milestone firing completes enrollment.
- [ ] Run `mvn test`.

## Task 7: Abandoned Cart Detector

**Files:**
- Create: `src/main/java/com/example/cartabandoned/detector/RecoveryMappingStatus.java`
- Create: `src/main/java/com/example/cartabandoned/detector/ScheduleReferenceStatus.java`
- Create: `src/main/java/com/example/cartabandoned/detector/CartRecoveryMappingEntity.java`
- Create: `src/main/java/com/example/cartabandoned/detector/CartRecoveryMappingRepository.java`
- Create: `src/main/java/com/example/cartabandoned/detector/AbandonmentCheckScheduleEntity.java`
- Create: `src/main/java/com/example/cartabandoned/detector/AbandonmentCheckScheduleRepository.java`
- Create: `src/main/java/com/example/cartabandoned/detector/DetectorDtos.java`
- Create: `src/main/java/com/example/cartabandoned/detector/AbandonedCartProperties.java`
- Create: `src/main/java/com/example/cartabandoned/detector/AbandonedCartDetectorService.java`
- Create: `src/main/java/com/example/cartabandoned/detector/DetectorAbandonmentCheckCallbackHandler.java`
- Create: `src/main/java/com/example/cartabandoned/detector/AbandonedCartDetectorController.java`
- Test: `src/test/java/com/example/cartabandoned/detector/AbandonedCartDetectorServiceTest.java`

- [ ] Implement properties:

```java
@ConfigurationProperties(prefix = "abandoned-cart")
public record AbandonedCartProperties(Duration inactivityDuration) {}
```

- [ ] Implement `RecoveryMappingStatus { ACTIVE, CANCELLED, COMPLETED }`.
- [ ] Implement `ScheduleReferenceStatus { SCHEDULED, FIRED, CANCELLED, FAILED }`.
- [ ] Implement `CartRecoveryMappingEntity` and `AbandonmentCheckScheduleEntity`.
- [ ] Implement internal methods:
  - `onCartChanged(String cartId, Instant lastUpdatedAt)`
  - `onCartClosed(String cartId, String reason)`
- [ ] `onCartChanged`:
  - Cancel previous scheduled abandonment check for same cart if status `SCHEDULED`.
  - Create Scheduler event at `lastUpdatedAt + inactivityDuration`.
  - Callback URL: `/detector/callbacks/abandonment-check`.
  - Payload includes `cartId` and `expectedLastUpdatedAt`.
  - Store `AbandonmentCheckScheduleEntity`.
- [ ] `onCartClosed`:
  - Cancel scheduled abandonment check if present.
  - If active recovery mapping exists, call Campaign Orchestration cancel.
  - Mark mapping `CANCELLED`.
- [ ] Detector callback:
  - Fetch live cart.
  - No-op if missing, checked out, emptied, empty, or has newer `lastUpdatedAt`.
  - If eligible, call `CampaignOrchestrationService.enroll(...)`.
  - Store `CartRecoveryMappingEntity`.
  - Mark check reference `FIRED`.
- [ ] Implement endpoints:

```http
GET /detector/abandonment-checks
GET /detector/mappings
POST /detector/callbacks/abandonment-check
```

- [ ] Wire `CartService` to call real detector service.
- [ ] Test cart change schedules check, cart update cancels previous check, stale callback no-ops, eligible callback enrolls campaign, checkout/empty cancels enrollment.
- [ ] Run `mvn test`.

## Task 8: End-to-End REST Integration Tests

**Files:**
- Create: `src/test/java/com/example/cartabandoned/AbandonedCartEndToEndTest.java`

- [ ] Use `@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)`.
- [ ] Configure fixed test property: `abandoned-cart.inactivity-duration=PT10S`.
- [ ] Test happy path:
  - Create campaign config with two milestones `PT5S` and `PT15S`.
  - Create cart.
  - Assert one abandonment check schedule exists.
  - Process due schedules after abandonment check time.
  - Assert enrollment exists and first milestone execution is `SCHEDULED`.
  - Process due schedules after first milestone.
  - Assert first execution `FIRED` and second execution `SCHEDULED`.
  - Process due schedules after second milestone.
  - Assert enrollment `COMPLETED`.
- [ ] Test cancellation path:
  - Create campaign and cart.
  - Process abandonment due to create enrollment and first milestone.
  - Checkout cart before milestone fires.
  - Assert enrollment `CANCELLED`.
  - Assert current milestone execution `CANCELLED`.
  - Assert scheduler event `CANCELLED`.
- [ ] Test cart update reschedule:
  - Create cart.
  - Update items before abandonment check fires.
  - Assert previous abandonment check schedule cancelled and new one scheduled.
- [ ] Run `mvn test`.

## Task 9: README Curl Demo

**Files:**
- Create: `README.md`

- [ ] Document prerequisites: Java 17 and Maven.
- [ ] Document run command:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments="--abandoned-cart.inactivity-duration=PT10S"
```

- [ ] Provide copy-pasteable curl commands for:
  - Create campaign config.
  - Create cart.
  - Inspect scheduler schedules.
  - Process abandonment check due schedule with explicit `asOf`.
  - Inspect enrollments.
  - Inspect milestone executions.
  - Process first milestone due schedule.
  - Process second milestone due schedule.
  - Verify logs show simulated notification subject/body.
  - Cancellation scenario via checkout.
- [ ] Include note that timestamps in examples can be copied from API responses and advanced manually in `asOf`.
- [ ] Include H2 console URL and DB path.
- [ ] Run the README flow manually and adjust commands if needed.

## Task 10: Final Verification

**Files:**
- All implementation files.

- [ ] Run:

```bash
mvn test
```

- [ ] Expected: all unit and integration tests pass.
- [ ] Run:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments="--abandoned-cart.inactivity-duration=PT10S"
```

- [ ] Execute README curl happy path.
- [ ] Verify:
  - Abandonment check schedule is created.
  - Campaign enrollment is created after due processing.
  - Only one milestone is scheduled at a time.
  - Each due milestone logs simulated notification subject/body.
  - Enrollment becomes `COMPLETED` after final milestone.
- [ ] Execute README cancellation path.
- [ ] Verify:
  - Checkout cancels active enrollment.
  - Current scheduled milestone is cancelled.
  - Scheduler event is cancelled.

## Plan Self-Review

- Production requirements are represented by HLD docs and checkpoint; MVP intentionally uses a modular monolith.
- Core assignment requirement is covered: determine abandonment and create persisted future personalized notification triggers.
- Scheduler is generic and does not know business trigger types.
- Campaign milestones are sequential, not all scheduled upfront.
- Campaign configs are immutable for MVP; config updates are out of scope.
- Notification send is simulated through logs; no Notification DB.
- Tests avoid real sleeps and use explicit `asOf`.
