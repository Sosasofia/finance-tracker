# Credit Card and Transaction Flow

This document describes the ownership and synchronization flow between
FinanceTracker, the Java card-service, and Kafka.

## Current model

The main API owns transactions and stores an optional `CreditCardId` on each
credit-card purchase. The card-service owns cards, statements, and the
card-expense projection. The transaction ID is the correlation key used to
keep the projection synchronized.

```mermaid
flowchart LR
    U[Frontend] -->|X-User-Id| C[Java card-service]
    U -->|authenticated cookie| A[.NET main API]
    A -->|finance.transactions.created| K[Kafka]
    A -->|finance.transactions.deleted| K
    K -->|created/deleted events| C
    C --> P[(PostgreSQL)]
    A --> M[(Main SQL database)]
```

## Create a credit-card transaction

The frontend sends the selected card ID when `isCreditCardPurchase` is true.
The main API stores both values and publishes a
`finance.transactions.created` event.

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
    Main->>Main: Validate user, category, payment method and card ID
    Main->>SQL: Save transaction with CreditCardId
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

- The transaction is saved and published only after the main database save.
- Kafka publication failures are currently returned as service failures.
- The card-service acknowledges consumed events after processing.
- Kafka records are not replayed automatically if card data is missing at the
  exact processing time.
- Duplicate events may be possible, so projection code should be idempotent.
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
7. Add outbox/inbox patterns if stronger delivery guarantees are required.
