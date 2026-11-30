# FinanceTracker documentation

## Core documentation

- [Overview](0-Overview.md) - Project purpose, technology stack, architecture
  layers, authentication flow, local development, and roadmap.
- [Architecture](1-Architecture.md) - Detailed system architecture, data flow,
  layer boundaries, and deployment design.
- [API documentation](2-API_Documentation.md) - HTTP endpoints, request
  payloads, responses, and authentication requirements.
- [Next implementations](4-Next_Implementations.md) - Todo list for card
  lifecycle, transaction restore, Kafka reliability, security, and future
  deployment.
- [Setup guide](3-Setup.md) - Prerequisites, secrets, local startup, telemetry,
  and testing commands.
- [How to run local environment](HOW_TO_RUN.md) - Complete runbook to launch Docker infra (Kafka, Postgres), .NET backend, Java card-service, and Notification service.

## Feature and change documentation

Feature-specific notes and implementation reports belong in
[`features/`](features/). This keeps the core documentation focused while
providing a home for detailed technical changes.

- [MediatR removal report](features/MediatR_Removal_Report.md) - Replacement of
  MediatR with the internal application request dispatcher.
- [Receipt library and SAS access](features/Receipts_Library_and_SAS.md) -
  Private Blob Storage receipts, secure viewing, processing, and deletion.
- [Credit card and transaction flow](features/Credit_Card_Transaction_Flow.md) -
  Canonical payment-source storage, same-ID card mirroring, synchronization,
  transaction events, and card lifecycle behavior.
- [Microservices local development](features/Microservices_Local_Development.md) -
  Java card-service, Kafka, PostgreSQL, Docker Compose, demo startup, and
  current local-only boundaries. Cloud deployment is planned as a future
  feature.

## Product and design references

- [Product overview](PRODUCT.md) - Product purpose, users, capabilities, and
  product principles.
- [Design notes](DESIGN.md) - UI and interaction design documentation.
