# Microservices: Local Development

This feature adds a local card microservice architecture for learning and
demonstration. It is not intended for deployment yet.

## Implemented scope

- Java 21 and Spring Boot 3 card microservice
- Apache Kafka event integration
- Kafka UI for local topic and message inspection
- PostgreSQL persistence for card and statement data
- Docker Compose for the local demo environment
- Angular proxy to keep browser development traffic on the same HTTPS origin
- Credit-card ownership scoped by `X-User-Id`

Deployment to a cloud environment is a future feature and is not included in
this implementation.

## Local architecture

```mermaid
flowchart LR
    Browser[Angular Frontend] -->|HTTPS :57861| Proxy[Angular Dev Proxy]
    Proxy -->|/api| Main[.NET Main API :7036]
    Proxy -->|/card-service| Card[Card Service :8081]

    Main --> SQL[(Main SQL Database)]
    Main -->|TransactionCreatedEvent| Kafka[(Kafka :9092)]
    Main -->|TransactionDeletedEvent| Kafka

    Kafka -->|Created/deleted topics| Card
    Card --> PG[(Card PostgreSQL :5433)]

    KafkaUI[Kafka UI :8090] --> Kafka
```

The Docker Compose demo is one bounded local environment. The main SQL database
remains owned by the .NET API, while PostgreSQL is dedicated to the Java
card-service.

## Containers

| Container | Technology | Local address | Purpose |
| --- | --- | --- | --- |
| `ft-card-service` | Java 21, Spring Boot 3 | `http://localhost:8081` | Card CRUD, statements, Kafka consumers |
| `ft-card-postgres` | PostgreSQL 16 | `localhost:5433` | Card-service persistence |
| `ft-kafka` | Apache Kafka | `localhost:9092` | Local event broker |
| `ft-zookeeper` | Apache ZooKeeper | Internal Docker network | Kafka coordination |
| `ft-kafka-ui` | Kafka UI | `http://localhost:8090` | Inspect topics and events |
| `aspire-dashboard` | .NET Aspire Dashboard | `http://localhost:18888` | Local telemetry |
| `azurite_storage` | Azurite | `http://localhost:10000` | Local Blob Storage |

The Compose names above are container names. Internal services use Docker
network addresses such as `kafka:29092` and `card-postgres:5432`.

## Kafka topics

| Topic | Publisher | Consumer | Purpose |
| --- | --- | --- | --- |
| `finance.transactions.created` | .NET main API | Java card-service | Add a card expense and increase the open statement |
| `finance.transactions.deleted` | .NET main API | Java card-service | Remove a card expense and decrease the statement |
| `finance.cards.alerts` | Java card-service | Optional consumers | Credit-limit and deadline alerts |

The transaction event flow is:

```mermaid
sequenceDiagram
    participant UI as Angular
    participant API as .NET API
    participant DB as Main Database
    participant Kafka
    participant Card as Card Service
    participant PG as Card PostgreSQL

    UI->>API: Create or delete transaction
    API->>DB: Persist transaction
    API->>Kafka: Publish domain event
    Kafka-->>Card: Deliver event
    Card->>PG: Update card statement projection
```

## PostgreSQL persistence

The Docker profile uses PostgreSQL with:

- Database: `carddb`
- User: `cardservice`
- Internal host and port: `card-postgres:5432`
- Host port: `5433`

The demo credentials are defined in Docker Compose and are only suitable for
local development:

```yaml
POSTGRES_DB: carddb
POSTGRES_USER: cardservice
POSTGRES_PASSWORD: cardservice_dev
```

Card data is stored in the named Docker volume `card_postgres_data`.

- `docker compose down` stops containers and preserves the volume.
- `docker compose restart card-postgres card-service` preserves card data.
- `docker compose down -v` deletes the volume and resets the demo data.

The Docker profile sets `spring.jpa.hibernate.ddl-auto=update` for quick local
iteration. This is not a production migration strategy. Versioned Flyway or
Liquibase migrations will be considered in a future deployment feature.

## Start the local demo

From the repository root:

```powershell
docker compose up -d --build card-postgres kafka card-service
docker compose ps
```

The card-service health endpoint is:

```text
http://localhost:8081/api/credit-cards/health
```

Useful local addresses:

- Angular: `https://localhost:57861`
- Main API: `https://localhost:7036`
- Card-service: `http://localhost:8081`
- Kafka UI: `http://localhost:8090`
- Aspire Dashboard: `http://localhost:18888`

To start the complete Compose environment:

```powershell
docker compose up -d --build
```

To follow service logs:

```powershell
docker compose logs -f card-service card-postgres kafka
```

## Frontend access

The Angular development server proxies card-service requests through:

```text
/card-service/api/credit-cards
```

The proxy prevents the HTTPS browser application from making a direct mixed
HTTP request to the card-service. The proxy configuration:

```text
/card-service -> http://localhost:8081
```

After changing `proxy.conf.js`, restart `npm start`.

## Development limitations

These choices deliberately favor demo simplicity:

- The frontend sends `X-User-Id` explicitly.
- The card-service has a development fallback user ID.
- PostgreSQL credentials are committed as local demo values.
- Docker uses Hibernate schema update rather than migration scripts.
- Kafka and PostgreSQL run only in Docker Compose.
- CORS is permissive for local card-service access.
- Restore and card lifecycle events are not yet fully implemented.

Before a real deployment, authentication and service-to-service authorization
must replace the demo `X-User-Id` trust model.

## Demo verification

For a demo video:

1. Start PostgreSQL, Kafka, Kafka UI, and the card-service.
2. Show the Compose container health.
3. Open the Angular **Credit Cards** page.
4. Add a card and show PostgreSQL-backed persistence.
5. Create a credit-card transaction in Angular.
6. Show the event in Kafka UI.
7. Show the card-service consumer log.
8. Restart the card-service and show that the card remains stored.

## Deployment status

The current implementation is complete for local development and demo use.

Deployment, including cloud hosting, secrets management, TLS, managed Kafka,
managed PostgreSQL, CI/CD, service discovery, and public network configuration,
is reserved for a **future deployment feature**.
