# OrderFlow

An online store's order system, split into 4 small services that talk to each
other through Kafka messages instead of calling each other directly.

**Built with:** Java 21, Spring Boot, Kafka, PostgreSQL, Docker (Redis is set up for the caching step, not used yet)

## What it does

You send an order. Four services handle it, one job each:

| Service | Port | Job |
|---|---|---|
| order-service | 8081 | Takes the order, tracks its status |
| inventory-service | 8082 | Sets aside the items |
| payment-service | 8083 | Charges the customer |
| notification-service | 8084 | Tells the customer what happened |

They never call each other directly. Each one sends a message to Kafka, and
whoever cares picks it up. So if payment-service is down for a minute, orders
still get taken — the messages just wait.

## How an order flows

**When everything works:**

```
You  ──POST /orders──▶  order-service   (saves it as PENDING)
                             │
                             │ "order.created"
                             ▼
                       inventory-service  (sets items aside)
                             │
                             │ "inventory.reserved"
                             ▼
                        payment-service   (charges the card)
                             │
                             │ "payment.succeeded"
                             ▼
                        order-service     (marks it CONFIRMED)
                             │
                             │ "order.status.changed"
                             ▼
                     notification-service  (emails the customer)
```

**When the payment fails:**

The items are already set aside at that point. We can't just stop — that stock
would be stuck forever. So we undo it:

```
payment-service  ──"payment.failed"──▶  order-service  (marks it FAILED)
                                             │
                                             │ "inventory.release"
                                             ▼
                                      inventory-service  (puts the items back)
```

Undoing earlier steps when a later one fails is called a **saga**. It's how you
keep things straight when there's no single database transaction to roll back.

**One more thing:** Kafka can deliver the same message twice. So every message
carries an `eventId`, and each service remembers which ids it already handled.
See a repeat, skip it. Otherwise a customer could get charged twice.

## The messages

| Message | Sent by | Read by |
|---|---|---|
| `order.created` | order-service | inventory-service |
| `inventory.reserved` | inventory-service | payment-service |
| `inventory.rejected` | inventory-service | order-service |
| `inventory.release` | order-service | inventory-service |
| `payment.succeeded` | payment-service | order-service |
| `payment.failed` | payment-service | order-service |
| `order.status.changed` | order-service | notification-service |

Every message is tagged with its `orderId`. That's what keeps one order's
messages in the right order.

If a message keeps failing, Kafka moves it to a `.DLT` topic (a "dead letter"
pile) so it stops blocking everything behind it and you can look at it later.

## Running it

You need Docker and Java 21 or newer. Maven is included (`./mvnw`), so you don't have to install it.

**1. Start Kafka and Postgres**

```bash
docker compose up -d      # start
docker compose ps         # check they're all healthy
```

| What | Where | Login |
|---|---|---|
| Kafka | localhost:9092 | — |
| Postgres | localhost:5432 | orderflow / orderflow |
| Redis | localhost:6379 | — |
| Kafka UI (see messages in a browser) | http://localhost:8085 | — |

Each service gets its own section of the Postgres database (`orders`,
`inventory`, `payments`, `notifications`) so they don't touch each other's
tables.

**2. Start the four services**

```bash
scripts/start-services.sh     # builds and starts all four, logs go to logs/
scripts/stop-services.sh      # stops them
```

**3. Place an order**

```bash
curl -X POST localhost:8081/orders -H 'content-type: application/json' \
  -d '{"sku":"HEADPHONES","quantity":2,"customerEmail":"you@example.com"}'
```

The reply comes back right away with status `PENDING`. A moment later:

```bash
curl localhost:8081/orders/<id>        # CONFIRMED, FAILED or REJECTED
curl localhost:8082/products           # stock left
curl localhost:8082/reservations       # items set aside or released
curl localhost:8083/payments           # charges and declines
curl localhost:8084/notifications      # what the customer was told
```

The store starts with 5 laptops ($900), 10 headphones ($120) and 3 keyboards ($60).
There's no real card processor: any order over **$1,000** is declined on purpose,
so you can see the saga undo the stock reservation (try 2 laptops).

## Testing it

`scripts/e2e.sh` runs every scenario against the real services, Kafka and Postgres:

```bash
scripts/e2e.sh
```

| Scenario | What it checks |
|---|---|
| Successful order | Order CONFIRMED, charged once, stock goes down, customer notified |
| Payment fails | Order FAILED, payment DECLINED, reservation RELEASED, stock back where it was |
| Out of stock | Order REJECTED, no payment attempted, stock unchanged |
| Duplicate message | The same `inventory.reserved` message sent twice more; the customer is still charged once |
| Malformed message | Tried 3 times, then moved to `order.created.DLT` |

Last run: **16 passed, 0 failed.**

To see why skipping duplicates matters, set `orderflow.idempotency.enabled=false` in
`payment-service/src/main/resources/application.properties`, restart, and send a
message twice: the customer gets charged twice.

## Known limits

- Saving to the database and sending to Kafka aren't one atomic step. If a service
  crashes between the two, a message can be lost. The usual fix is a transactional
  outbox, which isn't built yet.
- Payments and emails are simulated: the card limit stands in for a card processor,
  and notifications are saved and logged, not emailed.
- The services run on your machine with Java. Dockerfiles for them are in the plan below.

## To do

**Week 1 — get it running**
- [x] Docker: Kafka, Postgres, Redis
- [x] order-service: save an order, read it back
- [x] Send `order.created` when an order comes in
- [x] inventory-service: read `order.created`, set items aside

**Week 2 — the saga**
- [x] payment-service: charge, sometimes fail on purpose
- [x] Put the items back when payment fails
- [x] Skip messages we've already handled
- [x] Retry failed messages, then send them to `.DLT`

**Week 3 — make it fast**
- [x] notification-service
- [ ] Time how slow inventory lookups are
- [ ] Add Redis caching, time it again
- [ ] Load test with JMeter, write down the before/after numbers

**Week 4 — deploy it**
- [ ] A Dockerfile for each service
- [ ] GitHub Actions to build and test on every push
- [ ] Run it on AWS EC2
