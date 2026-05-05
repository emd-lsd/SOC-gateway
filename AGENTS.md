# AGENTS.md

Архитектурная памятка по текущему состоянию проекта для следующих итераций разработки.

## Оглавление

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
TPP traffic -> Spring Cloud Gateway -> Kafka raw-api-logs -> Flink -> Kafka security-incidents -> AI Decision Service -> Redis block keys -> Gateway
```

На текущем этапе реализован слой сбора данных: gateway, Redis-enforcer, Kafka wire tap и генератор синтетического трафика.
Также добавлен базовый модуль потоковой аналитики Flink для этапа 3.

Фактическая интеграция сейчас:

```text
traffic-generator -> Gateway -> Kafka raw-api-logs -> Flink anomaly detector -> Kafka security-incidents
Redis block keys -> Gateway
```

Flink уже связан с gateway через Kafka topic `raw-api-logs`. Полный контур реагирования пока не замкнут: `security-incidents` еще не обрабатывается AI Decision Service, и Flink сам не пишет Redis-ключи блокировок.

## 2. Текущее состояние

Выполнен этап 2 из `instruction/PLAN_DEV.md`. Основная реализация этапа 3 готова и проверена на поднятой Docker-инфраструктуре.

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
- Отдельный Maven-проект `flink-anomaly-detector`.
- Unit-тесты и shaded jar для Flink anomaly detector.

Текущий результат этапа 3: BOLA-детекция работает как отдельный JVM-процесс, читает реальные gateway-события из `raw-api-logs` и публикует технические инциденты в `security-incidents`. Автоматическая блокировка по этим инцидентам будет реализовываться следующим модулем.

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
traffic-generator/
  requirements.txt
  traffic_generator.py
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

Контейнер уже есть, но текущий gateway на этапе 2 PostgreSQL не использует.

Будет нужен на этапе AI Decision Service для хранения инцидентов, вердиктов и аудита.

### Ollama

Сейчас это Alpine-заглушка, чтобы не расходовать ресурсы слабого компьютера.

Настоящая LLM-интеграция относится к будущему этапу AI Decision Service.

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
python traffic-generator\traffic_generator.py --gateway-url http://localhost:8080 --attack-min-interval 1 --attack-max-interval 1 --attack-min-requests 20 --attack-max-requests 30
```

Проверка результатов:

```powershell
docker exec ob-kafka kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic raw-api-logs --from-beginning --max-messages 20 --timeout-ms 8000
docker exec ob-kafka kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic security-incidents --from-beginning --max-messages 10 --timeout-ms 15000
```

Для обычной работы Flink можно запускать без CLI-переопределений: тогда используются настройки из `flink-anomaly-detector/src/main/resources/application.yaml` с окнами `PT5M/PT1M`.

### Smoke scripts

Скрипты лежат в `src/test/resources`.

Запуск:

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-gateway.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-traffic-generator.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-blocked-generator.ps1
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

### Flink smoke

Требует поднятые контейнеры. Скрипт запускает Flink job с короткими окнами и сам пишет тестовые события в Kafka:

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-flink-anomaly-detector.ps1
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

## 11. Известные ограничения

- Gateway сейчас не делает реальную авторизацию TPP; `X-TPP-ID` является тестовым идентификатором.
- Mock backend всегда возвращает успешный ответ и не моделирует реальную банковскую бизнес-логику.
- BOLA-детекция реализована в Flink-модуле и проверена smoke-прогоном через Kafka.
- Topic `security-incidents` пока является конечной точкой этапа 3: AI Decision Service еще не читает инциденты и не пишет Redis-блокировки.
- Автоматическая блокировка TPP по результатам Flink пока отсутствует; Redis-блокировки создаются вручную или будут создаваться будущим AI Decision Service.
- PostgreSQL и Ollama пока не задействованы приложением.
- Kafka topic читается smoke-скриптами с начала, поэтому в выводе могут быть старые сообщения.
- `ripgrep` в текущем окружении недоступен; для поиска использовались PowerShell-команды.

## 12. Следующие этапы

Следующий большой модуль:
- AI Decision Service;
- PostgreSQL persistence;
- Redis-команды блокировки по вердиктам;
- REST/WS API;
- SOC frontend.

Перед реализацией этапа 4 использовать `ANALYTICS_STAGE_4.md`: там зафиксированы границы `soc-decision-engine`, схема PostgreSQL, контракты structured verdict, LLM/API варианты, rule-based fallback и smoke-критерии полного контура.
Аналитика этапа 4 сверена с PDF-разделами 2.3.3, 2.3.4, 2.4.4 и 2.5: в модель данных возвращены `roles`, `users`, `tpp_historical_profiles`, `automated_responses`; также подтвержден паттерн Strategy для `BolaPromptStrategy`/`BflaPromptStrategy` и добавлен режим `mock-llm` для работы без внешнего API-ключа.
