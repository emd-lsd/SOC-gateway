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
- Реальная внешняя LLM-интеграция пока не подключена: по умолчанию используется `mock-llm`.
- BFLA-стратегия заложена как расширение, но активная метрика Flink сейчас только BOLA `Unique_Account_IDs_Count`.

Итого: базовый контур этапа 4 программно подготовлен. Полный smoke `attack -> incident -> verdict -> Redis block -> Gateway 403` требует поднятые Kafka/Redis/PostgreSQL/Gateway/Flink/SOC Decision Engine.

Результаты по модулям:
- traffic generator печатает в консоль нормальные запросы, BOLA-всплески и `[BLOCKED]`, если gateway вернул `403`.
- gateway возвращает HTTP `200` от локального mock backend либо `403` при Redis-блокировке, а также пишет событие в `raw-api-logs`.
- Flink при аномалии публикует JSON-инцидент в `security-incidents` с метрикой `Unique_Account_IDs_Count`, baseline median/MAD, текущим значением окна и robust z-score.
- SOC Decision Engine в `mock-llm` режиме возвращает deterministic structured verdict и при CRITICAL создает Redis-блокировку.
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

5. Собрать и запустить SOC Decision Engine в третьем терминале:

```powershell
.\mvnw.cmd -f .\soc-decision-engine\pom.xml package -DskipTests
java -jar soc-decision-engine\target\soc-decision-engine-0.0.1-SNAPSHOT.jar --soc.decision.mode=mock-llm
```

По умолчанию сервис слушает `8081`, читает Kafka topic `security-incidents`, накатывает Flyway-миграции в PostgreSQL и при CRITICAL пишет Redis key `block:tpp:{tpp_id}`.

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
- `soc.decision.block-ttl`: TTL Redis-блокировки, по умолчанию `PT1H`.
- `soc.decision.require-human-approval-for-block`: если `true`, сервис создает `automated_responses` со статусом `PROPOSED`, но не пишет Redis.
- `soc.kafka.incidents-topic`: входной topic, по умолчанию `security-incidents`.
- `soc.kafka.consumer-enabled`: включает Kafka listener.
- `spring.datasource.*`: PostgreSQL `openbanking_soc`.
- `spring.data.redis.*`: Redis для записи `block:tpp:{id}`.
- `soc.llm.*`: внешний OpenAI-compatible provider; ключ передается через `SOC_LLM_API_KEY`. Клиент реализован через официальный `com.openai:openai-java`, но по умолчанию внешний вызов не используется, потому что активен `mock-llm`.

Ключевые environment variables:

```text
SOC_DECISION_MODE
SOC_LLM_API_KEY
SOC_LLM_BASE_URL
SOC_LLM_MODEL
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
- `smoke-flink-anomaly-detector.ps1`;
- `smoke-full-contour.ps1` в режиме `mock-llm`.

Если порт `18080` занят, можно передать другой:

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-gateway.ps1 -Port 18081
```

Примечание: smoke-скрипты читают `raw-api-logs` через `--from-beginning`, поэтому в выводе могут быть старые сообщения из предыдущих прогонов. Это нормально; скрипты проверяют наличие нужных событий по `tpp_id`, `response_status` и endpoint-паттернам.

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
- `AiVerdictValidatorTest`: строгая проверка risk/action/confidence/TTL.
- `PromptStrategyResolverTest`: выбор `BolaPromptStrategy`, `BflaPromptStrategy` и fallback-стратегии.
- `RedisBlockServiceTest`: формат Redis key/value и TTL блокировки.
- `IncidentKafkaConsumerTest`: парсинг Kafka payload с BOM/пробелами, что важно для PowerShell smoke через `docker exec -i`.
- `SocDecisionEngineApplicationTests`: lightweight context без Docker, Kafka listener и Flyway.
