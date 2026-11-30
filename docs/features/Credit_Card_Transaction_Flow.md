# Credit Card and Transaction Flow

This document describes the ownership and synchronization flow between
FinanceTracker, the Java card-service, and Kafka.

## Current model

FinanceTrackerDB and the .NET API are canonical for bank accounts, debit cards,
and credit cards. A credit card is written to the main database together with a
transactional outbox message; the Java card-service keeps a same-ID mirror for
statements and card-expense processing. Payment-source reads and writes are
user-scoped by the authenticated .NET API.

Bank-account and debit-card records are stored only in FinanceTrackerDB.

```mermaid
flowchart LR
    U[Frontend] -->|JWT| A[.NET main API]
    A --> M[(FinanceTrackerDB)]
    A --> O[Transactional outbox]
    O -->|finance.cards.sync-requested| K[Kafka]
    K --> C[Java card-service]
    C --> P[(Card PostgreSQL)]
    C -->|finance.cards.sync-acknowledged| K
    K --> A
    A -->|finance.transactions.created| K[Kafka]
    A -->|finance.transactions.deleted| K
    K -->|transaction events| C
```

Credit cards expose a `Pending`, `Synced`, or `Failed` mirror status. The
transaction form does not allow a card purchase until the matching Java mirror
has acknowledged persistence.

## Implementation details

### Persisted model and ownership

| Payment choice | FinanceTrackerDB (`payment_source`) | Card-service PostgreSQL |
| --- | --- | --- |
| Cash | Not persisted as a source | Not stored |
| Debit card | Canonical record | Not stored |
| Bank transfer account | Canonical record (`Transfer` type) | Not stored |
| Credit card | Canonical record and sync status | Same-ID mirror for statements and card expenses |

`payment_source` records are scoped to a user and contain the source type,
bank/account or card metadata, active state, and sync state. The schema stores
only masked card/account details such as the last four digits; full account or
card numbers and security codes are not part of this flow. `transaction`
contains nullable `PaymentSourceId` and `PaymentSourceType` columns, while
`PaymentMethodId` and `CreditCardId` remain for compatibility with existing
transactions and card-service events. The source foreign key uses restricted
deletion so a source cannot be physically removed while transactions reference
it.

### API and transaction form

The authenticated .NET API exposes user-scoped list and create operations:

| Operation | Route |
| --- | --- |
| List/create bank accounts | `GET` / `POST /api/payment-sources/bank-accounts` |
| List/create debit cards | `GET` / `POST /api/payment-sources/debit-cards` |
| List/create credit cards | `GET` / `POST /api/payment-sources/credit-cards` |

The controller takes the user ID from the authenticated request rather than
the request body. Responses include `syncStatus` and `syncError`; bank
accounts and debit cards use `NotRequired`, while credit cards move through
`Pending`, `Synced`, or `Failed`.

The Angular form uses one payment-type selection. It reveals a source selector
only when that choice needs one, and exposes installments only for credit-card
expenses. Choosing Credit Card sets `isCreditCardPurchase` automatically and
sends the chosen ID as both `paymentSourceId` and the legacy `creditCardId`.
The API validates that a referenced source is active, belongs to the
authenticated user, and matches the submitted type. A credit-card transaction
also requires a `Synced` card. If the user has not configured debit cards or
bank accounts, the form retains the existing generic payment-method fallback;
Cash remains selectable without a persisted source.

The payment-source management page creates all source types through the .NET
API. It combines canonical credit-card data and synchronization status from
that API with statement details from the Java service by card ID. If statement
details cannot be loaded, the canonical source list can still be displayed.

### Outbox, acknowledgment, and retry behavior

Creating a credit card writes its `payment_source` row and serialized
`outbox_message` row in the same FinanceTrackerDB save. The outbox event ID is
also used as the mirror request ID; the card ID is retained across both
databases. The background processor reads pending messages in batches of 20.
After a successful Kafka publish it waits 30 seconds for an acknowledgment
before publishing again. Publication failures and negative acknowledgments
are recorded and retried with exponential backoff, capped at 300 seconds.
There is no maximum attempt count.

The card-service upserts by card ID, rejects an ID already owned by a different
user, and creates the initial open statement only for a new card. It publishes
an acknowledgment keyed by card ID after saving. The .NET consumer updates
the source status and completes the outbox row only on a successful
acknowledgment. Duplicate deliveries are therefore expected and handled
idempotently; this is eventual, at-least-once delivery rather than a
cross-database transaction.

| Kafka topic | Direction | Purpose |
| --- | --- | --- |
| `finance.cards.sync-requested` | .NET to Java | Create or update the Java mirror |
| `finance.cards.sync-acknowledged` | Java to .NET | Record mirror success or failure |

The supporting SQL Server migrations are
`20261127021049_AddTransactionPaymentSources` and
`20261127024055_AddPaymentSourcesAndOutbox`. Development startup applies
pending migrations automatically; production deployments must apply them
through the normal database migration process before using these endpoints.

## Create and mirror a credit card

The frontend creates credit cards through the authenticated .NET API. Saving a
credit card and its outbox message is atomic in FinanceTrackerDB. The outbox
retries Kafka publication until the Java card-service stores the same ID and
acknowledges it; the .NET consumer then marks the card `Synced`, according to
the retry behavior above.

```mermaid
sequenceDiagram
    actor User
    participant Angular
    participant Main as .NET Main API
    participant SQL as FinanceTrackerDB
    participant Outbox
    participant Kafka
    participant Card as Java Card-Service
    participant PG as Card PostgreSQL

    User->>Angular: Add credit card
    Angular->>Main: POST /api/payment-sources/credit-cards
    Main->>SQL: Save card + outbox row in one transaction
    Outbox->>Kafka: Publish finance.cards.sync-requested
    Kafka-->>Card: Deliver same-ID mirror request
    Card->>PG: Upsert card and initial statement
    Card->>Kafka: Publish finance.cards.sync-acknowledged
    Kafka-->>Main: Deliver mirror acknowledgment
    Main->>SQL: Mark card Synced and complete outbox row
```

## Create a credit-card transaction

The frontend sends the selected card ID as both `creditCardId` and
`paymentSourceId` when `isCreditCardPurchase` is true. The main API checks that
the source belongs to the authenticated user and is synchronized before it
saves the transaction and publishes `finance.transactions.created`.

```mermaid
sequenceDiagram
    actor User
    participant Angular
    participant Main as .NET Main API
    participant SQL as Main SQL Database
    participant Kafka
    participant Card as Java Card-Service
    participant PG as Card PostgreSQL

    User->>Angular: Select credit card and create transaction
    Angular->>Main: POST /api/transactions
    Main->>Main: Validate user, category, and synchronized card ownership
    Main->>SQL: Save transaction with source and credit-card IDs
    Main->>Kafka: Publish TransactionCreatedEvent
    Kafka-->>Card: Deliver created event
    Card->>PG: Find card by creditCardId and userId
    alt Card exists and belongs to user
        Card->>PG: Find or create OPEN statement
        Card->>PG: Add CardExpense(transactionId)
        Card->>PG: Add amount to statement total
    else Card missing or ownership mismatch
        Card-->>Card: Log warning and skip projection
    end
```

The event contains:

- `transactionId`
- `userId`
- `amount`
- `currency`
- `type`
- `name`
- `date`
- `isCreditCardPurchase`
- `creditCardId`
- `installments`

The card-service does not trust a browser-supplied card alone. It resolves the
card using both `creditCardId` and `userId`.

## What happens if a credit card is deleted or deactivated?

There is no card-delete/deactivate HTTP operation in the implementation yet.
The card entity has an `active` flag, and the card repository/listing flow
only exposes cards where `active = true`.

If card deletion is added, the recommended behavior is:

1. Deactivate the card instead of physically deleting it.
2. Keep its statements and card-expense records.
3. Keep the `CreditCardId` on existing main-API transactions.
4. Exclude inactive cards from new transaction selectors.
5. Preserve transaction history and card statement history.
6. Do not cascade-delete statements or expenses.

This prevents old transactions from losing their card reference and avoids
changing historical statement records simply because the card is no longer
available for new purchases.

If the card is already deleted without these safeguards, two results occur:

- Existing transactions keep their stored `CreditCardId`, but the card may no
  longer be accessible for a transaction detail or card lookup.
- The card-service cannot find the card if a later event uses that ID.

```mermaid
stateDiagram-v2
    [*] --> Active
    Active --> Inactive: Deactivate recommended
    Inactive --> Active: Reactivate optional
    Active --> PhysicallyDeleted: Not recommended
    PhysicallyDeleted --> [*]

    note right of Inactive
      Preserve card ID
      Preserve statements
      Preserve CardExpense records
      Hide from new-purchase selector
    end note
```

## What happens if a transaction is deleted?

Deleting a transaction in the main API performs a soft delete. The
transaction is excluded by normal database queries but remains available for
restore by an endpoint that uses `IgnoreQueryFilters()`.

The transaction domain also adds a `TransactionDeletedEvent`. Kafka delivers
it to the card-service, which searches for a card expense with the same
`transactionId`.

If an expense is found:

1. Remove the expense from the statement.
2. Subtract the expense amount from the statement total.
3. Delete the `CardExpense` row.
4. Save the updated statement.

If no expense is found, the operation is a no-op.

```mermaid
sequenceDiagram
    actor User
    participant Angular
    participant Main as .NET Main API
    participant SQL as Main SQL Database
    participant Kafka
    participant Card as Java Card-Service
    participant PG as Card PostgreSQL

    User->>Angular: Delete transaction
    Angular->>Main: DELETE /api/transactions/{id}
    Main->>SQL: Set IsDeleted=true and DeletedAt
    Main->>Kafka: Publish TransactionDeletedEvent
    Kafka-->>Card: Deliver deleted event
    Card->>PG: Find CardExpense by transactionId
    alt Expense exists
        Card->>PG: Remove expense
        Card->>PG: Subtract amount from statement total
    else Expense not found
        Card-->>Card: No-op
    end
```

## Restore behavior

The main API can restore a soft-deleted transaction. This is currently not
symmetric with deletion:

- Restore clears `IsDeleted` and `DeletedAt`.
- Restore does not publish a `TransactionRestoredEvent`.
- The card-service therefore does not re-create the removed
  `CardExpense` or re-add the amount to the statement.

For a transaction restored after deletion, the card projection will remain
wrong unless a restoration event is implemented. The recommended fix is to
publish a restore event or replay the transaction-created event with idempotent
projection logic.

```mermaid
flowchart TD
    A[Transaction deleted] --> B[Main API soft-deletes transaction]
    B --> C[Kafka deletion event]
    C --> D[CardExpense removed]
    D --> E[Statement total decreased]
    E --> F[Transaction restored]
    F --> G{Restore event implemented?}
    G -->|No| H[CardExpense stays removed - current behavior]
    G -->|Yes| I[CardExpense re-added and total recalculated]
```

## Consistency boundaries

This is an eventual-consistency flow, not a distributed transaction.

- Credit-card rows and mirror requests are committed atomically in the main
  database. Outbox publication retries until the card-service acknowledgment
  completes the row.
- The Java mirror uses the main credit-card ID and handles duplicate mirror
  messages idempotently; it acknowledges only after the database write succeeds.
- Transaction-created/deleted event publishing remains separate from this
  payment-source outbox; a transaction event can still fail after its database
  write.
- The card-expense table is keyed by `transactionId` lookup and acts as the
  projection's idempotency/removal link.

## Future implementation safeguards

1. Add explicit card deactivation and reactivation operations.
2. Prevent physical deletion of cards that still have transactions or
   statements.
3. Publish a `TransactionRestoredEvent` for symmetric restore behavior.
4. Publish update/amount-change events if transaction editing is allowed.
5. Make both created and deleted consumers idempotent.
6. Consider a dead-letter topic for events that cannot be processed.
7. Add an outbox for transaction-created/deleted events to provide the same
   delivery guarantees as payment-source mirroring.
