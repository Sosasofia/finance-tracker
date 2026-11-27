$ErrorActionPreference = "Stop"

$KafkaContainer = "ft-kafka"
$Bootstrap = "localhost:9092"

Write-Host "⏳ Waiting for Kafka to be ready..." -ForegroundColor Yellow
Start-Sleep -Seconds 3

Write-Host "📦 Creating Kafka topics..." -ForegroundColor Cyan

$Topics = @(
    "finance.transactions.created",
    "finance.transactions.deleted",
    "finance.transactions.updated",
    "finance.cards.alerts",
    "finance.cards.sync-requested",
    "finance.cards.sync-acknowledged",
)

foreach ($Topic in $Topics) {
    docker exec $KafkaContainer kafka-topics `
        --create --if-not-exists `
        --bootstrap-server $Bootstrap `
        --topic $Topic `
        --partitions 3 --replication-factor 1
}

Write-Host "✅ Topics created successfully:" -ForegroundColor Green
docker exec $KafkaContainer kafka-topics --list --bootstrap-server $Bootstrap
