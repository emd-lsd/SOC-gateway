# Open Banking Security Gateway

Рабочий прототип ВКР: система автономного анализа аномалий и принятия решений на платформе Open Banking API.

## Текущее состояние

Реализован этап 2 из `instruction/PLAN_DEV.md`: слой сбора данных.
Базовая реализация этапа 3 вынесена в `flink-anomaly-detector/`; аналитика этапа: [ANALYTICS_STAGE_3.md](ANALYTICS_STAGE_3.md).
Базовая реализация этапа 4 вынесена в `soc-decision-engine/`; аналитика этапа: [ANALYTICS_STAGE_4.md](ANALYTICS_STAGE_4.md).
Этап 4 сверялся с PDF-проектированием: модель данных расширена до `roles/users/tpp_historical_profiles/automated_responses`, а для LLM предусмотрены режимы `mock-llm`, `rule-based` и внешний provider.

Готово:
- Docker-инфраструктура: PostgreSQL, Redis, Kafka KRaft, Kafka UI, заглушка Ollama.
- Spring Cloud Gateway на порту `8080`.
- Enforcer-фильтр: проверяет Redis-ключ `block:tpp:{tpp_id}` по заголовку `X-TPP-ID`; при наличии ключа возвращает `403`.
- Wire Tap: отправляет метаданные запросов в Kafka topic `raw-api-logs`.
- Локальный mock core banking backend для smoke-тестов.
- Python traffic generator в `traffic-generator/`.
- Apache Flink anomaly detector: читает `raw-api-logs`, считает `Unique_Account_IDs_Count` по окнам и публикует инциденты в `security-incidents`.
- SOC Decision Engine: читает `security-incidents`, сохраняет инциденты/вердикты в PostgreSQL, в режиме `mock-llm` формирует structured verdict и пишет Redis-блокировку `block:tpp:{id}`.

## Текущая взаимосвязь модулей

Фактическая рабочая цепочка на текущем этапе:

```text
traffic-generator -> Security Gateway -> mock-core backend
                                      -> Kafka raw-api-logs -> Flink anomaly detector
                                      -> Kafka security-incidents -> SOC Decision Engine
                                      -> PostgreSQL
                                      -> Redis block keys -> Security Gateway
```

Что уже связано:
- `traffic-generator` связан с gateway по HTTP: отправляет `GET /api/v1/accounts/{id}` на `http://localhost:8080` и передает `X-TPP-ID`.
- gateway связан с Kafka: каждый обработанный запрос пишет JSON-событие в topic `raw-api-logs`.
- Flink связан с gateway через Kafka: читает topic `raw-api-logs`, строит оконный профиль по `tpp_id` и пишет технические инциденты в topic `security-incidents`.
- SOC Decision Engine связан с Flink через Kafka: читает `security-incidents`, сохраняет `incidents`, `ai_verdicts`, `automated_responses`, `soc_audit_logs` в PostgreSQL и при CRITICAL пишет Redis key.
- Redis связан с gateway как enforcement-хранилище: если есть ключ `block:tpp:{tpp_id}`, gateway сразу возвращает `403`.

Что еще не связано:
- Flink сам не блокирует партнеров в Redis.
- Реальная внешняя LLM-интеграция через OpenRouter уже проверена отдельным smoke, но рабочий режим по умолчанию остается `mock-llm`, чтобы локальный запуск не зависел от ключа и сети.
- BFLA-стратегия заложена как расширение, но активная метрика Flink сейчас только BOLA `Unique_Account_IDs_Count`.

Итого: базовый контур этапа 4 программно подготовлен. Полный smoke `attack -> incident -> verdict -> Redis block -> Gateway 403` требует поднятые Kafka/Redis/PostgreSQL/Gateway/Flink/SOC Decision Engine.

Результаты по модулям:
- traffic generator печатает в консоль нормальные запросы, BOLA-всплески и `[BLOCKED]`, если gateway вернул `403`.
- gateway возвращает HTTP `200` от локального mock backend либо `403` при Redis-блокировке, а также пишет событие в `raw-api-logs`.
- Flink при аномалии публикует JSON-инцидент в `security-incidents` с метрикой `Unique_Account_IDs_Count`, baseline median/MAD, текущим значением окна и robust z-score.
- SOC Decision Engine в `mock-llm` режиме возвращает deterministic structured verdict и при CRITICAL создает Redis-блокировку; в `llm` режиме умеет обращаться к OpenRouter через OpenAI-compatible SDK.
- Kafka UI для визуального просмотра topics доступен на `http://localhost:8090`.

## Локальный рабочий запуск

Рекомендуемая последовательность для полного ручного прогона gateway + generator + Flink + SOC Decision Engine:

1. Поднять инфраструктуру:

```powershell
docker compose up -d
docker compose ps
```

2. Запустить gateway в первом терминале:

```powershell
.\mvnw.cmd spring-boot:run
```

3. Собрать Flink jar:

```powershell
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml package -DskipTests
```

4. Запустить Flink anomaly detector во втором терминале.

Обычный запуск с конфигурацией из `flink-anomaly-detector/src/main/resources/application.yaml`:

```powershell
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar
```

Быстрый локальный запуск с короткими окнами, чтобы не ждать боевые `PT5M/PT1M - PT30S/PT10S`:

```powershell
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --window-size=PT30S --window-slide=PT10S --min-history-windows=3 --history-capacity=20 --min-absolute-increase=5 --watermark-out-of-orderness=PT1S
```
Быстрый локальный запуск с короткими окнами `PT20S/PT10S`:
```powershell
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --window-size=PT20S --window-slide=PT10S --min-history-windows=2 --history-capacity=10 --min-absolute-increase=5 --watermark-out-of-orderness=PT1S --starting-offsets=latest --group-id=flink-manual-test-1
```

Уровень логирования Flink настраивается только для нашего пакета, сторонние Flink/Kafka логи по умолчанию остаются на `WARN`, чтобы не забивать консоль:

```powershell
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --log-level=info
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --log-level=debug
```

То же самое можно задать через environment variable:

```powershell
$env:FLINK_LOG_LEVEL = "debug"
```

5. Собрать и запустить SOC Decision Engine в третьем терминале:

```powershell
.\mvnw.cmd -f .\soc-decision-engine\pom.xml package -DskipTests
java -jar soc-decision-engine\target\soc-decision-engine-0.0.1-SNAPSHOT.jar --soc.decision.mode=mock-llm
```

По умолчанию сервис слушает `8081`, читает Kafka topic `security-incidents`, накатывает Flyway-миграции в PostgreSQL и при CRITICAL пишет Redis key `block:tpp:{tpp_id}`.

Логи SOC Decision Engine разделены по смыслу: `SOC_LOG_LEVEL` управляет нашими бизнес-логами, а root/Kafka/Hibernate по умолчанию приглушены. Для обычного ручного прогона достаточно `INFO`, для технической диагностики можно включить `DEBUG`:

```powershell
$env:SOC_LOG_LEVEL = "INFO"
$env:SOC_ROOT_LOG_LEVEL = "WARN"

java -jar soc-decision-engine\target\soc-decision-engine-0.0.1-SNAPSHOT.jar --soc.decision.mode=mock-llm
```

6. Запустить traffic generator в четвертом терминале:

```powershell
cd traffic-generator
.\.venv\Scripts\Activate.ps1
python traffic_generator.py --gateway-url http://localhost:8080
```

Если виртуальное окружение еще не создано:

```powershell
cd traffic-generator
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
python traffic_generator.py --gateway-url http://localhost:8080
```

7. Для быстрой демонстрации BOLA можно запустить генератор с ускоренной атакой:

```powershell
python traffic-generator\traffic_generator.py --gateway-url http://localhost:8080 --cycles 8 --attack-min-interval 1 --attack-max-interval 1 --attack-min-requests 20 --attack-max-requests 30 --normal-min-delay 0.1 --normal-max-delay 0.2 --timeout 3 --seed 42
```

8. Проверить сырые события gateway:

```powershell
docker exec ob-kafka kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic raw-api-logs --from-beginning --max-messages 20 --timeout-ms 8000
```

9. Проверить инциденты Flink:

```powershell
docker exec ob-kafka kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic security-incidents --from-beginning --max-messages 10 --timeout-ms 15000
```

10. Проверить автоматическую блокировку от SOC Decision Engine:

```powershell
docker exec ob-redis redis-cli GET block:tpp:client_A
```

Если Flink-инцидент был по `client_A` и verdict стал CRITICAL, ключ должен существовать. После этого gateway будет возвращать `403` для этого TPP.

11. Проверить ручную блокировку через Redis:

```powershell
docker exec ob-redis redis-cli SET block:tpp:client_A 1 EX 60
python traffic-generator\traffic_generator.py --gateway-url http://localhost:8080 --cycles 3 --no-enable-attacks --normal-min-delay 0.1 --normal-max-delay 0.2
docker exec ob-redis redis-cli DEL block:tpp:client_A
```

При блокировке gateway должен возвращать `403`, а генератор должен логировать `[BLOCKED]`.

Важно: при боевых настройках Flink `window.size=PT5M`, `window.slide=PT1M`, `min-history-windows=5` инцидент появится не сразу. Для локальной проверки на слабом компьютере удобнее использовать короткие окна из шага 4.

## Ручной запуск полного контура с реальным LLM

Этот сценарий нужен, если хочется проверить систему именно руками, без smoke-скриптов: инфраструктура, gateway, Flink, SOC Decision Engine с OpenRouter и Python traffic generator.

Ключ можно хранить в `.env-llm` в корне проекта:

```text
LLM_OPEN_ROUTER=sk-...
```

Переносить `.env-llm` в `soc-decision-engine/` не нужно. Важно: Java сама не читает `.env-llm`, поэтому перед запуском `soc-decision-engine` надо один раз загрузить файл в environment текущего PowerShell-терминала и переложить `LLM_OPEN_ROUTER` в `SOC_LLM_API_KEY`.

1. Поднять инфраструктуру:

```powershell
docker compose up -d
docker compose ps
```

2. Очистить старые тестовые блокировки, если они остались:

```powershell
docker exec ob-redis redis-cli DEL block:tpp:client_A block:tpp:client_B block:tpp:client_C
```

3. Запустить gateway в первом терминале:

```powershell
.\mvnw.cmd spring-boot:run
```

Gateway будет слушать `http://localhost:8080` и писать события в Kafka topic `raw-api-logs`.

4. Собрать и запустить Flink anomaly detector во втором терминале с короткими окнами:

```powershell
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml package -DskipTests

java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --bootstrap-servers=localhost:9094 --input-topic=raw-api-logs --output-topic=security-incidents --group-id=flink-manual-quick-1 --starting-offsets=latest --window-size=PT20S --window-slide=PT10S --watermark-out-of-orderness=PT1S --history-capacity=10 --min-history-windows=2 --min-absolute-increase=5 --threshold=3.5
```

5. Собрать SOC Decision Engine:

```powershell
.\mvnw.cmd -f .\soc-decision-engine\pom.xml package -DskipTests
```

6. В третьем терминале загрузить LLM-ключ из `.env-llm` и запустить SOC Decision Engine с реальным provider:

```powershell
Get-Content .env-llm | ForEach-Object {
  if ($_ -match '^([^#=]+)=(.*)$') {
    Set-Item -Path "Env:\$($Matches[1].Trim())" -Value $Matches[2].Trim().Trim('"').Trim("'")
  }
}

$env:SOC_LLM_API_KEY = $env:LLM_OPEN_ROUTER
$env:SOC_LLM_BASE_URL = "https://openrouter.ai/api/v1"
$env:SOC_LLM_MODEL = "openai/gpt-oss-20b:free"
$env:SOC_LLM_MAX_COMPLETION_TOKENS = "700"

java -jar soc-decision-engine\target\soc-decision-engine-0.0.1-SNAPSHOT.jar --soc.decision.mode=llm --spring.kafka.consumer.group-id=soc-manual-llm-1
```

Если хочется проверить тот же контур без внешней сети и ключа, вместо последней команды можно запустить:

```powershell
java -jar soc-decision-engine\target\soc-decision-engine-0.0.1-SNAPSHOT.jar --soc.decision.mode=mock-llm --spring.kafka.consumer.group-id=soc-manual-mock-1
```

7. В четвертом терминале запустить Python traffic generator с быстрыми атаками:

```powershell
python traffic-generator\traffic_generator.py --gateway-url http://localhost:8080 --attack-min-interval 1 --attack-max-interval 1 --attack-min-requests 25 --attack-max-requests 35 --normal-min-delay 0.1 --normal-max-delay 0.2 --timeout 3
```

8. Смотреть сырые gateway-события:

```powershell
docker exec ob-kafka kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic raw-api-logs --from-beginning --max-messages 20 --timeout-ms 8000
```

9. Смотреть Flink-инциденты:

```powershell
docker exec ob-kafka kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic security-incidents --from-beginning --max-messages 10 --timeout-ms 15000
```

10. Проверить, что SOC Decision Engine создал Redis-блокировку:

```powershell
docker exec ob-redis redis-cli KEYS "block:tpp:*"
docker exec ob-redis redis-cli GET block:tpp:client_A
docker exec ob-redis redis-cli GET block:tpp:client_B
docker exec ob-redis redis-cli GET block:tpp:client_C
```

11. Проверить `403` руками. Подставить того клиента, для которого появился Redis key:

```powershell
Invoke-WebRequest http://localhost:8080/api/v1/accounts/777 -Headers @{ "X-TPP-ID" = "client_A" }
```

Ожидаемый результат после блокировки: `403 Forbidden`. В логах traffic generator после этого должны появиться строки `[BLOCKED]`.

12. Проверить сохранение инцидентов и вердиктов в PostgreSQL:

```powershell
docker exec ob-postgres psql -U soc_admin -d openbanking_soc -c "select i.incident_id, t.client_id, i.status, i.created_at from incidents i join tpp_registry t on t.id = i.tpp_id order by i.created_at desc limit 10;"

docker exec ob-postgres psql -U soc_admin -d openbanking_soc -c "select risk_level, confidence_score, attack_type, recommended_action, left(reasoning_summary, 120) as reasoning from ai_verdicts order by created_at desc limit 5;"

docker exec ob-postgres psql -U soc_admin -d openbanking_soc -c "select action_taken, status, source, created_at from automated_responses order by created_at desc limit 5;"
```

Смысл этих выборок:
- `incidents`: технические инциденты, пришедшие из Flink. Здесь видно, какой `client_id` был затронут, какой статус обработки получил инцидент (`RECEIVED`, `VERDICT_READY`, `BLOCKED`, `LLM_FAILED`, `FALSE_POSITIVE`) и когда он был сохранен.
- `ai_verdicts`: структурированный вердикт decision-модуля. Здесь видно, как LLM или fallback оценили риск, уверенность, тип атаки и рекомендованное действие. Для успешной BOLA-блокировки ожидаются `risk_level=CRITICAL`, `attack_type=BOLA`, `recommended_action=IMMEDIATE_BLOCK`.
- `automated_responses`: фактически предложенная или выполненная реакция системы. При автоматической блокировке ожидаются `action_taken=IMMEDIATE_BLOCK`, `status=EXECUTED`, `source=AI`.

Если генератор попал атакой не по тому клиенту, который проверяется вручную, смотреть фактический заблокированный TPP через `KEYS "block:tpp:*"` и подставлять его в `Invoke-WebRequest`.

Redis-блокировки временные. По умолчанию SOC Decision Engine пишет `block:tpp:{id}` с TTL `PT1H` (`soc.decision.block-ttl`), то есть через час ключ сам исчезнет. Для ручной очистки:

```powershell
docker exec ob-redis redis-cli DEL block:tpp:client_A block:tpp:client_B block:tpp:client_C
```

Проверить оставшийся TTL:

```powershell
docker exec ob-redis redis-cli TTL block:tpp:client_A
```

## Настраиваемые параметры

Gateway настраивается в `src/main/resources/application.yaml`:
- `server.port`: порт gateway, по умолчанию `8080`.
- `spring.data.redis.host` и `spring.data.redis.port`: подключение к Redis.
- `spring.kafka.bootstrap-servers`: Kafka bootstrap с хоста, по умолчанию `localhost:9094`.
- `security.audit.raw-api-logs-topic`: topic для сырых API-логов, по умолчанию `raw-api-logs`.
- `spring.cloud.gateway.server.webflux.routes`: маршрут `/api/v1/**` на локальный `forward:/mock-core`.

Flink настраивается в `flink-anomaly-detector/src/main/resources/application.yaml`.
Порядок переопределения:

```text
application.yaml -> environment variables -> CLI arguments
```

Ключевые параметры Flink:
- `kafka.bootstrap-servers` / `--bootstrap-servers`: Kafka для чтения и записи, с хоста `localhost:9094`.
- `kafka.input-topic` / `--input-topic`: входной topic, по умолчанию `raw-api-logs`.
- `kafka.output-topic` / `--output-topic`: выходной topic, по умолчанию `security-incidents`.
- `kafka.starting-offsets` / `--starting-offsets`: `latest` для обычной работы, `earliest` удобно для smoke на уникальных topics.
- `runtime.parallelism` / `--parallelism`: по умолчанию `1`, чтобы локальный event-time pipeline не зависал на пустых source-subtasks и меньше грузил слабый ПК.
- `window.size` и `window.slide`: размер и шаг sliding window.
- `state.min-history-windows`: сколько нормальных окон нужно накопить до принятия решений.
- `state.history-capacity`: сколько прошлых окон держать в профиле TPP.
- `detection.threshold`: порог robust z-score, по умолчанию `3.5`.
- `detection.min-absolute-increase`: минимальный абсолютный прирост для fallback при `MAD = 0`.
- `detection.successful-responses-only`: если `true`, Flink учитывает только `2xx`, чтобы заблокированный `403`-трафик не портил baseline.

SOC Decision Engine настраивается в `soc-decision-engine/src/main/resources/application.yaml`:
- `server.port`: порт backend, по умолчанию `8081`.
- `soc.decision.mode`: `mock-llm`, `rule-based`, `llm`, `llm-with-rule-fallback`, `ollama`; по умолчанию `mock-llm`.
- `soc.decision.block-min-confidence`: минимальная уверенность для автоблокировки, по умолчанию `0.90`.
- `soc.decision.block-ttl`: TTL Redis-блокировки, по умолчанию `PT3M`; можно переопределить через `SOC_BLOCK_TTL`, например `PT10M` для короткой ручной проверки.
- `soc.decision.require-human-approval-for-block`: если `true`, сервис создает `automated_responses` со статусом `PROPOSED`, но не пишет Redis.
- `soc.kafka.incidents-topic`: входной topic, по умолчанию `security-incidents`.
- `soc.kafka.consumer-enabled`: включает Kafka listener.
- `spring.datasource.*`: PostgreSQL `openbanking_soc`.
- `spring.data.redis.*`: Redis для записи `block:tpp:{id}`.
- `soc.llm.*`: внешний OpenAI-compatible provider; ключ передается через `SOC_LLM_API_KEY` или `LLM_OPEN_ROUTER`. Клиент реализован через официальный `com.openai:openai-java`, но по умолчанию внешний вызов не используется, потому что активен `mock-llm`.
- `soc.llm.base-url`: по умолчанию `https://openrouter.ai/api/v1`.
- `soc.llm.model`: по умолчанию `openai/gpt-oss-20b:free`.
- `soc.llm.max-completion-tokens`: лимит ответа модели, по умолчанию `700`.
- `soc.llm.referer` и `soc.llm.title`: optional attribution headers для OpenRouter.

Ключевые environment variables:

```text
SOC_DECISION_MODE
SOC_LLM_API_KEY
LLM_OPEN_ROUTER
SOC_LLM_BASE_URL
SOC_LLM_MODEL
SOC_LLM_MAX_COMPLETION_TOKENS
SOC_LLM_REFERER
SOC_LLM_TITLE
SOC_KAFKA_BOOTSTRAP_SERVERS
SOC_POSTGRES_URL
SOC_POSTGRES_USER
SOC_POSTGRES_PASSWORD
SOC_REDIS_HOST
SOC_REDIS_PORT
```

Traffic generator настраивается CLI-параметрами:
- `--gateway-url`: адрес gateway, по умолчанию `http://localhost:8080`.
- `--cycles`: ограничить число нормальных циклов; без параметра работает бесконечно.
- `--normal-min-delay`, `--normal-max-delay`: задержка между обычными запросами.
- `--attack-min-interval`, `--attack-max-interval`: как часто запускать BOLA-всплеск.
- `--attack-min-requests`, `--attack-max-requests`: размер BOLA-всплеска.
- `--no-enable-attacks`: отключить атаки и оставить только нормальный трафик.
- `--seed`: фиксировать случайность для повторяемого smoke.

Docker-инфраструктура настраивается в `docker-compose.yaml`.
Kafka имеет два адреса:
- `localhost:9094` для приложений, запущенных на хосте;
- `kafka:9092` для приложений внутри Docker-сети.

## Запуск инфраструктуры

```powershell
docker compose up -d
docker compose ps
```

Kafka UI доступен на `http://localhost:8090`.

## Запуск gateway

```powershell
.\mvnw.cmd spring-boot:run
```

Gateway слушает `http://localhost:8080`.

## Smoke-test gateway

Обычный запрос:

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/accounts/123 -Headers @{ "X-TPP-ID" = "client_1" }
```

Ожидается `200` от mock backend.

Проверка Redis-блокировки:

```powershell
docker exec ob-redis redis-cli SET block:tpp:client_1 1 EX 60
Invoke-WebRequest http://localhost:8080/api/v1/accounts/123 -Headers @{ "X-TPP-ID" = "client_1" }
```

Ожидается `403`.

Проверка Kafka-событий:

```powershell
docker exec ob-kafka kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic raw-api-logs --from-beginning --max-messages 10 --timeout-ms 8000
```

Ожидаемый формат события:

```json
{"event_id":"uuid","timestamp":"2026-05-04T19:28:37.285937900Z","tpp_id":"client_1","http_method":"GET","endpoint":"/api/v1/accounts/123","response_status":200}
```

## Traffic Generator

Модуль лежит в `traffic-generator/`.

Установка зависимостей:

```powershell
cd traffic-generator
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
```

Запуск бесконечной генерации:

```powershell
python traffic_generator.py
```

Короткий тестовый прогон:

```powershell
python traffic_generator.py --cycles 5 --no-enable-attacks
```

Быстрый прогон BOLA-атаки без ожидания 30-40 секунд:

```powershell
python traffic_generator.py --attack-min-interval 1 --attack-max-interval 1 --attack-min-requests 5 --attack-max-requests 10
```

По умолчанию генератор:
- выбирает `client_A`, `client_B` или `client_C`;
- раз в 1-2 секунды отправляет легитимный `GET /api/v1/accounts/{1..20}`;
- раз в 30-40 секунд запускает BOLA-всплеск на 50-100 запросов к счетам `{1..1000}`;
- логирует `403` как `[BLOCKED]`.

## Flink Anomaly Detector

Модуль лежит в `flink-anomaly-detector/` и запускается отдельно от gateway.
Основная конфигурация зафиксирована в `flink-anomaly-detector/src/main/resources/application.yaml`.

Порядок переопределения параметров:

```text
application.yaml -> environment variables -> CLI arguments
```

Unit-тесты:

```powershell
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml test
```

Сборка runnable shaded jar:

```powershell
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml package -DskipTests
```

Пример запуска с короткими окнами для smoke-проверки:

```powershell
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --bootstrap-servers=localhost:9094 --window-size=PT30S --window-slide=PT10S --min-history-windows=3 --history-capacity=20 --min-absolute-increase=5 --watermark-out-of-orderness=PT1S
```

Основные параметры:
- `--bootstrap-servers`: Kafka с хоста, по умолчанию `localhost:9094`.
- `--input-topic`: по умолчанию `raw-api-logs`.
- `--output-topic`: по умолчанию `security-incidents`.
- `--window-size` и `--window-slide`: ISO-8601 duration, боевой профиль `PT5M/PT1M`.
- `--successful-responses-only`: по умолчанию `true`, для BOLA считаются только `2xx`.
- `--starting-offsets`: `latest` для обычного запуска, `earliest` для smoke с уникальным topic.
- `--parallelism`: по умолчанию `1`, чтобы локальный event-time smoke не зависал на пустых source-subtasks.
- `--log-level`: уровень логов нашего Flink-пакета, по умолчанию `info`; для технической диагностики можно поставить `debug`.

Можно передать внешний YAML-конфиг:

```powershell
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --config=flink-anomaly-detector\src\main\resources\application.yaml
```

Поддерживаемые environment variables:
- `FLINK_KAFKA_BOOTSTRAP_SERVERS`
- `FLINK_PARALLELISM`
- `FLINK_CHECKPOINT_INTERVAL`
- `FLINK_INPUT_TOPIC`
- `FLINK_OUTPUT_TOPIC`
- `FLINK_GROUP_ID`
- `FLINK_STARTING_OFFSETS`
- `FLINK_WINDOW_SIZE`
- `FLINK_WINDOW_SLIDE`
- `FLINK_WATERMARK_OUT_OF_ORDERNESS`
- `FLINK_STATE_TTL`
- `FLINK_HISTORY_CAPACITY`
- `FLINK_MIN_HISTORY_WINDOWS`
- `FLINK_MAX_RECENT_ENDPOINTS`
- `FLINK_DETECTION_THRESHOLD`
- `FLINK_MIN_ABSOLUTE_INCREASE`
- `FLINK_SUCCESSFUL_RESPONSES_ONLY`
- `FLINK_LOG_LEVEL`

## Проверка без инфраструктуры

Синтаксис Python-скрипта:

```powershell
python -m py_compile traffic-generator\traffic_generator.py
```

Тестовый запуск без gateway:

```powershell
python traffic-generator\traffic_generator.py --cycles 1 --no-enable-attacks --timeout 0.2 --gateway-url http://localhost:65535
```

Скрипт должен залогировать сетевую ошибку и корректно завершиться.

## Интеграционная проверка этапа 2

Последняя проверка связки выполнена на поднятых контейнерах `docker compose up -d`:
- gateway запускался на временном порту `18080`;
- traffic generator отправлял нормальные запросы и ускоренную BOLA-атаку;
- Kafka topic `raw-api-logs` получил события нормального трафика и атаки;
- Redis-блокировка вернула `403`, генератор залогировал `[BLOCKED]`, Kafka получила события с `response_status:403`.

Команда для короткого интеграционного прогона генератора:

```powershell
python traffic-generator\traffic_generator.py --gateway-url http://localhost:8080 --cycles 8 --attack-min-interval 1 --attack-max-interval 1 --attack-min-requests 5 --attack-max-requests 8 --normal-min-delay 0.1 --normal-max-delay 0.2 --timeout 3 --seed 42
```

Ожидаемые признаки успешного прогона:
- в консоли генератора есть `Normal request`, `Initiating BOLA attack`, статусы `200`;
- в Kafka видны события с `tpp_id`, `endpoint`, `response_status`;
- при ручной Redis-блокировке появляется лог `[BLOCKED]`.

Проверка `[BLOCKED]`:

```powershell
docker exec ob-redis redis-cli SET block:tpp:client_A 1 EX 60
python traffic-generator\traffic_generator.py --gateway-url http://localhost:8080 --cycles 3 --no-enable-attacks --normal-min-delay 0.1 --normal-max-delay 0.2
docker exec ob-redis redis-cli DEL block:tpp:client_A
```

При чтении через `kafka-console-consumer.sh` сообщение `TimeoutException` после `Processed a total of N messages` означает, что consumer дождался таймаута без новых сообщений. Для нашего smoke-test это нормально, если перед этим были выведены нужные JSON-события.

## Smoke-скрипты

Готовые PowerShell-скрипты лежат в `src/test/resources/`.

Перед запуском:

```powershell
docker compose up -d
docker compose ps
```

Скрипты сами:
- собирают jar через `.\mvnw.cmd -q -DskipTests package`;
- запускают gateway на временном порту `18080`;
- останавливают запущенный ими gateway после проверки;
- пишут служебные логи в `target/`.

Gateway smoke: проверяет `200`, Redis-блокировку `403` и Kafka-события для обоих запросов.

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-gateway.ps1
```

Traffic generator smoke: запускает генератор с ускоренной BOLA-атакой и проверяет, что события попали в Kafka.

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-traffic-generator.ps1
```

Blocked generator smoke: заранее блокирует `client_A`, `client_B`, `client_C` в Redis, запускает генератор и проверяет `[BLOCKED]` плюс события `response_status:403` в Kafka.

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-blocked-generator.ps1
```

Flink anomaly detector smoke: собирает Flink jar, создает уникальные Kafka topics, запускает job с короткими окнами, напрямую отправляет baseline и BOLA-события в smoke input topic, проверяет smoke output topic с контрактом `security-incidents`.

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-flink-anomaly-detector.ps1
```

Последний успешный smoke Flink-модуля подтвердил генерацию инцидента с `tripped_metric=Unique_Account_IDs_Count`, `baseline_median=3.0`, `current_window_value=25.0` и `calculated_robust_z_score=4.5`.

SOC Decision Engine smoke: собирает gateway и `soc-decision-engine`, запускает оба приложения, отправляет синтетический CRITICAL-инцидент в `security-incidents`, проверяет PostgreSQL persistence, Redis key `block:tpp:{id}` и `403` от gateway.

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-soc-decision-engine.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-soc-decision-engine.ps1 -DecisionMode rule-based -TppId smoke_stage4_rule_client
```

Этот smoke требует поднятые `ob-postgres`, `ob-redis`, `ob-kafka`, `ob-kafka-ui`.

Full contour smoke: поднимает временные gateway, Flink и SOC Decision Engine, создает изолированные Kafka topics, отправляет baseline и BOLA-запросы через gateway и проверяет полный путь `Gateway -> raw-api-logs -> Flink -> security-incidents -> SOC Decision Engine -> Redis -> Gateway 403`.

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-full-contour.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-full-contour.ps1 -DecisionMode rule-based
```

Последние успешные проверки:
- `smoke-soc-decision-engine.ps1` в режиме `mock-llm`;
- `smoke-soc-decision-engine.ps1 -DecisionMode rule-based`;
- `smoke-soc-decision-engine.ps1 -DecisionMode llm` с OpenRouter;
- `smoke-flink-anomaly-detector.ps1`;
- `smoke-full-contour.ps1` в режиме `mock-llm`.
- ручной быстрый прогон с traffic generator и реальным OpenRouter: Redis-блокировки были получены для `client_A`, `client_B`, `client_C`, gateway начал возвращать `403`, PostgreSQL сохранил `incidents`, `ai_verdicts`, `automated_responses`.

### Observability при ручном прогоне

В Flink и `soc-decision-engine` добавлены смысловые `INFO`-логи и технические `DEBUG`-логи. В штатном режиме достаточно `INFO`: он показывает только важные события контура, без подробной пелены от Kafka/Flink/Hibernate.

В логах Flink при успешной детекции должен появиться смысловой маркер:

```text
Security incident detected: incident_id=..., tpp_id=..., metric=Unique_Account_IDs_Count, current_value=..., baseline_median=..., baseline_mad=..., robust_z_score=..., threshold=..., window_start=..., window_end=...
```

В логах SOC Decision Engine ожидаемая цепочка выглядит так:

```text
Security incident accepted for decisioning: incident_id=..., tpp_id=..., status=RECEIVED, metric=...
Decision evaluation started: incident_id=..., tpp_id=..., strategy=BolaPromptStrategy, provider=..., model=...
Calling OpenAI-compatible provider: incident_id=..., tpp_id=..., provider=..., model=..., base_url=...
Decision verdict saved: incident_id=..., tpp_id=..., risk_level=CRITICAL, confidence=..., attack_type=BOLA, recommended_action=IMMEDIATE_BLOCK
Automatic block executed: incident_id=..., tpp_id=..., redis_key=block:tpp:..., ttl_seconds=..., expires_at=..., reason=...
```

Для `mock-llm` вместо provider-вызова будет лог `Mock LLM decision started`, для `rule-based` - `Rule-based decision evaluated`. В `DEBUG` дополнительно видны технические детали: cold-start оконного профиля Flink, нормальные baseline-окна, маршрутизация decision client и размер сформированного prompt/ответа без вывода API-ключей.

Конфигурация уровней:

```powershell
# Flink: только наши логи, зависимости остаются WARN
$env:FLINK_LOG_LEVEL = "info"   # или "debug"

# SOC Decision Engine
$env:SOC_LOG_LEVEL = "INFO"     # бизнес-логи нашего пакета
$env:SOC_ROOT_LOG_LEVEL = "WARN"
$env:SOC_KAFKA_LOG_LEVEL = "WARN"
$env:SOC_HIBERNATE_LOG_LEVEL = "WARN"
```

LLM provider smoke: читает ключ из `.env-llm`, где сейчас поддержан формат `LLM_OPEN_ROUTER=sk-...`, и проверяет реальный вызов OpenRouter через `OpenAiCompatibleDecisionClient`.

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-llm-provider.ps1
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-llm-provider.ps1 -Model openai/gpt-oss-120b:free
```

SOC smoke с реальным провайдером:

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-soc-decision-engine.ps1 -DecisionMode llm -TppId smoke_stage4_llm_client
```

Если порт `18080` занят, можно передать другой:

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-gateway.ps1 -Port 18081
```

Примечание: smoke-скрипты читают `raw-api-logs` через `--from-beginning`, поэтому в выводе могут быть старые сообщения из предыдущих прогонов. Это нормально; скрипты проверяют наличие нужных событий по `tpp_id`, `response_status` и endpoint-паттернам.

## SOC Frontend

Фронт этапа 5 лежит в `soc-frontend/`. Это отдельный Vite + React + TypeScript модуль с русскоязычным SOC UI, темной темой, mock-login, ролями `OPERATOR`/`ADMIN`, REST-интеграцией с `soc-decision-engine` и STOMP-подпиской на `/topic/incidents`.

Реализованные экраны:
- `/login` - вход в систему, пока через mock-auth;
- `/dashboard` - KPI, график и последние инциденты;
- `/incidents` - список и поиск инцидентов;
- `/incidents/:incidentId` - карточка расследования, AI verdict, automated response и действия оператора;
- `/tpp-clients` - список TPP и снятие блокировки;
- `/reports` - базовая страница отчетов;
- `/settings` - admin-only кабинет runtime-настроек, читает текущие значения из `soc-decision-engine`.

Frontend использует Vite proxy для REST:

```text
/api -> http://localhost:8081
```

WebSocket подключается напрямую:

```text
ws://localhost:8081/ws/incidents
```

Аутентификация фронта идет через `soc-decision-engine`:
- `POST /api/auth/login` возвращает Bearer JWT;
- `GET /api/auth/me` проверяет текущего пользователя;
- frontend хранит токен в `localStorage` и добавляет `Authorization: Bearer ...` ко всем REST-запросам;
- `/api/admin/**` доступен только роли `ADMIN`.

Локальные dev-учетки создаются автоматически при первом запуске `soc-decision-engine`, если включен `SOC_AUTH_BOOTSTRAP_ENABLED=true`:

```text
admin / admin123
operator / operator123
Dmitry / operator
```

Переопределение:

```powershell
$env:SOC_AUTH_ADMIN_USERNAME = "admin"
$env:SOC_AUTH_ADMIN_PASSWORD = "strong-admin-password"
$env:SOC_AUTH_OPERATOR_USERNAME = "operator"
$env:SOC_AUTH_OPERATOR_PASSWORD = "strong-operator-password"
$env:SOC_AUTH_JWT_SECRET = "change-me-to-a-long-random-local-secret"
```

Если нужно переопределить адреса:

```powershell
$env:VITE_SOC_API_URL = "http://localhost:8081"
$env:VITE_SOC_WS_URL = "ws://localhost:8081/ws/incidents"
```

### Локальный запуск фронта

Нужен Node.js с `npm`. Frontend build проверен командой `npm.cmd run build`.

```powershell
cd soc-frontend
npm install
npm run dev
```

Если PowerShell блокирует `npm.ps1` политикой выполнения скриптов, используй `npm.cmd`:

```powershell
cd soc-frontend
npm.cmd install
npm.cmd run dev
```

Открыть:

```text
http://localhost:5173
```

Для production-сборки:

```powershell
cd soc-frontend
npm run build
```

Проверенная команда для PowerShell при заблокированном `npm.ps1`:

```powershell
cd soc-frontend
npm.cmd run build
```

### Полный ручной запуск с фронтом

1. Поднять инфраструктуру:

```powershell
docker compose up -d
docker compose ps
```

2. Запустить gateway:

```powershell
.\mvnw.cmd spring-boot:run
```

3. Запустить Flink с короткими окнами:

```powershell
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml package -DskipTests
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --bootstrap-servers=localhost:9094 --input-topic=raw-api-logs --output-topic=security-incidents --group-id=flink-manual-frontend-1 --starting-offsets=latest --window-size=PT20S --window-slide=PT10S --watermark-out-of-orderness=PT1S --history-capacity=10 --min-history-windows=2 --min-absolute-increase=5 --threshold=3.5
```

4. Запустить SOC Decision Engine:

```powershell
.\mvnw.cmd -f .\soc-decision-engine\pom.xml package -DskipTests
java -jar soc-decision-engine\target\soc-decision-engine-0.0.1-SNAPSHOT.jar --soc.decision.mode=mock-llm --spring.kafka.consumer.group-id=soc-frontend-manual-1
```

Важно: после auth-доработок `soc-decision-engine` нужно именно пересобрать и перезапустить. Если при входе фронта в логах backend появляется `No static resource api/auth/login`, значит на `8081` все еще работает старый jar/старый процесс без `AuthController`. Остановить его `Ctrl+C`, заново выполнить `package -DskipTests` и запустить jar из `soc-decision-engine\target`.

Если нужно проверить операторское подтверждение блокировки, включить human approval:

```powershell
java -jar soc-decision-engine\target\soc-decision-engine-0.0.1-SNAPSHOT.jar --soc.decision.mode=llm --soc.decision.require-human-approval-for-block=true --spring.kafka.consumer.group-id=soc-frontend-approval-1
```

5. Запустить фронт:

```powershell
cd soc-frontend
npm install
npm run dev
```

6. Запустить генератор:

```powershell
.\.venv\Scripts\Activate.ps1
python traffic_generator.py --gateway-url http://localhost:8080 --attack-min-interval 1 --attack-max-interval 1 --attack-min-requests 20 --attack-max-requests 30 --normal-min-delay 0.1 --normal-max-delay 0.2
```

7. Проверить руками:
- зайти на `http://localhost:5173`;
- войти как `Оператор SOC`;
- открыть `Инциденты` и карточку последнего инцидента;
- увидеть AI verdict и automated response;
- при `require-human-approval-for-block=true` нажать `Подтвердить блокировку`;
- открыть `TPP клиенты` и проверить статус `Заблокирован`;
- проверить, что traffic generator начинает получать `[BLOCKED]`.

### Backend API для фронта

Добавлено/используется:
- `POST /api/auth/login`;
- `GET /api/auth/me`;
- `GET /api/admin/users`;
- `POST /api/admin/users`;
- `GET /api/dashboard/summary`;
- `GET /api/dashboard/timeseries?metric=incidents_count&period=24h`;
- `GET /api/incidents`;
- `GET /api/incidents?status=BLOCKED&riskLevel=CRITICAL&tppId=client_A&from=2026-05-06T00:00:00Z&to=2026-05-07T00:00:00Z&search=client&sort=createdAt&direction=desc`;
- `GET /api/incidents/{incidentId}` - расширенная карточка с incident/verdict/response;
- `POST /api/incidents/{incidentId}/false-positive`;
- `POST /api/incidents/{incidentId}/block`;
- `GET /api/tpp`;
- `GET /api/tpp/{tppId}/status`;
- `POST /api/tpp/{tppId}/unblock`;
- `GET /api/settings/runtime`;
- `STOMP /ws/incidents`, subscription `/topic/incidents`.

Для диагностики UI-запросов `soc-decision-engine` логирует каждый `/api/**` запрос на `INFO`: метод, путь, HTTP-статус и время выполнения. Необработанные ошибки возвращаются как JSON с `status`, `error`, `message`, `path`, `timestamp` и пишутся в логи со stacktrace. На фронте в dev-режиме REST-запросы дополнительно видны в browser console с префиксом `[SOC UI]`.

Актуальные UX/данные фронта:
- login больше не mock-auth: вход идет по backend JWT, role guard использует роль из `/api/auth/me`;
- admin cabinet показывает пользователей SOC и позволяет администратору создавать новых `OPERATOR`/`ADMIN`;
- уведомление о новом инциденте скрывается автоматически примерно через 7 секунд или по клику;
- списки инцидентов и данные dashboard запрашиваются от новых к старым (`createdAt DESC`);
- список инцидентов поддерживает серверные фильтры по статусу, уровню риска, TPP, периоду, поиску и выбор сортировки;
- график dashboard строится через `/api/dashboard/timeseries`, поддерживает выбор метрики и периода `1h/24h/7d/30d`;
- заголовок верхней панели: `Мониторинг Open Banking API`;
- заголовок графика dashboard: `Динамика инцидентов безопасности`;
- карточка инцидента получает `tppCurrentlyBlocked` и `tppBlockTtlSeconds`, поэтому кнопка подтверждения блокировки отключается, если Redis-блокировка уже активна;
- TPP clients показывает текущую блокировку по Redis, а не только исторический статус `tpp_registry.status`;
- mock-LLM verdict для оператора возвращает русскоязычный `reasoning_summary`;
- prompt для реального OpenAI-compatible LLM provider требует возвращать `reasoning_text`, `reasoning_summary` и `operator_note` на русском языке, при этом enum-поля контракта остаются английскими.

### Frontend backlog

Что осталось добить:
- прогнать frontend dev server вместе с реальными backend-сервисами и проверить UI-сценарии руками;
- усилить auth UX: авто-logout при 401/403, смена пароля, удаление/отключение пользователей;
- добавить аудит admin user-management действий;
- расширить фильтры TPP по статусу блокировки и поиску client id;
- доработать dashboard analytics до richer metrics после расширения Flink/raw events;
- добавить разные уровни severity и демонстрационные сценарии `LOW/MEDIUM/HIGH/CRITICAL`, а не только критические блокировки;
- расширить Flink-метрики beyond `Unique_Account_IDs_Count`: `Request_Rate`, `Failed_Auth_Count`, `Unique_Endpoint_Count`;
- сделать изменяемый runtime settings API с audit trail; текущий `/api/settings/runtime` пока read-only;
- развить Reports: фильтры периода, группировки, CSV export;
- добавить Vitest/React Testing Library и Playwright smoke.

## Java-тесты

Запуск unit и lightweight integration тестов gateway:

```powershell
.\mvnw.cmd test
```

Покрытие текущего gateway-слоя:
- `RawApiLogDtoTest`: JSON-контракт Kafka-события, snake_case поля, ISO timestamp.
- `RawApiLogProducerTest`: отправка в нужный topic с ключом `tpp_id`, подавление синхронных и асинхронных Kafka-ошибок.
- `SecurityAuditGlobalFilterTest`: Redis block `403`, allow-path, `unknown` TPP без Redis lookup, fail-open при ошибке Redis.
- `ObSecurityGatewayIntegrationTest`: реальный WebFlux/Gateway context на random port с mock Redis/Kafka beans; проверяет route до mock backend и блокировку на HTTP-уровне.

Эти тесты не требуют поднятых Docker-контейнеров. Docker нужен только для PowerShell smoke-скриптов выше.

Запуск тестов Flink-модуля:

```powershell
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml test
```

Покрытие Flink-модуля:
- `RobustZScoreCalculatorTest`: median, MAD, positive spike, `MAD = 0`, отсутствие BOLA-инцидента на падении трафика.
- `AccountIdExtractorTest` и `RawApiLogEventEnricherTest`: извлечение account id и фильтрация событий.
- `AnomalyDecisionEngineTest`: cold start, ring buffer, запрет добавления аномального окна в baseline.
- `SecurityIncidentSerdeTest`: JSON-контракт `security-incidents`.

Запуск тестов SOC Decision Engine:

```powershell
.\mvnw.cmd -f .\soc-decision-engine\pom.xml test
```

Покрытие SOC Decision Engine:
- `RuleBasedDecisionClientTest`: deterministic verdict для BOLA и ручной review для слабых сигналов.
- `MockLlmDecisionClientTest`: режим `mock-llm` без внешнего API-ключа.
- `OpenAiCompatibleDecisionClientProviderIT`: opt-in интеграционный тест реального OpenAI-compatible provider; запускается только через `RUN_LLM_PROVIDER_TESTS=true` или `smoke-llm-provider.ps1`.
- `AiVerdictValidatorTest`: строгая проверка risk/action/confidence/TTL.
- `PromptStrategyResolverTest`: выбор `BolaPromptStrategy`, `BflaPromptStrategy` и fallback-стратегии.
- `RedisBlockServiceTest`: формат Redis key/value и TTL блокировки.
- `IncidentKafkaConsumerTest`: парсинг Kafka payload с BOM/пробелами, что важно для PowerShell smoke через `docker exec -i`.
- `SocDecisionEngineApplicationTests`: lightweight context без Docker, Kafka listener и Flyway.
