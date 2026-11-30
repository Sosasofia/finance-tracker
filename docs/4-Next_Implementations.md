# Next implementations

This todo list contains features that are not implemented yet. The items are
ordered by dependency and learning value. Local development remains the
priority until these features are stable.

Cloud deployment is intentionally deferred and should not be started as part of
the implementation items below.

## Priority 1: card lifecycle

- [ ] Add a card-delete or deactivation endpoint to the Java card-service.
- [ ] Use soft deactivation instead of physically deleting cards.
- [ ] Keep the card record, statements, and card expenses when a card is deactivated.
- [ ] Add reactivation support for a card that was deactivated.
- [ ] Exclude inactive cards from the Angular card selector and card list.
- [ ] Prevent direct deletion of cards that still have statements or expenses.
- [ ] Add delete/deactivate controls to the Angular credit-cards page.
- [ ] Add Java and Angular tests for card deactivation and reactivation.

Recommended behavior: existing transactions keep their `CreditCardId`,
inactive cards remain unavailable for new transactions, and historical
statements are preserved.

## Priority 2: transaction restore

- [ ] Add a `TransactionRestoredEvent` domain event in the .NET main API.
- [ ] Publish `finance.transactions.restored` after a transaction is restored.
- [ ] Add a Java Kafka consumer for restored transactions.
- [ ] Re-create or re-apply the card expense in the correct open statement.
- [ ] Recalculate the statement total without creating duplicate expenses.
- [ ] Add tests for delete, restore, delete again, and duplicate restore events.

Until this is implemented, restoring a card purchase leaves the card statement
out of sync with the restored main-API transaction.

## Priority 3: transaction updates and card consistency

- [ ] Add a `TransactionUpdatedEvent` or event representing changed fields.
- [ ] Publish updates when amount, date, card, or installment data changes.
- [ ] Update or move the corresponding card expense when the card changes.
- [ ] Recalculate statement totals when an amount changes.
- [ ] Re-evaluate the statement period when a purchase date changes.
- [ ] Reject unsupported card changes in the application validator.
- [ ] Add tests for updating a card purchase and moving it to another card.

## Priority 4: Kafka reliability

- [ ] Make card-created event processing idempotent by `transactionId`.
- [ ] Make card-deleted event processing idempotent.
- [ ] Add duplicate-event tests to both Java Kafka listeners.
- [ ] Add a dead-letter topic for events that cannot be deserialized or processed.
- [ ] Add bounded retries and backoff for transient PostgreSQL failures.
- [ ] Add correlation and event IDs to service logs.
- [ ] Consider an inbox/outbox implementation for stronger delivery guarantees.

## Priority 5: security and identity

- [ ] Remove the card-service default user ID fallback.
- [ ] Require a valid user identity for every card-service endpoint.
- [ ] Replace the demo `X-User-Id` header with authenticated identity propagation.
- [ ] Restrict card-service CORS to the configured frontend origin.
- [ ] Move card-service database credentials to environment or secret settings.
- [ ] Add service-to-service authentication for Kafka producers and consumers.

## Priority 6: database and infrastructure maturity

- [ ] Replace `hibernate.ddl-auto=update` with Flyway migrations.
- [ ] Replace PostgreSQL demo credentials with environment-specific configuration.
- [ ] Add repeatable PostgreSQL seed data for demo scenarios.
- [ ] Add Java unit and integration tests using Testcontainers or PostgreSQL.
- [ ] Add CI jobs for card-service build and test execution.
- [ ] Add Docker health dependencies to the complete development workflow.
- [ ] Document Kafka replay and reset procedures for demos.

## Priority 7: frontend completeness

- [ ] Add loading, empty, success, and error states consistently to card UI.
- [ ] Add card edit support for alias, limits, closing day, and due day.
- [ ] Add card detail or statement history views.
- [ ] Add a card balance/available-credit summary.
- [ ] Add card removal confirmation with clear inactive-card messaging.
- [ ] Add focused Angular tests for card create, list, deactivation, and restore flows.

## Priority 8: API Gateway & Centralized Routing (YARP / Azure APIM)

- [ ] Implement an API Gateway pattern using YARP (Yet Another Reverse Proxy in .NET) or Azure API Management.
- [ ] Route `/api/transactions/*` and core endpoints to the .NET Transaction Service (`localhost:7036`).
- [ ] Route `/api/cards/*` and credit card endpoints to the Java Card Service (`localhost:8081`).
- [ ] Centralize JWT authentication validation and CORS headers at the gateway level.
- [ ] Remove dev proxy dependence (`proxy.conf.js`) so the frontend only consumes a single API Gateway URL.
- [ ] Implement rate limiting and correlation IDs (`X-Correlation-ID`) across HTTP requests and Kafka headers.

## Priority 9: cloud deployment

Deployment is not a current implementation item. It should be planned and
executed only after the local microservice behavior is stable.

- [ ] Provision cloud PostgreSQL and managed Kafka or an equivalent broker.
- [ ] Configure HTTPS and public service routing.
- [ ] Configure secrets and environment variables.
- [ ] Publish .NET, Java, and Angular deployment artifacts.
- [ ] Add CI/CD environments and smoke tests.
- [ ] Configure monitoring, tracing, and alerting.
- [ ] Run a migration and rollback rehearsal.

## Implementation dependencies

```mermaid
flowchart TD
    A[Card deactivation] --> B[Historical card preservation]
    C[Transaction restore event] --> D[Card statement restore]
    E[Transaction update event] --> F[Card expense update]
    G[Idempotent Kafka consumers] --> H[Safe retries and replay]
    H --> I[Outbox and inbox reliability]
    J[Identity propagation] --> K[Secure service boundaries]
    K --> L[Cloud deployment]
    D --> L
    F --> L
    I --> L
```
