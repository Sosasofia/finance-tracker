# 🚀 Local Setup Guide: Main Service, Kafka, and Microservices

This guide explains how to run **all services in the FinanceTracker ecosystem on your local machine**: the container infrastructure (Kafka, Zookeeper, PostgreSQL, Azurite, Aspire), the main backend (.NET), the credit card microservice (Java Spring Boot), the notification microservice (.NET), and the frontend (Angular).

---

## 🗺️ Services and Ports

| Component | Technology | Port / URL | Start command |
|---|---|---|---|
| **Kafka Broker** | Confluent Kafka | `localhost:9092` | `docker compose up -d` |
| **Kafka UI** | Provectus Kafka-UI | [http://localhost:8090](http://localhost:8090) | `docker compose up -d` |
| **PostgreSQL (Cards)** | PostgreSQL 16 | `localhost:5433` (DB: `carddb`) | `docker compose up -d` |
| **Azurite (Blob Storage)** | Azure Storage Emulator | `localhost:10000` | `docker compose up -d` |
| **Aspire Dashboard** | OpenTelemetry Dashboard | [http://localhost:18888](http://localhost:18888) | `docker compose up -d` |
| **Main Backend** | .NET 8 (Transactions API) | [https://localhost:7036/swagger](https://localhost:7036/swagger) | `dotnet run --project backend/FinanceTracker.Server --launch-profile api` |
| **Card Service** | Java 21 + Spring Boot 3 | [http://localhost:8081](http://localhost:8081) | `./mvnw spring-boot:run` |
| **Notification Service** | .NET (Kafka Consumer) | [http://localhost:5162/health](http://localhost:5162/health) | `dotnet run --project services/FinanceTracker.NotificationService` |
| **Frontend SPA** | Angular 17+ | [http://localhost:4200](http://localhost:4200) | `npm start` |

---

## 📋 Steps to Start the Ecosystem

### Step 1: Start the Infrastructure (Docker Compose)

From the repository root, run:

```powershell
docker compose up -d
```

> **Note:** This starts the following services in the background:
> - `ft-zookeeper` and `ft-kafka` (event broker)
> - `ft-kafka-ui` (web console for monitoring topics)
> - `ft-card-postgres` (PostgreSQL database for the Java service)
> - `azurite_storage` (receipt storage)
> - `aspire-dashboard` (metrics and traces)

Check that the containers are healthy:
```powershell
docker compose ps
```

---

### Step 2: Initialize Kafka Topics (First Run Only)

If this is your first time starting Kafka, initialize all topics automatically by running the repository script:

**En Windows (PowerShell):**
```powershell
powershell -ExecutionPolicy Bypass -File ./infrastructure/kafka/init-topics.ps1
```

**On Linux / macOS / Git Bash:**
```bash
bash infrastructure/kafka/init-topics.sh
```

The script creates the following topics with 3 partitions and a replication factor of 1:
- `finance.transactions.created`
- `finance.transactions.deleted`
- `finance.transactions.updated`
- `finance.cards.alerts`
- `finance.cards.sync-requested`
- `finance.cards.sync-acknowledged`

You can verify that the topics exist by opening **Kafka UI** in your browser:
👉 [http://localhost:8090](http://localhost:8090)

---

### Step 3: Start the Microservices (Separate Terminals)

Open separate tabs or terminals in your development environment so you can view each process's logs in real time:

#### 💻 Terminal 1: Main Backend (.NET Transaction Service)
```powershell
dotnet run --project backend/FinanceTracker.Server --launch-profile api
```
- **Swagger**: [https://localhost:7036/swagger](https://localhost:7036/swagger)
- **Role**: Manages authentication, categories, and transactions. When a transaction is created or deleted, it publishes events to Kafka on `finance.transactions.created`.

---

#### ☕ Terminal 2: Card Service (Java 21 + Spring Boot)
```powershell
$env:JAVA_HOME = "C:\Users\Usuario\.jdks\openjdk-27.0.1.1"
cd services/card-service
./mvnw spring-boot:run
```
- **REST endpoints**: [http://localhost:8081/api/credit-cards](http://localhost:8081/api/credit-cards)
- **Health check**: [http://localhost:8081/api/credit-cards/health](http://localhost:8081/api/credit-cards/health)
- **Role**: Consumes `finance.transactions.created` to assign card purchases to monthly statements. It publishes limit alerts to `finance.cards.alerts`.

---

#### 🔔 Terminal 3: Notification Service (.NET)
```powershell
dotnet run --project services/FinanceTracker.NotificationService
```
- **Health check**: [http://localhost:5162/health](http://localhost:5162/health)
- **Role**: A background service that listens to `finance.transactions.created`. If an expense exceeds $50,000, it generates a high-value alert.

---

#### 🎨 Terminal 4 (Optional): Angular Frontend
```powershell
cd frontend
npm start
```
- **Web application**: [http://localhost:4200](http://localhost:4200)

---

## 🧪 Test the End-to-End Flow

To verify that all services communicate correctly through Kafka:

### 1. Register a card with the Java service
Run this in PowerShell:

```powershell
curl -X POST http://localhost:8081/api/credit-cards `
  -H "Content-Type: application/json" `
  -H "X-User-Id: 00000000-0000-0000-0000-000000000001" `
  -d '{"bankName":"Santander","network":"Visa","alias":"Mi Visa","lastFourDigits":"1234","creditLimit":500000,"closingDay":20,"dueDay":5}'
```

### 2. Create a card expense in the .NET backend
Use Swagger ([https://localhost:7036/swagger](https://localhost:7036/swagger)) or curl:

```powershell
# Create a transaction marked as a credit card purchase
# POST https://localhost:7036/api/transactions
# Payload:
# "name": "Notebook Dell", "amount": 120000, "type": "Expense", "isCreditCardPurchase": true
```

### 3. Observe the event flow in real time:
1. **.NET backend terminal**: Records the expense and prints `Event published → finance.transactions.created`.
2. **Kafka UI ([http://localhost:8090](http://localhost:8090))**: Displays the JSON message in the topic.
3. **Java (Card Service) terminal**: Receives the event and prints `💳 Expense assigned to card Santander (**** 1234) | Statement total: $120000.00`.
4. **.NET (Notification Service) terminal**: Receives the event and prints `⚠️ HIGH VALUE EXPENSE: User ... spent $120000 on 'Notebook Dell'`.
5. **Retrieve notifications**:
   ```powershell
   curl http://localhost:5162/api/notification/user/00000000-0000-0000-0000-000000000001
   ```

---

## 🛑 Stop the Infrastructure

When you finish your development session:

```powershell
# Stop the Docker containers without deleting data volumes
docker compose stop

# Or remove the containers entirely:
docker compose down
```
