# Abandoned Cart Recovery MVP

Spring Boot MVP for abandoned-cart detection and recovery trigger scheduling.

The app runs as a modular monolith but keeps clear logical boundaries:

- Cart Management
- Abandoned Cart Detector
- Campaign Orchestration
- Generic Scheduler
- Notification simulation

The MVP does not send real email/SMS/push notifications. When a recovery milestone fires, `NotificationService.simulateSend(...)` logs the rendered subject and body.

## Prerequisites

- Java 17+
- Maven

## Run

```bash
mvn spring-boot:run -Dspring-boot.run.arguments="--abandoned-cart.inactivity-duration=PT10S"
```

H2 console:

```text
http://localhost:8080/h2-console
JDBC URL: jdbc:h2:file:./data/cart-abandoned
User: sa
Password: <empty>
```

## Happy Path Demo

Create campaign config with two milestones:

```bash
curl -s -X POST "http://localhost:8080/campaign-configs" \
  -H "Content-Type: application/json" \
  -d '{
    "campaignType": "ABANDONED_CART_RECOVERY",
    "name": "Default abandoned cart recovery",
    "milestones": [
      {
        "milestoneId": "m1",
        "sequenceNumber": 1,
        "delayDuration": "PT5S",
        "channel": "EMAIL",
        "templateSubject": "You left items in your cart",
        "templateBody": "Hi {{userId}}, your cart has {{itemCount}} item(s): {{itemNames}}. Total: {{cartValue}}.",
        "active": true
      },
      {
        "milestoneId": "m2",
        "sequenceNumber": 2,
        "delayDuration": "PT15S",
        "channel": "EMAIL",
        "templateSubject": "Still thinking it over?",
        "templateBody": "Your cart is still waiting: {{itemNames}}.",
        "active": true
      }
    ]
  }' | jq
```

List campaign configs:

```bash
curl -s "http://localhost:8080/campaign-configs" | jq
```

Fetch active abandoned-cart campaign config:

```bash
curl -s "http://localhost:8080/campaign-configs/active?campaignType=ABANDONED_CART_RECOVERY" | jq
```

Fetch a campaign config by ID:

```bash
curl -s "http://localhost:8080/campaign-configs/<campaignConfigId>" | jq
```

Create a cart:

```bash
curl -s -X POST "http://localhost:8080/carts" \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user-123",
    "items": [
      {"sku": "SKU-1", "name": "Running Shoes", "quantity": 1, "unitPrice": 129.99},
      {"sku": "SKU-2", "name": "Socks", "quantity": 2, "unitPrice": 12.50}
    ]
  }' | jq
```

Copy `lastUpdatedAt` from the cart response. The detector schedules an abandonment check at `lastUpdatedAt + PT10S`.

Inspect scheduled events:

```bash
curl -s "http://localhost:8080/scheduler/schedules" | jq
```

Process due schedules after the abandonment window. Replace the timestamp with a value later than the scheduled abandonment check:

```bash
curl -s -X POST "http://localhost:8080/scheduler/schedules/process-due?asOf=2026-06-07T10:00:30Z" | jq
```

Expected:

- Abandonment check fires.
- Cart is still active with items.
- Campaign enrollment is created.
- First milestone is scheduled.

Inspect detector mappings:

```bash
curl -s "http://localhost:8080/detector/mappings" | jq
```

Inspect enrollments:

```bash
curl -s "http://localhost:8080/campaign/enrollments" | jq
```

Inspect milestone executions:

```bash
curl -s "http://localhost:8080/campaign/milestone-executions" | jq
```

Process due schedules after milestone `m1` is due. Use the `scheduledAt` value from the `m1` execution and pass a later `asOf`:

```bash
curl -s -X POST "http://localhost:8080/scheduler/schedules/process-due?asOf=2026-06-07T10:01:00Z" | jq
```

Expected:

- `m1` becomes `FIRED`.
- App logs show simulated notification subject/body.
- `m2` becomes `SCHEDULED`.

Process due schedules after milestone `m2` is due:

```bash
curl -s -X POST "http://localhost:8080/scheduler/schedules/process-due?asOf=2026-06-07T10:02:00Z" | jq
```

Expected:

- `m2` becomes `FIRED`.
- App logs show the second simulated notification.
- Enrollment becomes `COMPLETED`.

Verify final state:

```bash
curl -s "http://localhost:8080/campaign/enrollments" | jq
curl -s "http://localhost:8080/campaign/milestone-executions" | jq
curl -s "http://localhost:8080/scheduler/schedules" | jq
```

## Cancellation Demo

Create another cart:

```bash
curl -s -X POST "http://localhost:8080/carts" \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user-cancel",
    "items": [
      {"sku": "SKU-3", "name": "Backpack", "quantity": 1, "unitPrice": 79.00}
    ]
  }' | jq
```

Process the abandonment check due schedule as in the happy path so an enrollment and first milestone are created.

Checkout the cart before the milestone fires:

```bash
curl -s -X POST "http://localhost:8080/carts/<cartId>/checkout" | jq
```

Expected:

- Cart becomes `CHECKED_OUT`.
- Active campaign enrollment becomes `CANCELLED`.
- Current milestone execution becomes `CANCELLED`.
- Current scheduler event becomes `CANCELLED`.

Verify:

```bash
curl -s "http://localhost:8080/campaign/enrollments?subjectType=CART&subjectId=<cartId>" | jq
curl -s "http://localhost:8080/campaign/milestone-executions?enrollmentId=<enrollmentId>" | jq
curl -s "http://localhost:8080/scheduler/schedules" | jq
```

## Notes

- `process-due` requires an explicit `asOf` timestamp in this MVP.
- There is no background scheduler thread.
- Scheduler is generic: it stores `callbackUrl` and opaque `payloadJson`; business logic lives in callback handlers.
- Campaign Orchestration schedules one milestone at a time. The next milestone is scheduled only after the current milestone fires.
- If you rerun the demo against the file-backed H2 database, remove `./data` first or use fresh IDs/configuration.
