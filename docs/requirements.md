# Abandoned Cart Recovery System Requirements

## Purpose

Build a production-grade abandoned cart recovery capability for an eCommerce platform. The system should identify carts that were not purchased, recover users through configurable and personalized communication journeys, support experimentation, and handle production-scale traffic safely.

This document captures business functional requirements first. Engineering components and service boundaries are listed later as design implications derived from those requirements.

## Business Functional Requirements

### Cart Abandonment Eligibility

- A cart is eligible for abandoned-cart recovery when it has one or more items and the purchase has not been completed.
- A cart should be considered abandoned only after there has been no customer activity on the cart for a configurable inactivity window.
- The inactivity window must be configurable by business or operations teams through policy.
- Customers must provide a reachable identity, such as email or phone, before adding items to cart.
- Anonymous carts are not in scope for recovery messaging because the system requires a reachable customer identity.

### Recovery Campaign Journeys

- Program managers must be able to configure abandoned-cart recovery journeys.
- A recovery journey must support any number of ordered milestones.
- Each milestone must define when the customer should be contacted.
- Milestone timing must be measured from the original abandonment/enrollment time, not from the completion of the previous milestone.
- Example journey: send first reminder 4 hours after abandonment, second reminder 8 hours after abandonment, and third reminder 72 hours after abandonment.
- Program managers must be able to define the message template for each milestone.
- Program managers must be able to define the allowed communication channels and fallback order for each milestone.
- Campaign journeys should be reusable as a generic campaign capability, not limited only to abandoned-cart recovery.

### Customer Communication

- The system must support recovery communication through email, SMS, and push notification channels in production.
- The initial abandoned-cart journey may use email as the primary channel.
- The system must select channels according to the milestone's configured fallback order and the customer's communication preferences.
- If no configured channel is eligible for the customer, the communication must be suppressed rather than sent through an unauthorized channel.
- Suppression reason must be available for business reporting and audit.

### Personalization

- Recovery messages must include personalization based on the customer's cart.
- Personalization must include, at minimum, cart items, item count, cart value, customer identity details where appropriate, and a recovery link.
- If the customer changes cart contents after recovery has been scheduled but before a milestone fires, the communication should use the latest cart contents.
- Recommendation or ML-based personalization can be considered as a future enhancement, but abandoned-cart recovery must work without it.

### Customer Preferences and Consent

- The system must respect customer communication preferences.
- The system must respect opt-in status, unsubscribe status, regional restrictions, and channel-specific consent rules.
- A customer must not receive communication on a channel they have not opted into.
- Cross-channel fallback is allowed only if explicitly configured in the milestone and permitted by the customer's preferences.

### Cancellation and Suppression

- Pending recovery communications must be cancelled if the customer completes the purchase.
- Pending recovery communications must be cancelled if the customer empties the cart.
- Already-sent communications are historical and must not be undone.
- Cart content changes should not cancel the recovery journey if the cart still has items.
- Before sending any communication, the system must recheck that the cart is still recoverable.
- A communication must be suppressed if the cart is no longer eligible, the customer is not contactable, consent checks fail, or no configured channel is eligible.

### Experimentation

- The system must support experimentation to compare different recovery strategies.
- Experiments may vary message content, subject line, milestone timing, channel strategy, offers, and personalization strategy.
- Experiment assignment should happen when the customer/cart enters the recovery journey.
- Experiment assignment must remain sticky for that recovery journey.
- Business metrics must be attributable by experiment and variant.
- Metrics should include scheduled communications, due communications, sent communications, opens, clicks, recovered purchases, suppressions, unsubscribes, and negative feedback.

### Campaign Edits and Versioning

- Program managers must be able to edit campaign templates and milestone timing.
- Pending communications should use the latest active template configuration at send time.
- If a milestone timing policy changes, pending communications for active recoveries should be rescheduled according to the latest policy.
- Already-sent communications should remain unchanged for audit and reporting.
- Campaign and template changes must be auditable.

### Business Reporting

- Program managers and business stakeholders must be able to measure recovery journey effectiveness.
- Reporting must support attribution by campaign, milestone, channel, template, experiment, and variant.
- Reporting must distinguish between communications that were scheduled, sent, suppressed, failed, opened, clicked, and recovered.
- Recovery attribution should connect a completed purchase back to the active or recently completed abandoned-cart recovery journey where applicable.

## Non-Functional Requirements

### Scalability and Throughput

- Baseline traffic target: support 1,000 cart lifecycle events per second.
- Peak traffic target: tolerate 10,000 cart lifecycle events per second for at least 30 minutes during sale events.
- Recovery scheduling target: create or update 5,000 scheduled communication triggers per second during peak recovery processing.
- Due communication target: process 2,000 due recovery communications per second at peak, before downstream provider rate limits.
- Backlog recovery target: drain a 1 million event recovery backlog within 60 minutes after downstream recovery systems return to healthy state.
- Cart and checkout traffic must not be blocked by recovery processing spikes.
- Recovery processing must scale horizontally across detection, scheduling, campaign orchestration, and notification workloads.

### Reliability and Correctness

- Recovery communication correctness target: fewer than 1 duplicate recovery communication per 1 million scheduled communications.
- Post-purchase send target: fewer than 1 recovery communication after purchase per 1 million purchases, excluding races where the message was already handed off to a provider before purchase.
- Event processing must tolerate duplicate, delayed, and out-of-order events.
- Scheduled communications must survive service restarts and infrastructure failures.
- Cancellation, suppression, enrollment, and trigger firing must be idempotent.
- All retries must use idempotency keys so retrying does not create duplicate journeys or duplicate sends.

### Availability and Fault Isolation

- Cart and checkout flows target 99.99% availability and must not depend synchronously on recovery systems.
- Recovery campaign processing target 99.9% availability.
- Notification scheduling target 99.9% availability.
- Notification delivery depends on channel providers, but provider failures must not block cart detection or campaign enrollment.
- Failed internal processing should retry for up to 24 hours before moving to dead-letter handling.
- Poison events and unrecoverable tasks must be isolated with enough context for replay or manual investigation.

### Performance and Latency

- Cart and checkout p95 latency impact from recovery instrumentation must be less than 20 ms.
- Cart lifecycle event publication should complete within 1 second of the cart state change.
- Abandonment detection should evaluate carts within 2 minutes of the configured inactivity window under normal load.
- During peak traffic or recovery backlog, abandonment detection delay should stay under 15 minutes.
- Campaign milestone due processing should happen within 2 minutes of scheduled time under normal load.
- During peak traffic or recovery backlog, campaign milestone due processing should stay within 15 minutes of scheduled time.
- Message rendering and notification delivery must not be part of customer-facing cart request latency.

### Compliance, Privacy, and User Trust

- Consent and preference checks must happen before 100% of recovery communication send attempts.
- Preference or unsubscribe changes should take effect for pending communications within 5 minutes.
- Suppression and consent decisions must be retained for audit for at least 1 year.
- Campaign, template, and policy change audit history must be retained for at least 1 year.
- Personalization must use only data approved for recovery communication.
- Customer PII copied into recovery systems should be minimized; use customer and cart identifiers where possible instead of duplicating full profiles.

### Observability and Operability

- Metrics should be emitted at 1-minute granularity for event lag, processing rate, error rate, retry count, dead-letter count, scheduled trigger backlog, due trigger latency, suppression count, cancellation count, and notification outcome.
- Dashboards must separate cart detection health, campaign orchestration health, scheduler health, template resolution health, consent check health, and notification delivery health.
- Alerts should fire when event lag exceeds 5 minutes for 10 consecutive minutes.
- Alerts should fire when due trigger latency exceeds 15 minutes for 10 consecutive minutes.
- Alerts should fire when dead-letter volume exceeds 0.1% of processed events over a 15-minute window.
- Logs and metrics should include correlation identifiers for customer/cart, campaign, milestone, experiment, variant, and communication trigger where applicable.

### Extensibility

- New campaign use cases should be supportable without changes to customer-facing cart APIs.
- New notification channels should be addable without changing abandoned-cart detection logic.
- New template variables should be addable without rescheduling existing campaign enrollments.
- New experiment dimensions should be addable without changing cart behavior.
- Recommendation or ML enrichment should be addable without making core recovery scheduling dependent on ML availability.

## Engineering Design Implications

The following are not business requirements. They are initial engineering implications derived from the functional and non-functional requirements and will be refined in the architecture document.

### Candidate Components

- **Cart Management Service**: source of truth for cart state and customer cart actions.
- **Abandoned Cart Detector Service**: determines when a cart has become abandoned and coordinates recovery enrollment/cancellation.
- **Campaign Orchestration Service**: generic campaign journey platform for enrollments, milestones, campaign edits, and experiment attribution.
- **Scheduler Service**: durable scheduling capability for abandonment checks and campaign milestone triggers.
- **Notification Service**: delivery abstraction for email, SMS, push, and future channels.
- **Template Manager**: template authoring, versioning, and resolution.
- **Experimentation Service**: sticky variant assignment and experiment configuration.
- **Customer Preference/Consent Service**: source of truth for channel eligibility and consent.
- **Analytics/Event Platform**: business reporting, attribution, dashboards, and downstream analysis.

### Candidate System Interactions

- Cart state changes should produce lifecycle signals that can be consumed asynchronously.
- Abandoned-cart detection should verify live cart status before starting recovery.
- Campaign enrollment should create a reusable recovery journey independent of cart implementation details.
- Scheduler should support both abandonment-check timing and campaign-milestone timing.
- Campaign Orchestration should resolve experiment, template, preference, and eligibility decisions before requesting delivery.
- Notification Service should handle provider-specific send behavior and delivery outcomes.

## MVP Boundary Notes

The production requirements above should drive architecture. The MVP should be defined later as a constrained subset that demonstrates the code exercise only: determining when a cart is abandoned and creating durable future personalized notification triggers. MVP implementation choices should not redefine the production requirements or service boundaries.
