#!/bin/bash
set -e

KAFKA_CONTAINER="ft-kafka"
BOOTSTRAP="localhost:9092"

echo "⏳ Waiting for Kafka to be ready..."
sleep 10

echo "📦 Creating Kafka topics..."

docker exec $KAFKA_CONTAINER kafka-topics \
  --create --if-not-exists \
  --bootstrap-server $BOOTSTRAP \
  --topic finance.transactions.created \
  --partitions 3 --replication-factor 1

docker exec $KAFKA_CONTAINER kafka-topics \
  --create --if-not-exists \
  --bootstrap-server $BOOTSTRAP \
  --topic finance.transactions.deleted \
  --partitions 3 --replication-factor 1

docker exec $KAFKA_CONTAINER kafka-topics \
  --create --if-not-exists \
  --bootstrap-server $BOOTSTRAP \
  --topic finance.transactions.updated \
  --partitions 3 --replication-factor 1

docker exec $KAFKA_CONTAINER kafka-topics \
  --create --if-not-exists \
  --bootstrap-server $BOOTSTRAP \
  --topic finance.cards.alerts \
  --partitions 3 --replication-factor 1

docker exec $KAFKA_CONTAINER kafka-topics \
  --create --if-not-exists \
  --bootstrap-server $BOOTSTRAP \
  --topic finance.cards.sync-requested \
  --partitions 3 --replication-factor 1

docker exec $KAFKA_CONTAINER kafka-topics \
  --create --if-not-exists \
  --bootstrap-server $BOOTSTRAP \
  --topic finance.cards.sync-acknowledged \
  --partitions 3 --replication-factor 1

echo "✅ Topics created successfully"
docker exec $KAFKA_CONTAINER kafka-topics --list --bootstrap-server $BOOTSTRAP