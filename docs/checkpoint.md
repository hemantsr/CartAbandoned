# Abandoned Cart Recovery Checkpoint

## Current Stage

We have completed production-first requirement gathering and started MVP low-level design. The MVP is not implemented yet. The next step is to finish the MVP design and then create an implementation plan using `superpowers:writing-plans`.

## Production Requirements Status

- Business functional requirements and numeric non-functional requirements are documented in `docs/requirements.md`.
- Architecture diagram artifacts are available in `diagrams/abandoned-cart-architecture.mmd`, `.svg`, and `.png`.
- Production architecture remains event-driven: Cart Management publishes cart lifecycle events and Abandoned Cart Detector consumes them asynchronously.
- MVP may simplify production mechanics, but it should not redefine production service boundaries.

## HLD Decisions Locked

- Cart Management owns cart state and customer cart actions.
- Abandoned Cart Detector owns cart-specific abandonment detection.
- Campaign Orchestration owns generic campaign journeys and campaign enrollments.
- Scheduler is an independent generic service, not owned by Detector or Campaign.
- Notification Service is responsible for actual channel delivery in production, but MVP will not persist notification records.
- Template Manager and Experimentation Service exist in production HLD but are not separate MVP controllers.
- Campaign Orchestration remains generic by using `subjectType` and `subjectId`; for abandoned cart, `subjectType = CART` and `subjectId = cartId`.

## MVP Scope Decisions Locked

- Build one Spring Boot application with H2 DB as a modular monolith.
- Represent each major HLD service with a separate controller where useful.
- Include MVP controllers:
  - `CartController`
  - `AbandonedCartDetectorController`
  - `CampaignOrchestrationController`
  - `SchedulerController`
- Exclude MVP controllers:
  - `NotificationController`
  - `TemplateController`
  - `ExperimentController`
- Controllers are REST adapters only. Business logic belongs in service classes.
- Production uses cart lifecycle events; MVP uses direct in-process calls from `CartService` to `AbandonedCartDetectorService`.
- `CartService` must not call `DetectorController` directly.
- The MVP should demonstrate end-to-end abandoned cart detection, campaign enrollment, milestone scheduling, due callback processing, and simulated personalized communication generation.
- `NotificationService` exists as a service class only. `CampaignOrchestrationService` calls `NotificationService.simulateSend(...)`, which logs rendered subject/body.

## Scheduler LLD Decisions Locked

- Scheduler is generic and does not know cart, campaign, notification, or trigger type semantics.
- Scheduler stores generic scheduled events with:
  - `scheduleId`
  - `scheduledAt`
  - `callbackUrl`
  - `payloadJson`
  - `status`
  - `failureReason`
  - `createdAt`
  - `updatedAt`
- Scheduler exposes CRUD APIs for scheduled events.
- Clients pass arbitrary JSON payloads.
- Scheduler returns `scheduleId` when a schedule is created.
- Scheduler invokes the configured callback URL with the stored JSON payload when a schedule becomes due.
- Scheduler marks a schedule `FIRED` only after callback success.
- Scheduler marks a schedule `FAILED` when callback execution fails.
- MVP uses an explicit due-processing endpoint with an `asOf` timestamp for deterministic demos.
- MVP has no background scheduler thread.
- Due schedules fire only when caller invokes `POST /scheduler/schedules/process-due?asOf=<timestamp>`.
- Scheduler selects `status = SCHEDULED AND scheduledAt <= asOf`.
- Scheduler dispatches callbacks through an internal callback handler registry keyed by `callbackUrl`, not via localhost HTTP.

## Callback Contracts Locked

Detector callback:

```http
POST /detector/callbacks/abandonment-check
```

Payload:

```json
{
  "cartId": "cart-123",
  "expectedLastUpdatedAt": "2026-06-07T10:00:00Z"
}
```

Campaign callback:

```http
POST /campaign/callbacks/milestone-due
```

Payload:

```json
{
  "enrollmentId": "enr-123",
  "milestoneId": "ms-1"
}
```

Callback endpoints remain public as internal/demo APIs, but the main demo flow should use Scheduler `process-due`.

## Campaign State Decisions Locked

Campaign configuration state:

- `ACTIVE`
- `INACTIVE`

Campaign enrollment state:

- `ACTIVE`
- `CANCELLED`
- `COMPLETED`

Milestone execution state:

- `SCHEDULED`
- `FIRED`
- `CANCELLED`
- `FAILED`

Do not add `SUPPRESSED` in MVP unless preference/consent checks are implemented.

## Campaign Orchestration LLD Decisions Locked

- Campaign configs are immutable after creation, except status if future lifecycle APIs are added.
- MVP exposes only campaign config creation and read APIs; it does not expose update/version/activate/deactivate APIs.
- `POST /campaign-configs` creates version `1`, sets status to `ACTIVE`, and rejects creation with `409 Conflict` if an active config already exists for the same `campaignType`.
- Existing enrollments reference their original `campaign_config_id`.
- New enrollments use the currently active config for the campaign type.
- Enrollment is triggered by Abandoned Cart Detector, not by public API in the main flow.
- `POST /campaign/enrollments` is not exposed in MVP.
- At enrollment time, Campaign Orchestration schedules only the first active milestone.
- Only the currently scheduled milestone has a `campaign_milestone_execution` row.
- After a milestone fires successfully, Campaign Orchestration marks it `FIRED`, schedules the next active milestone, and creates the next execution row.
- When the last milestone fires, Campaign Orchestration marks the enrollment `COMPLETED`.
- If enrollment is cancelled, only the current scheduled milestone execution and scheduler event need cancellation.
- Milestone delay is measured from original `enrolledAt`.
- Scheduling formula: `scheduledAt = max(enrolledAt + milestone.delayDuration, now)`.
- Milestone config uses ISO-8601 duration strings such as `PT10S`, `PT30M`, `PT4H`, or `P3D`.

## MVP Schema Decisions Locked

Use one H2 database, with tables grouped logically by service boundary.

### Cart

```sql
carts(
  id varchar primary key,
  user_id varchar not null,
  status varchar not null, -- ACTIVE, CHECKED_OUT, EMPTIED
  items_json clob not null,
  last_updated_at timestamp not null,
  created_at timestamp not null
)
```

Cart stores only `userId`, not user profile or contact details. Cart items are embedded as JSON in `items_json` for MVP simplicity.

### Detector

```sql
cart_recovery_mappings(
  id varchar primary key,
  cart_id varchar not null unique,
  campaign_enrollment_id varchar not null,
  status varchar not null, -- ACTIVE, CANCELLED, COMPLETED
  created_at timestamp not null,
  updated_at timestamp not null
)

abandonment_check_schedules(
  id varchar primary key,
  cart_id varchar not null,
  schedule_id varchar not null,
  expected_last_updated_at timestamp not null,
  status varchar not null, -- SCHEDULED, FIRED, CANCELLED, FAILED
  created_at timestamp not null,
  updated_at timestamp not null
)
```

### Campaign Orchestration

```sql
campaign_configs(
  id varchar primary key,
  campaign_type varchar not null,
  name varchar not null,
  status varchar not null, -- ACTIVE, INACTIVE
  version int not null,
  milestones_json clob not null,
  created_at timestamp not null,
  updated_at timestamp not null
)

campaign_enrollments(
  id varchar primary key,
  campaign_config_id varchar not null,
  campaign_type varchar not null,
  subject_type varchar not null, -- CART
  subject_id varchar not null,
  user_id varchar not null,
  enrolled_at timestamp not null,
  status varchar not null, -- ACTIVE, CANCELLED, COMPLETED
  cancellation_reason varchar,
  completed_at timestamp,
  created_at timestamp not null,
  updated_at timestamp not null
)

campaign_milestone_executions(
  id varchar primary key,
  enrollment_id varchar not null,
  milestone_id varchar not null,
  sequence_number int not null,
  schedule_id varchar not null,
  scheduled_at timestamp not null,
  status varchar not null, -- SCHEDULED, FIRED, CANCELLED, FAILED
  fired_at timestamp,
  failure_reason varchar,
  created_at timestamp not null,
  updated_at timestamp not null
)
```

Campaign config and milestone config are stored together because both are configuration. Runtime campaign instances are stored as `campaign_enrollments`. Runtime milestone state is stored as `campaign_milestone_executions`, which stores `milestone_id` but does not duplicate template/config details.

### Scheduler

```sql
scheduled_events(
  id varchar primary key,
  scheduled_at timestamp not null,
  callback_url varchar not null,
  payload_json clob not null,
  status varchar not null, -- SCHEDULED, FIRED, CANCELLED, FAILED
  failure_reason varchar,
  created_at timestamp not null,
  updated_at timestamp not null
)
```

### Notification

- Do not create a Notification DB for MVP.
- Notification may be invoked outside campaign in production, so it should not be tightly modeled around campaign tables in this MVP.
- For demo visibility, `NotificationService.simulateSend(...)` logs rendered notification details.
- Do not store rendered subject/body in the database for MVP.

## MVP POJO Decisions Locked

```java
class Cart {
  String id;
  String userId;
  CartStatus status;
  List<CartItem> items;
  Instant lastUpdatedAt;
  Instant createdAt;
}

class CartItem {
  String sku;
  String name;
  int quantity;
  BigDecimal unitPrice;
}

class CampaignConfig {
  String id;
  CampaignType campaignType;
  String name;
  CampaignConfigStatus status;
  int version;
  List<CampaignMilestoneConfig> milestones;
  Instant createdAt;
  Instant updatedAt;
}

class CampaignMilestoneConfig {
  String milestoneId;
  int sequenceNumber;
  Duration delayFromEnrollment;
  Channel channel;
  String templateSubject;
  String templateBody;
  boolean active;
}

class CampaignEnrollment {
  String id;
  String campaignConfigId;
  CampaignType campaignType;
  SubjectType subjectType;
  String subjectId;
  String userId;
  Instant enrolledAt;
  EnrollmentStatus status;
  String cancellationReason;
  Instant completedAt;
  Instant createdAt;
  Instant updatedAt;
}

class CampaignMilestoneExecution {
  String id;
  String enrollmentId;
  String milestoneId;
  int sequenceNumber;
  String scheduleId;
  Instant scheduledAt;
  MilestoneExecutionStatus status;
  Instant firedAt;
  String failureReason;
  Instant createdAt;
  Instant updatedAt;
}

class ScheduledEvent {
  String id;
  Instant scheduledAt;
  String callbackUrl;
  String payloadJson;
  ScheduledEventStatus status;
  String failureReason;
  Instant createdAt;
  Instant updatedAt;
}

class CartRecoveryMapping {
  String id;
  String cartId;
  String campaignEnrollmentId;
  RecoveryMappingStatus status;
  Instant createdAt;
  Instant updatedAt;
}

class AbandonmentCheckSchedule {
  String id;
  String cartId;
  String scheduleId;
  Instant expectedLastUpdatedAt;
  ScheduleReferenceStatus status;
  Instant createdAt;
  Instant updatedAt;
}
```

Enums:

```java
enum CartStatus { ACTIVE, CHECKED_OUT, EMPTIED }
enum CampaignConfigStatus { ACTIVE, INACTIVE }
enum CampaignType { ABANDONED_CART_RECOVERY }
enum SubjectType { CART }
enum Channel { EMAIL }
enum EnrollmentStatus { ACTIVE, CANCELLED, COMPLETED }
enum MilestoneExecutionStatus { SCHEDULED, FIRED, CANCELLED, FAILED }
enum ScheduledEventStatus { SCHEDULED, FIRED, CANCELLED, FAILED }
enum RecoveryMappingStatus { ACTIVE, CANCELLED, COMPLETED }
enum ScheduleReferenceStatus { SCHEDULED, FIRED, CANCELLED, FAILED }
```

## REST API Surface Locked

### Cart

```http
POST /carts
GET /carts
GET /carts/{cartId}
PUT /carts/{cartId}/items
POST /carts/{cartId}/checkout
```

### Detector

```http
GET /detector/abandonment-checks
GET /detector/mappings
POST /detector/callbacks/abandonment-check
```

### Campaign

```http
POST /campaign-configs
GET /campaign-configs
GET /campaign-configs/{id}
GET /campaign-configs/active?campaignType=ABANDONED_CART_RECOVERY

GET /campaign/enrollments
GET /campaign/enrollments/{id}
GET /campaign/enrollments?subjectType=CART&subjectId=cart-123
POST /campaign/enrollments/{id}/cancel

GET /campaign/milestone-executions
GET /campaign/milestone-executions?enrollmentId=enr-123
POST /campaign/callbacks/milestone-due
```

### Scheduler

```http
POST /scheduler/schedules
GET /scheduler/schedules
GET /scheduler/schedules/{scheduleId}
PUT /scheduler/schedules/{scheduleId}
DELETE /scheduler/schedules/{scheduleId}
POST /scheduler/schedules/process-due?asOf=2026-06-07T10:00:30Z
```

Excluded APIs:

```http
POST /campaign/enrollments
NotificationController
TemplateController
ExperimentController
```

## Cart API Behavior Locked

- `POST /carts` creates an `ACTIVE` cart with at least one item and calls Detector cart-changed flow.
- `PUT /carts/{cartId}/items` replaces all cart items.
- Empty item list in `PUT /carts/{cartId}/items` marks cart `EMPTIED` and calls Detector cancellation flow.
- Non-empty item replacement keeps cart `ACTIVE`, updates `lastUpdatedAt`, and calls Detector cart-changed flow.
- `POST /carts/{cartId}/checkout` marks cart `CHECKED_OUT` and calls Detector cancellation flow.
- Cannot update or checkout a non-`ACTIVE` cart.

## Detector Behavior Locked

- Internal methods: `onCartChanged(cartId, lastUpdatedAt)` and `onCartClosed(cartId, reason)`.
- Active cart change schedules a new abandonment check.
- Previous scheduled abandonment check for the same cart is cancelled before creating a new one.
- Closed cart cancels scheduled abandonment check and active recovery enrollment if present.
- Detector callback fetches live cart state.
- Detector callback no-ops if cart is missing, checked out, emptied, empty, or has newer `lastUpdatedAt` than payload.
- Detector enrolls into campaign only if cart is still active, has items, and matches expected activity timestamp.

## Configuration Locked

- MVP abandonment inactivity policy is an application configuration property.
- No cart abandonment policy table/API in MVP.
- Property:

```yaml
abandoned-cart:
  inactivity-duration: PT30M
```

- Demo can override with `--abandoned-cart.inactivity-duration=PT10S`.
- Detector schedules abandonment check at `cart.lastUpdatedAt + inactivityDuration`.

## DTO and Validation Decisions Locked

- Use separate request/response DTOs.
- Do not expose JPA entities directly through controllers.
- APIs expose typed lists for cart items and campaign milestones.
- Entities may store `itemsJson`, `milestonesJson`, and `payloadJson` internally.
- DTO mapping can be simple manual mapper methods; no MapStruct needed for MVP.
- Use one simple error response:

```json
{
  "error": "VALIDATION_FAILED",
  "message": "Cart must contain at least one item"
}
```

- HTTP statuses: `400` validation failure, `404` missing resource, `409` invalid state/conflict, `500` unexpected failure.
- Template rendering is simple string replacement for `{{userId}}`, `{{cartId}}`, `{{itemCount}}`, `{{itemNames}}`, and `{{cartValue}}`.
- Unknown template placeholders are left unchanged.

## Package Structure Locked

```text
src/main/java/com/example/cartabandoned/
  CartAbandonedApplication.java
  common/
  cart/
  detector/
  campaign/
  scheduler/
  notification/
```

- Use service classes for business logic.
- Use repositories for persistence.
- Use controllers only for REST adapters.
- `NotificationService.simulateSend(...)` logs rendered communication; no controller and no DB.

## Demo Approach Locked

- Demo uses `curl` commands.
- README should provide copy-pasteable curl commands.
- API responses should expose IDs/timestamps needed for the next command.
- `process-due` requires explicit `asOf` in MVP v1.
- No helper/demo convenience endpoints until core workflow is complete.

## Test Strategy Locked

- Unit tests for template rendering, scheduler, campaign orchestration, and detector logic.
- Integration tests for the REST-driven happy path using H2.
- Manual README validation through curl.
- No tests that depend on real `sleep`.
- Use explicit `asOf` timestamps for deterministic schedule firing.
- Include cancellation and cart-update reschedule scenarios.

## Implementation Defaults Locked

- Build tool: Maven.
- Runtime: Spring Boot.
- Java version: 17.
- Dependencies: Spring Web, Spring Data JPA, H2, Bean Validation, Spring Boot Test.
- ID generation: UUID strings generated in application code.
- Time source: inject `Clock` so tests can use fixed time.
- JSON storage: store JSON columns as `@Lob String`, serialized/deserialized with Jackson `ObjectMapper`.
- Transactions: service methods that modify multiple repositories should use `@Transactional`.
- Scheduler callback processing should preserve idempotency and transactional state transitions.

## Next Open Topics

- Create the implementation plan using `superpowers:writing-plans` after the MVP design is approved.
