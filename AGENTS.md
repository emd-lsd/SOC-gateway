# AGENTS.md

Архитектурная памятка по текущему состоянию проекта для следующих итераций разработки.

## 0. Актуальный срез на 2026-05-07

Проект сейчас представляет рабочий прототип контура:

```text
traffic-generator -> Security Gateway -> Kafka raw-api-logs -> Flink anomaly detector
Flink -> Kafka security-incidents -> SOC Decision Engine -> PostgreSQL
SOC Decision Engine -> Redis block:tpp:{client_id} -> Security Gateway 403
SOC Frontend -> REST/STOMP -> SOC Decision Engine
```

Ключевое состояние реализации:
- Gateway собирает API-события, проверяет Redis-блокировки по `X-TPP-ID` и пишет `raw-api-logs`.
- Flink считает BOLA MVP по метрике `Unique_Account_IDs_Count`, robust z-score и публикует `security-incidents`.
- SOC Decision Engine сохраняет инциденты/вердикты/реакции/audit в PostgreSQL, вызывает mock/rule-based/OpenAI-compatible LLM decision client и пишет Redis-блокировки.
- SOC Frontend реализован на Vite + React + TypeScript: login, dashboard, incidents, incident details, TPP clients, reports, settings/admin.
- Backend-auth реализован через Spring Security + stateless JWT: `POST /api/auth/login`, `GET /api/auth/me`, `GET/POST /api/admin/users`.
- Dev-пользователи создаются bootstrap-сервисом при старте `soc-decision-engine`: `admin/admin123`, `operator/operator123`; настройки через `SOC_AUTH_*`.
- Frontend хранит Bearer token в `localStorage` и прокидывает `Authorization` во все REST-запросы.
- Admin cabinet показывает пользователей SOC и позволяет создавать `OPERATOR`/`ADMIN`.
- `GET /api/incidents` поддерживает серверные фильтры/сортировку, а dashboard использует `GET /api/dashboard/timeseries`.
- WebSocket handshake `/ws/**` пока public, чтобы не ломать STOMP-уведомления в локальном прототипе.

Важная эксплуатационная деталь: после изменений auth нужно обязательно пересобрать и перезапустить `soc-decision-engine`. Если при логине виден лог `No static resource api/auth/login`, значит на `8081` запущен старый jar/процесс без `AuthController`.

## Оглавление

- [0. Актуальный срез на 2026-05-07](#0-актуальный-срез-на-2026-05-07)
- [1. Назначение проекта](#1-назначение-проекта)
- [2. Текущее состояние](#2-текущее-состояние)
- [3. Структура репозитория](#3-структура-репозитория)
- [4. Инфраструктура](#4-инфраструктура)
- [5. Security Gateway](#5-security-gateway)
- [6. Traffic Generator](#6-traffic-generator)
- [7. Контракты данных](#7-контракты-данных)
- [8. Интеграции](#8-интеграции)
- [9. Запуск и smoke-проверки](#9-запуск-и-smoke-проверки)
- [10. Особенности реализации](#10-особенности-реализации)
- [11. Известные ограничения](#11-известные-ограничения)
- [12. Следующие этапы](#12-следующие-этапы)

## 1. Назначение проекта

Проект реализует прототип ВКР: систему автономного анализа аномалий и принятия решений на платформе Open Banking API.

Целевая архитектура строится вокруг событийного контура:

```text
TPP traffic -> Spring Cloud Gateway -> Kafka raw-api-logs -> Flink -> Kafka security-incidents -> SOC Decision Engine -> Redis block keys -> Gateway
```

На текущем этапе реализованы слой сбора данных, потоковая аналитика Flink и базовый SOC Decision Engine для этапа 4.

Фактическая интеграция сейчас:

```text
traffic-generator -> Gateway -> Kafka raw-api-logs -> Flink anomaly detector -> Kafka security-incidents -> SOC Decision Engine -> PostgreSQL
SOC Decision Engine -> Redis block keys -> Gateway
```

Flink связан с gateway через Kafka topic `raw-api-logs`. SOC Decision Engine связан с Flink через topic `security-incidents`, сохраняет решения в PostgreSQL и при CRITICAL-вердиктах пишет Redis-ключи блокировок.

## 2. Текущее состояние

Выполнены этап 2 и основная реализация этапа 3 из `instruction/PLAN_DEV.md`. Базовая программная часть этапа 4 готова в модуле `soc-decision-engine`; unit-тесты и сборка проходят, Flyway-миграции проверены на поднятом PostgreSQL.

Готово:
- Docker-инфраструктура: PostgreSQL, Redis, Kafka KRaft, Kafka UI, заглушка Ollama.
- Spring Cloud Gateway.
- Reactive Redis-проверка блокировок по `X-TPP-ID`.
- Асинхронная отправка сырых API-логов в Kafka topic `raw-api-logs`.
- Локальный mock core banking backend для стабильных smoke-тестов без внешнего `httpbin`.
- Python traffic generator с нормальным трафиком и BOLA-всплесками.
- Smoke-скрипты в `src/test/resources`.
- Java unit/integration tests для gateway-слоя.
- README с командами запуска и проверки.
- Аналитика этапа 3 по Apache Flink: `ANALYTICS_STAGE_3.md`.
- Аналитика этапа 4 по AI Decision Service: `ANALYTICS_STAGE_4.md`.
- Аналитика этапа 5 по SOC Frontend: `ANALYTICS_STAGE_5.md`.
- Отдельный Maven-проект `flink-anomaly-detector`.
- Unit-тесты и shaded jar для Flink anomaly detector.
- Отдельный Maven-проект `soc-decision-engine`.
- Flyway-схема PostgreSQL для `roles`, `users`, `tpp_registry`, `tpp_historical_profiles`, `incidents`, `ai_verdicts`, `automated_responses`, `soc_audit_logs`.
- Kafka consumer `security-incidents`, mock/rule-based/OpenAI-compatible decision clients, prompt Strategy, REST/WS API и Redis-блокировка.
- OpenAI-compatible client реализован через официальный SDK `com.openai:openai-java`; режим по умолчанию остается `mock-llm`.
- Смысловые observability-логи во Flink и `soc-decision-engine`: детекция инцидента, запуск decisioning, вызов mock/rule-based/LLM клиента, сохранение вердикта и выполнение Redis-блокировки.
- Базовая реализация этапа 5: `soc-frontend` на Vite + React + TypeScript, русский UI, mock-login, роли `OPERATOR`/`ADMIN`, dashboard/incidents/details/tpp/reports/settings, REST + STOMP интеграция. Admin settings читает текущую конфигурацию через `GET /api/settings/runtime`.
- Реализованы backlog-пункты 18.1/18.2 этапа 5: `GET /api/incidents` поддерживает серверные фильтры/сортировку, `GET /api/dashboard/timeseries` отдает time-series для dashboard, фронт получил UI-контролы фильтрации, сортировки, выбора метрики и периода.
- Реализована основа backlog-пункта 18.6: `soc-decision-engine` использует Spring Security + stateless JWT для SOC REST API, frontend login подключен к backend, `/api/admin/users` позволяет администратору смотреть и создавать пользователей.

Текущий результат этапа 4: при получении CRITICAL-инцидента SOC Decision Engine сохраняет инцидент, формирует structured verdict в режиме `mock-llm`, создает `automated_responses`, пишет audit log и Redis key `block:tpp:{id}`. Полный end-to-end smoke `Gateway -> raw-api-logs -> Flink -> security-incidents -> SOC Decision Engine -> Redis -> Gateway 403` успешно проверен на поднятой инфраструктуре.

## 3. Структура репозитория

Ключевые пути:

```text
docker-compose.yaml
pom.xml
README.md
AGENTS.md
ANALYTICS_STAGE_3.md
ANALYTICS_STAGE_4.md
instruction/
  CONTEXT.md
  ARCHITECTURE.md
  PLAN_DEV.md
src/main/java/com/obsecuritygateway/
  ObSecurityGatewayApplication.java
  config/KafkaTopicConfig.java
  controller/MockCoreBankingController.java
  dto/RawApiLogDto.java
  filter/SecurityAuditGlobalFilter.java
  service/RawApiLogProducer.java
src/main/resources/
  application.yaml
src/test/resources/
  smoke-common.ps1
  smoke-gateway.ps1
  smoke-traffic-generator.ps1
  smoke-blocked-generator.ps1
  smoke-flink-anomaly-detector.ps1
src/test/java/com/obsecuritygateway/
  ObSecurityGatewayApplicationTests.java
  ObSecurityGatewayIntegrationTest.java
  dto/RawApiLogDtoTest.java
  filter/SecurityAuditGlobalFilterTest.java
  service/RawApiLogProducerTest.java
flink-anomaly-detector/
  pom.xml
  src/main/java/com/obsecuritygateway/flink/
    config/AnomalyDetectorConfig.java
    job/AnomalyDetectorJob.java
    job/AnomalyDetectionProcessFunction.java
    job/UniqueAccountsWindowFunction.java
    model/
    serde/
    service/
    util/
  src/test/java/com/obsecuritygateway/flink/
soc-decision-engine/
  pom.xml
  src/main/resources/
    application.yaml
    db/migration/V1__init_soc_decision_engine.sql
    db/migration/V2__auth_operator_role.sql
  src/main/java/com/obsecuritygateway/decision/
    config/
    controller/
    dto/
    entity/
    kafka/
    notification/
    repository/
    service/
  src/test/java/com/obsecuritygateway/decision/
traffic-generator/
  requirements.txt
  traffic_generator.py
soc-frontend/
  package.json
  vite.config.ts
  src/
    app/
    entities/
    features/
    pages/
    shared/
    widgets/
soc-dashboard-wireframes/
  package.json
  src/app/components/Dashboard.tsx
  src/app/components/IncidentDetails.tsx
exmples-front/
  Mockup1.png
  Mockup2.png
  AdobeColor-My Color Theme.jpeg
```

`instruction/` содержит проектный контекст ВКР и план разработки. Папка может быть исключена из git через `.gitignore`, но локально является важным источником контекста.

## 4. Инфраструктура

Инфраструктура описана в `docker-compose.yaml`.

Сервисы:
- `ob-postgres`: PostgreSQL `15-alpine`, порт `5432`.
- `ob-redis`: Redis `7-alpine`, порт `6379`.
- `ob-kafka`: Bitnami Kafka в режиме KRaft, внешний порт `9094`.
- `ob-kafka-ui`: Kafka UI, порт `8090`.
- `ob-ollama`: Alpine-заглушка вместо настоящей Ollama, порт `11434`.

Kafka listener:
- внутри Docker-сети: `kafka:9092`;
- с хоста: `localhost:9094`.

Kafka UI:

```text
http://localhost:8090
```

## 5. Security Gateway

Модуль: основной Spring Boot проект.

Технологии:
- Java 17.
- Spring Boot 4.0.6.
- Spring Cloud Gateway Server WebFlux 5.x.
- Reactive Redis.
- Spring Kafka.

Gateway слушает порт `8080` по умолчанию.

Основной маршрут:

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: core-banking-route
              uri: forward:/mock-core
              predicates:
                - Path=/api/v1/**
              filters:
                - SetPath=/mock-core
```

Причина `forward:/mock-core`: на этапе 2 нужен стабильный локальный backend для smoke-тестов. Исходный endpoint запроса сохраняется в Kafka из `ServerHttpRequest`, поэтому потеря downstream-path для mock backend не влияет на контракт `raw-api-logs`.

### Enforcer

Файл: `SecurityAuditGlobalFilter.java`.

Логика:
- читает TPP из HTTP-заголовка `X-TPP-ID`;
- строит Redis-ключ `block:tpp:{tpp_id}`;
- через `ReactiveRedisTemplate` проверяет наличие ключа;
- если ключ есть, возвращает `403 Forbidden`;
- если ключа нет, пропускает запрос дальше.

Если `X-TPP-ID` отсутствует, используется `unknown`; Redis-проверка для `unknown` не выполняется.

### Wire Tap

Файл: `RawApiLogProducer.java`.

Логика:
- собирает `RawApiLogDto`;
- отправляет событие в Kafka topic `raw-api-logs`;
- ошибка отправки логируется и не ломает основной HTTP-запрос.

Отправка завернута в `Mono.defer`, чтобы синхронные ошибки Kafka producer не пробивали request path.

### Kafka topic creation

Файл: `KafkaTopicConfig.java`.

Создает topic `raw-api-logs` при обычном запуске приложения.

В тестах автосоздание отключено:

```java
@SpringBootTest(properties = "security.audit.kafka-topic-auto-create=false")
```

Это нужно, чтобы `mvn test` не требовал поднятую Kafka.

## 6. Traffic Generator

Модуль: `traffic-generator`.

Выбран Python, потому что для слабого компьютера отдельный CPython-процесс с `requests` легче, чем второй JVM-процесс.

Файлы:
- `requirements.txt`: только `requests`.
- `traffic_generator.py`: генератор трафика.

Поведение:
- пул клиентов: `client_A`, `client_B`, `client_C`;
- нормальный режим: раз в 1-2 секунды `GET /api/v1/accounts/{1..20}`;
- BOLA-режим: раз в 30-40 секунд один клиент делает 50-100 быстрых запросов к счетам `{1..1000}`;
- обязательно отправляется заголовок `X-TPP-ID`;
- `403` логируется как `[BLOCKED]`.

Скрипт имеет CLI-параметры для быстрых smoke-прогонов:

```powershell
python traffic-generator\traffic_generator.py --cycles 8 --attack-min-interval 1 --attack-max-interval 1 --attack-min-requests 5 --attack-max-requests 8
```

## 7. Контракты данных

Kafka topic: `raw-api-logs`.

DTO: `RawApiLogDto`.

Формат:

```json
{
  "event_id": "uuid",
  "timestamp": "2026-05-04T20:09:14.584219800Z",
  "tpp_id": "client_A",
  "http_method": "GET",
  "endpoint": "/api/v1/accounts/123",
  "response_status": 200
}
```

Важно:
- `timestamp` сериализуется ISO-строкой через `@JsonFormat(shape = JsonFormat.Shape.STRING)`;
- для Kafka JSON serializer в `pom.xml` явно добавлены Jackson 2 зависимости:
  - `jackson-databind`;
  - `jackson-datatype-jsr310`.

Это нужно из-за связки Spring Boot 4 / Spring Kafka, где Kafka serializer ожидает Jackson 2 API.

Kafka topic: `security-incidents`.

Публикуется Flink-модулем при детекции BOLA-всплеска.

Формат:

```json
{
  "incident_id": "uuid",
  "tpp_id": "client_A",
  "timestamp": "2026-05-05T10:05:00Z",
  "window_start": "2026-05-05T10:00:00Z",
  "window_end": "2026-05-05T10:05:00Z",
  "tripped_metric": "Unique_Account_IDs_Count",
  "baseline_median": 13.0,
  "baseline_mad": 1.0,
  "current_window_value": 89.0,
  "calculated_robust_z_score": 51.26,
  "threshold": 3.5,
  "algorithm": "ROBUST_Z_SCORE_MEDIAN_MAD",
  "history_windows_count": 12,
  "recent_endpoints_accessed": ["/api/v1/accounts/102"]
}
```

`incident_id` формируется детерминированно по `tpp_id + metric + window_start + window_end`. Это нужно для идемпотентного сохранения на следующем этапе. KafkaSink в прототипе использует `DeliveryGuarantee.NONE`, чтобы локальный standalone smoke не плодил повтор одной и той же записи на checkpoint.

SOC Decision Engine читает `security-incidents` как raw JSON, сохраняет исходное событие в `incidents.raw_incident_json` и нормализует ключевые поля в отдельные колонки.

Structured verdict хранится в `ai_verdicts`:

```json
{
  "risk_level": "CRITICAL",
  "confidence_score": 0.97,
  "attack_type": "BOLA",
  "recommended_action": "IMMEDIATE_BLOCK",
  "block_ttl_seconds": 3600,
  "reasoning_summary": "Mock LLM verdict: abnormal unique account fan-out detected."
}
```

Автоматическая реакция хранится отдельно в `automated_responses`, чтобы не смешивать вывод LLM и фактически выполненное действие. Redis key для gateway:

```text
block:tpp:{tpp_id}
```

## 8. Интеграции

### Redis

Используется для блокировок TPP.

Ключ:

```text
block:tpp:{tpp_id}
```

Пример ручной блокировки:

```powershell
docker exec ob-redis redis-cli SET block:tpp:client_A 1 EX 60
```

Снятие:

```powershell
docker exec ob-redis redis-cli DEL block:tpp:client_A
```

### Kafka

Gateway отправляет все API-события в `raw-api-logs`.

Чтение:

```powershell
docker exec ob-kafka kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic raw-api-logs --from-beginning --max-messages 10 --timeout-ms 8000
```

При `--from-beginning` выводятся старые сообщения из предыдущих прогонов. Это нормально для текущих smoke-тестов.

`TimeoutException` после `Processed a total of N messages` означает, что consumer дождался таймаута без новых сообщений. Это не ошибка smoke-теста, если нужные JSON-события перед этим были выведены.

### PostgreSQL

PostgreSQL используется модулем `soc-decision-engine`.

Flyway-миграция `soc-decision-engine/src/main/resources/db/migration/V1__init_soc_decision_engine.sql` создает таблицы:
- `roles`;
- `users`;
- `tpp_registry`;
- `tpp_historical_profiles`;
- `incidents`;
- `ai_verdicts`;
- `automated_responses`;
- `soc_audit_logs`.

Миграция `V2__auth_operator_role.sql` добавляет роль `OPERATOR` для frontend/backend role model. Первые пользователи не зашиваются SQL-миграцией: их создает `AuthBootstrapService` при старте приложения, если `SOC_AUTH_BOOTSTRAP_ENABLED=true`.

Gateway PostgreSQL напрямую не использует.

### Ollama

Сейчас это Alpine-заглушка, чтобы не расходовать ресурсы слабого компьютера.

Настоящая LLM-интеграция через OpenRouter проверена smoke-прогоном. По умолчанию `soc-decision-engine` все равно работает в режиме `mock-llm`; внешний OpenAI-compatible provider настраивается через `soc.llm.*`, `SOC_LLM_API_KEY` или локальный `.env-llm` с `LLM_OPEN_ROUTER=...`.

## 9. Запуск и smoke-проверки

### Инфраструктура

```powershell
docker compose up -d
docker compose ps
```

### Gateway

```powershell
.\mvnw.cmd spring-boot:run
```

### Python generator

```powershell
cd traffic-generator
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
python traffic_generator.py
```

### Полный локальный workflow

Для реального ручного прогона всей текущей связки:

```powershell
docker compose up -d
.\mvnw.cmd spring-boot:run
```

В отдельном терминале:

```powershell
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml package -DskipTests
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --window-size=PT30S --window-slide=PT10S --min-history-windows=3 --history-capacity=20 --min-absolute-increase=5 --watermark-out-of-orderness=PT1S
```

В третьем терминале:

```powershell
.\mvnw.cmd -f .\soc-decision-engine\pom.xml package -DskipTests
java -jar soc-decision-engine\target\soc-decision-engine-0.0.1-SNAPSHOT.jar --soc.decision.mode=mock-llm
```

В четвертом терминале:

```powershell
python traffic-generator\traffic_generator.py --gateway-url http://localhost:8080 --attack-min-interval 1 --attack-max-interval 1 --attack-min-requests 20 --attack-max-requests 30
```

Проверка результатов:

```powershell
docker exec ob-kafka kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic raw-api-logs --from-beginning --max-messages 20 --timeout-ms 8000
docker exec ob-kafka kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic security-incidents --from-beginning --max-messages 10 --timeout-ms 15000
docker exec ob-redis redis-cli GET block:tpp:client_A
```

Для обычной работы Flink можно запускать без CLI-переопределений: тогда используются настройки из `flink-anomaly-detector/src/main/resources/application.yaml` с окнами `PT5M/PT1M`.

### Smoke scripts

Скрипты лежат в `src/test/resources`.

Запуск:

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-gateway.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-traffic-generator.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-blocked-generator.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-soc-decision-engine.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-full-contour.ps1
```

Скрипты:
- требуют поднятые Docker-контейнеры;
- сами собирают jar;
- запускают gateway на `18080`;
- после проверки останавливают запущенный ими gateway;
- пишут логи в `target/`.

Если `18080` занят:

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-gateway.ps1 -Port 18081
```

### Java tests

Команда:

```powershell
.\mvnw.cmd test
```

Покрытие:
- `RawApiLogDtoTest`: JSON-контракт `raw-api-logs`.
- `RawApiLogProducerTest`: отправка Kafka-события и подавление ошибок producer path.
- `SecurityAuditGlobalFilterTest`: allow/block/fail-open/unknown TPP.
- `ObSecurityGatewayIntegrationTest`: реальный Spring WebFlux/Gateway context на random port с mock Redis/Kafka beans.

Java-тесты не требуют Docker. Smoke-скрипты требуют Docker.

### Flink tests

Команды:

```powershell
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml test
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml package -DskipTests
```

Покрытие:
- расчет median/MAD/Robust Z-Score;
- fallback при `MAD = 0`;
- извлечение account id из `/api/v1/accounts/{id}`;
- cold start профиля;
- запрет добавления аномального окна в baseline;
- JSON-контракт `security-incidents`.

### SOC Decision Engine tests

Команда:

```powershell
.\mvnw.cmd -f .\soc-decision-engine\pom.xml test
```

Покрытие:
- rule-based decision;
- mock LLM mode;
- OpenAI-compatible client компилируется через официальный OpenAI Java SDK;
- opt-in provider integration test `OpenAiCompatibleDecisionClientProviderIT`;
- structured verdict validation;
- prompt strategy resolution;
- Kafka payload normalization для BOM/whitespace;
- Redis key/value/TTL;
- lightweight Spring context без Docker, Kafka listener и Flyway.

### Flink smoke

Требует поднятые контейнеры. Скрипт запускает Flink job с короткими окнами и сам пишет тестовые события в Kafka:

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-flink-anomaly-detector.ps1
```

### Full contour smoke

Требует поднятые `ob-postgres`, `ob-redis`, `ob-kafka`, `ob-kafka-ui`. Скрипт запускает временные gateway/Flink/SOC-процессы, использует изолированные Kafka topics, отправляет baseline и BOLA через gateway и проверяет итоговый `403`.

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-full-contour.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-full-contour.ps1 -DecisionMode rule-based
```

### LLM provider smoke

Требует `.env-llm` в корне проекта с ключом `LLM_OPEN_ROUTER=sk-...`. Скрипт не печатает ключ, выставляет `SOC_LLM_API_KEY` только в текущем процессе и запускает opt-in JUnit-тест реального provider call.

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-llm-provider.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-soc-decision-engine.ps1 -DecisionMode llm -TppId smoke_stage4_llm_client
```

## 10. Особенности реализации

1. Gateway route настроен через новый namespace Spring Cloud Gateway 5:

```yaml
spring.cloud.gateway.server.webflux.routes
```

Старый namespace `spring.cloud.gateway.routes` не подхватывался в этой версии.

2. Mock backend сделан внутри приложения:

```text
/mock-core
```

Это снижает зависимость от внешней сети и делает smoke-тесты повторяемыми.

3. Kafka topic создается приложением через `NewTopic`, но в тестах отключается свойством:

```text
security.audit.kafka-topic-auto-create=false
```

4. Ошибки Kafka producer не должны ломать HTTP-запросы. Это важно для wire tap pattern.

5. `instruction/PLAN_DEV.md` актуализирован: этап 2 отмечен выполненным.

6. `README.md` содержит пользовательские команды, а этот файл хранит более архитектурный контекст.

7. Flink-модуль сделан отдельным Maven-проектом, а не частью gateway. Это снижает связанность и позволяет запускать потоковую аналитику отдельным JVM-процессом.

8. Для BOLA MVP учитываются только успешные `2xx` события, чтобы уже заблокированный `403` трафик не искажал профиль.

9. Аномальное окно не добавляется в историю профиля. Это соответствует проектной логике защиты baseline от отравления.

10. Конфигурация Flink-модуля зафиксирована в `flink-anomaly-detector/src/main/resources/application.yaml`. Порядок переопределения: `application.yaml -> environment variables -> CLI arguments`. Для внешнего файла используется `--config=path\to\application.yaml`. Для локального прототипа по умолчанию стоит `parallelism: 1`, чтобы event-time watermark не зависал на пустых source-subtasks и чтобы не раздувать нагрузку на слабом компьютере.

11. Логирование Flink управляется параметром `flink-anomaly-detector.logging.level`, env `FLINK_LOG_LEVEL` или CLI `--log-level=debug`. Уровень применяется к пакету `com.obsecuritygateway.flink`; сторонние Flink/Kafka логи по умолчанию остаются на `WARN`.

12. Логирование `soc-decision-engine` управляется переменными `SOC_LOG_LEVEL`, `SOC_ROOT_LOG_LEVEL`, `SOC_KAFKA_LOG_LEVEL`, `SOC_HIBERNATE_LOG_LEVEL`. По умолчанию бизнес-логи проекта идут на `INFO`, root/Kafka/Hibernate приглушены до `WARN`.

13. Этап 5 спланирован в `ANALYTICS_STAGE_5.md`. Рекомендуемый фронт-модуль: `soc-frontend` как отдельный Vite + React + TypeScript проект. `soc-dashboard-wireframes/` использовать как дизайн-референс и источник отдельных UI-паттернов, но не как финальную кодовую базу. Папку `exmples-front/` не переименовывать.

14. Продуктовые решения по фронту: интерфейс полностью русский, основная тема темная с заложенной поддержкой инвертированной темы через theme-provider/CSS variables, `/login` обязателен, роли `OPERATOR` и `ADMIN` закладываются сразу. `OPERATOR` может подтверждать блокировку инцидента через `POST /api/incidents/{incidentId}/block`. `ADMIN` имеет кабинет runtime-настроек алгоритма, TTL, decision mode, LLM provider/model, users/roles и observability; до появления settings API часть параметров read-only.

15. Для фронта добавлены backend endpoints: `POST /api/auth/login`, `GET /api/auth/me`, `GET/POST /api/admin/users`, `GET /api/dashboard/summary`, `GET /api/dashboard/timeseries`, фильтруемый `GET /api/incidents`, расширенный `GET /api/incidents/{incidentId}`, `POST /api/incidents/{incidentId}/block`, `GET /api/tpp`, `GET /api/settings/runtime`. `POST /api/incidents/{incidentId}/block` выполняет Redis block, обновляет incident/response и пишет audit.

16. `soc-decision-engine` логирует `/api/**` запросы через `ApiRequestLoggingFilter`: метод, путь, статус, время выполнения. `ApiExceptionHandler` возвращает структурированный JSON error response и пишет stacktrace в лог, чтобы ошибки фронта были видны в backend-консоли.

17. После ручной проверки фронта исправлены UX/data issues: toast новых инцидентов auto-hide примерно через 7 секунд, `/api/incidents` сортируется по `createdAt DESC`, dashboard строится по последним инцидентам, TPP status для UI вычисляется по живому Redis key, карточка инцидента получает `tppCurrentlyBlocked/tppBlockTtlSeconds`, mock-LLM summary переведен на русский. Prompt для реального OpenAI-compatible provider также требует русские `reasoning_text`, `reasoning_summary`, `operator_note`; enum-поля остаются английскими.

18. Auth details: роли `ADMIN` и `OPERATOR`; dev bootstrap users по умолчанию `admin/admin123` и `operator/operator123`, переопределяются через `SOC_AUTH_*`. JWT подписывается HMAC SHA-256 секретом `SOC_AUTH_JWT_SECRET`, TTL `SOC_AUTH_TOKEN_TTL`. WebSocket handshake `/ws/**` пока public, чтобы не ломать STOMP-уведомления в локальном прототипе.

## 11. Известные ограничения

- Gateway сейчас не делает реальную авторизацию TPP; `X-TPP-ID` является тестовым идентификатором.
- Mock backend всегда возвращает успешный ответ и не моделирует реальную банковскую бизнес-логику.
- BOLA-детекция реализована во Flink-модуле по одной активной метрике `Unique_Account_IDs_Count`. Метрики `Request_Rate`, `Failed_Auth_Count`, `Unique_Endpoint_Count` пока backlog.
- Полный контур `Gateway -> raw-api-logs -> Flink -> security-incidents -> SOC Decision Engine -> Redis -> Gateway 403` уже проверялся вручную/smoke, но после auth-доработок frontend login требует пересборки и перезапуска актуального `soc-decision-engine` jar.
- Внешний LLM provider через OpenRouter подключен и проверен, но рабочий режим по умолчанию `mock-llm`, чтобы локальный контур не зависел от сети и API-ключа.
- BFLA prompt strategy заложена как расширение, но Flink сейчас публикует только BOLA-метрику `Unique_Account_IDs_Count`.
- PostgreSQL задействован `soc-decision-engine`; gateway PostgreSQL напрямую не использует.
- Ollama остается заглушкой и не расходует память.
- Kafka topic читается smoke-скриптами с начала, поэтому в выводе могут быть старые сообщения.
- SOC frontend auth уже backend-based через Spring Security + JWT, но WebSocket handshake `/ws/**` пока public; STOMP-auth остается отдельной доработкой.
- Admin cabinet умеет смотреть и создавать пользователей, но пока нет смены пароля, отключения/удаления пользователей и аудита admin user-management действий.
- Runtime settings API пока read-only: `GET /api/settings/runtime`; изменение TTL, decision mode, thresholds и provider/model из UI еще не реализовано.
- Default dev-учетки `admin/admin123` и `operator/operator123` предназначены только для локального прототипа и должны переопределяться через `SOC_AUTH_*` вне локального smoke.
- Если при frontend login в backend-логах видно `No static resource api/auth/login`, значит на `8081` запущен старый jar/процесс без `AuthController`.
- Frontend production build проверен командой `npm.cmd run build`. Если PowerShell блокирует `npm.ps1`, использовать `npm.cmd`.
- `ripgrep` в текущем окружении недоступен; для поиска использовались PowerShell-команды.

## 12. Следующие этапы

Ближайшие задачи:
- пересобрать и прогнать актуальный `soc-decision-engine` вместе с `soc-frontend`, проверить login `admin/admin123` и `operator/operator123`, admin users UI и существующие SOC-сценарии;
- прогнать полный ручной контур после auth-доработок: `traffic-generator -> gateway -> raw-api-logs -> Flink -> security-incidents -> soc-decision-engine -> Redis -> gateway 403 -> frontend notification`;
- усилить auth: auto-logout/redirect при `401/403`, смена пароля, отключение/удаление пользователей, аудит admin user-management действий, STOMP-auth;
- добавить mutable runtime settings API для admin cabinet: TTL, decision mode, LLM provider/model, thresholds, observability; явно разделить hot settings и настройки, требующие restart;
- добавить фильтры TPP по актуальной Redis-блокировке и поиску client id;
- расширить Flink-метрики: `Request_Rate`, `Failed_Auth_Count`, `Unique_Endpoint_Count` помимо `Unique_Account_IDs_Count`;
- расширить dashboard analytics под новые Flink/raw metrics;
- расширить severity/modeling: сценарии `LOW/MEDIUM/HIGH/CRITICAL`, `MANUAL_REVIEW`, некритические аномалии без блокировки;
- для реального provider mode выбрать финальную бесплатную модель из `PROVIDERS.md` и зафиксировать ее в конфигурации/тексте ВКР;
- развить Reports, CSV export и frontend unit/component/Playwright tests.

Этап 4 реализовывался по `ANALYTICS_STAGE_4.md`: там зафиксированы границы `soc-decision-engine`, схема PostgreSQL, контракты structured verdict, LLM/API варианты, rule-based fallback и smoke-критерии полного контура. Аналитика этапа 4 сверена с PDF-разделами 2.3.3, 2.3.4, 2.4.4 и 2.5: в модель данных возвращены `roles`, `users`, `tpp_historical_profiles`, `automated_responses`; также подтвержден паттерн Strategy для `BolaPromptStrategy`/`BflaPromptStrategy` и добавлен режим `mock-llm` для работы без внешнего API-ключа.
