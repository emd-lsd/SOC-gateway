# Open Banking Security Gateway

Рабочий прототип ВКР: система автономного анализа аномалий и принятия решений на платформе Open Banking API.

## Текущее состояние

Реализован этап 2 из `instruction/PLAN_DEV.md`: слой сбора данных.

Готово:
- Docker-инфраструктура: PostgreSQL, Redis, Kafka KRaft, Kafka UI, заглушка Ollama.
- Spring Cloud Gateway на порту `8080`.
- Enforcer-фильтр: проверяет Redis-ключ `block:tpp:{tpp_id}` по заголовку `X-TPP-ID`; при наличии ключа возвращает `403`.
- Wire Tap: отправляет метаданные запросов в Kafka topic `raw-api-logs`.
- Локальный mock core banking backend для smoke-тестов.
- Python traffic generator в `traffic-generator/`.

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

Если порт `18080` занят, можно передать другой:

```powershell
powershell.exe -ExecutionPolicy Bypass -File src\test\resources\smoke-gateway.ps1 -Port 18081
```

Примечание: smoke-скрипты читают `raw-api-logs` через `--from-beginning`, поэтому в выводе могут быть старые сообщения из предыдущих прогонов. Это нормально; скрипты проверяют наличие нужных событий по `tpp_id`, `response_status` и endpoint-паттернам.

## Java-тесты

Запуск unit и lightweight integration тестов:

```powershell
.\mvnw.cmd test
```

Покрытие текущего gateway-слоя:
- `RawApiLogDtoTest`: JSON-контракт Kafka-события, snake_case поля, ISO timestamp.
- `RawApiLogProducerTest`: отправка в нужный topic с ключом `tpp_id`, подавление синхронных и асинхронных Kafka-ошибок.
- `SecurityAuditGlobalFilterTest`: Redis block `403`, allow-path, `unknown` TPP без Redis lookup, fail-open при ошибке Redis.
- `ObSecurityGatewayIntegrationTest`: реальный WebFlux/Gateway context на random port с mock Redis/Kafka beans; проверяет route до mock backend и блокировку на HTTP-уровне.

Эти тесты не требуют поднятых Docker-контейнеров. Docker нужен только для PowerShell smoke-скриптов выше.
