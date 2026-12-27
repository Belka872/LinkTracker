# LinkTracker

A Telegram bot that watches GitHub repositories and Stack Overflow questions and notifies subscribers when something changes. Users can add tags and filters to each subscription.

Course project for the T-Bank Backend Academy (Java), February–June 2026, built on top of the course starter template.

## Architecture

```text
GitHub / Stack Overflow
          |
      scrapper --(link.raw-updates)--> ai-agent --(link.processed-updates)--> bot --> Telegram
          |
     PostgreSQL, Valkey
```

| Module | Responsibility |
|---|---|
| `scrapper` | Stores chats, links, tags and filters, polls external APIs and publishes updates |
| `ai-agent` | Filters, prioritizes and groups updates, and summarizes long ones |
| `bot` | Handles Telegram commands and delivers notifications |
| `avro-contract` | Shared Avro schema of the Kafka messages |

## Highlights

- **Reliable delivery:** transactional outbox in PostgreSQL, retries and dead-letter topics in Kafka
- **Two interchangeable data access layers:** Spring JDBC and Spring Data JPA, selected with `ACCESS_TYPE`
- **Resilience:** circuit breakers, retries and rate limiting (Resilience4j)
- **Caching:** link lists cached in a Valkey cluster
- **AI summaries:** OpenAI-compatible API with a local fallback when the call fails
- **Observability:** Prometheus metrics, Grafana dashboards and alerting
- **Tests:** unit, HTTP and Testcontainers integration tests

**Stack:** Java 25, Spring Boot 4, Kafka, Avro, Schema Registry, PostgreSQL, Liquibase, Valkey, Prometheus, Grafana, Docker Compose, Maven.

## Bot commands

| Command | Action |
|---|---|
| `/start` | Start using the bot |
| `/help` | List available commands |
| `/track` | Start tracking a link |
| `/untrack` | Stop tracking a link |
| `/list` | Show tracked links |
| `/cancel` | Cancel the current dialogue |

## Running locally

Requirements: JDK 25 and Docker.

```bash
docker compose up -d
./mvnw package -DskipTests
```

Set the environment variables below, then start each service in its own terminal:

```bash
java -jar scrapper/target/scrapper-0.0.1.jar
java -jar ai-agent/target/ai-agent-0.0.1.jar
java -jar bot/target/bot-0.0.1-exec.jar
```

| Variable | Service | Purpose |
|---|---|---|
| `TELEGRAM_TOKEN` | bot | Telegram bot token |
| `GITHUB_TOKEN` | scrapper | GitHub API token |
| `STACKOVERFLOW_KEY`, `STACKOVERFLOW_ACCESS_KEY` | scrapper | Stack Exchange API credentials |
| `ACCESS_TYPE` | scrapper | `SQL` (default) or `ORM` |
| `NOTIFICATION_STRATEGY` | scrapper | `kafka` (default) or `http` |
| `OPENAI_API_KEY`, `OPENAI_BASE_URL`, `OPENAI_MODEL` | ai-agent | Summarization API settings |

Grafana runs at http://localhost:3000, Prometheus at http://localhost:9090 and Kafka UI at http://localhost:8088. The credentials in `docker-compose.yml` are for local development only.

## Tests

```bash
./mvnw clean verify
```

Integration tests start PostgreSQL, Kafka and Valkey in containers, so Docker must be running.
