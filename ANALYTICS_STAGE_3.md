# Аналитика этапа 3: потоковая аналитика Apache Flink

## Оглавление

1. [Цель этапа](#цель-этапа)
2. [Сверка с проектными документами](#сверка-с-проектными-документами)
3. [Выводы из PDF, глава 2](#выводы-из-pdf-глава-2)
4. [Архитектура модуля](#архитектура-модуля)
5. [Контракты данных](#контракты-данных)
6. [Алгоритм Robust Z-Score](#алгоритм-robust-z-score)
7. [Модель состояния Flink](#модель-состояния-flink)
8. [План реализации](#план-реализации)
9. [План тестирования](#план-тестирования)
10. [Риски и открытые вопросы](#риски-и-открытые-вопросы)
11. [Критерии готовности этапа](#критерии-готовности-этапа)

## Цель этапа

Этап 3 добавляет отдельный модуль `flink-anomaly-detector`, который читает поток сырых API-логов из Kafka topic `raw-api-logs`, строит поведенческий профиль каждого партнера `TPP`, выявляет статистические аномалии по метрике `Unique_Account_IDs_Count` и публикует технические инциденты в Kafka topic `security-incidents`.

Модуль должен оставаться отдельным процессом от Spring Cloud Gateway. Gateway отвечает за прием трафика и wire tap, Flink отвечает только за потоковую математику и выпуск инцидентов.

## Сверка с проектными документами

`instruction/ARCHITECTURE.md` и `instruction/PLAN_DEV.md` не противоречат PDF: во всех источниках зафиксирован поток `raw-api-logs -> Flink -> security-incidents`, партицирование `keyBy(tpp_id)`, скользящие event-time окна 5 минут с шагом 1 минута, Robust Z-Score на медиане и MAD, порог `3.5`.

Что нужно уточнить в плане перед реализацией:

- как из текущего `endpoint` извлекается `account_id` для метрики уникальных счетов;
- как обрабатываются холодный старт профиля и недостаточная история;
- что делать при `MAD = 0`;
- входит ли аномальное окно в исторический профиль;
- какая структура keyed state хранится во Flink;
- какие дополнительные поля нужны в `security-incidents` для последующего AI Decision Service;
- как быстро smoke-тестировать Flink без ожидания пятиминутных окон.

## Выводы из PDF, глава 2

В PDF в разделе про механику обработки данных описана следующая логика:

- поток логов делится на независимые подпотоки по идентификатору партнера через `keyBy(TPP_ID)`;
- профиль каждого TPP формируется изолированно в оперативной памяти Flink;
- применяется `Sliding Event-Time Window`;
- параметры прототипа: размер окна `5 минут`, шаг скольжения `1 минута`;
- исторический профиль состоит из значений метрик за прошедшие закрытые окна;
- Robust Z-Score считается через медиану, MAD и коэффициент `0.6745`;
- если `|M| > 3.5`, окно считается аномальным;
- аномальное значение не должно включаться в исторический профиль, чтобы не отравлять медиану;
- состояние профиля хранится как keyed state с `last_updated_ts`, кольцевыми буферами `metric_windows` и кэшированным `baseline_profile`;
- для неактивных партнеров требуется TTL состояния;
- JSON-инцидент должен включать статистические признаки и `recent_endpoints_accessed`, чтобы AI Decision Service получил компактный контекст без сырых логов.

## Архитектура модуля

Рекомендуемая форма реализации:

- отдельный Maven-модуль или отдельная директория `flink-anomaly-detector`;
- самостоятельный `main` для запуска Flink job;
- конфигурация через application properties, CLI args или environment variables;
- никаких Spring Cloud Gateway зависимостей внутри Flink-модуля;
- общие DTO можно вынести в маленький shared-модуль позже, но на старте допустимо продублировать контракт в Flink-модуле, чтобы не усложнять сборку.

Поток обработки:

1. `KafkaSource<RawApiLogEvent>` читает `raw-api-logs`.
2. JSON десериализуется в `RawApiLogEvent`.
3. Из `endpoint` извлекается `account_id`.
4. События без `tpp_id` или без распознанного account endpoint отбрасываются или отправляются в debug-метрики.
5. Назначается event-time timestamp из поля `timestamp`.
6. Поток группируется через `keyBy(tppId)`.
7. Скользящее окно считает `Unique_Account_IDs_Count` и собирает недавние endpoints.
8. Keyed processor сравнивает закрытое окно с историческим профилем.
9. При превышении порога публикуется `SecurityIncidentEvent` в `security-incidents`.
10. Если окно нормальное, его значение добавляется в кольцевой буфер профиля.

Для разработки на слабом компьютере надо поддержать два профиля окон:

- основной профиль: `window.size=5m`, `window.slide=1m`;
- smoke-профиль: например `window.size=30s`, `window.slide=10s`.

## Контракты данных

### Вход: `raw-api-logs`

Текущий Gateway уже публикует совместимый JSON:

```json
{
  "event_id": "uuid",
  "timestamp": "2026-05-04T19:28:37.285937900Z",
  "tpp_id": "client_A",
  "http_method": "GET",
  "endpoint": "/api/v1/accounts/123",
  "response_status": 200
}
```

Для этапа 3 Flink должен дополнительно вычислять производные поля:

- `account_id`: извлекается из endpoint по шаблону `/api/v1/accounts/{id}`;
- `is_successful_or_blocked`: для первой версии можно учитывать все статусы, но для BOLA-метрики лучше считать только запросы, дошедшие до backend, то есть `2xx`. Отдельно можно логировать `403` как сигнал уже сработавшей блокировки.

Потенциальное улучшение на будущий этап: добавить `resource_type` и `resource_id` прямо в gateway event. Это снизит хрупкость парсинга endpoint, но для MVP этапа 3 достаточно регулярного извлечения `account_id`.

### Внутреннее событие окна: `WindowMetricEvent`

```json
{
  "tpp_id": "client_A",
  "window_start": "2026-05-04T19:25:00Z",
  "window_end": "2026-05-04T19:30:00Z",
  "metric_name": "Unique_Account_IDs_Count",
  "metric_value": 89.0,
  "recent_endpoints_accessed": [
    "/api/v1/accounts/102",
    "/api/v1/accounts/103",
    "/api/v1/accounts/104"
  ],
  "events_count": 95
}
```

### Выход: `security-incidents`

Базовый контракт из `ARCHITECTURE.md` стоит расширить полями окна и техническими параметрами алгоритма:

```json
{
  "incident_id": "uuid",
  "tpp_id": "client_A",
  "timestamp": "2026-05-04T19:30:00Z",
  "window_start": "2026-05-04T19:25:00Z",
  "window_end": "2026-05-04T19:30:00Z",
  "tripped_metric": "Unique_Account_IDs_Count",
  "baseline_median": 13.0,
  "baseline_mad": 1.0,
  "current_window_value": 89.0,
  "calculated_robust_z_score": 51.26,
  "threshold": 3.5,
  "algorithm": "ROBUST_Z_SCORE_MEDIAN_MAD",
  "history_windows_count": 12,
  "recent_endpoints_accessed": [
    "/api/v1/accounts/102",
    "/api/v1/accounts/103"
  ]
}
```

Такой контракт остается совместимым с будущим AI Decision Service: сервис сможет сохранить инцидент, сформировать LLM-контекст и принять решение о Redis-блокировке.

## Алгоритм Robust Z-Score

Основная метрика MVP:

```text
Unique_Account_IDs_Count = count(distinct account_id) per TPP per sliding window
```

Расчет для закрытого окна:

```text
median = median(history_values)
mad = median(abs(history_value - median))
robust_z = 0.6745 * (current_window_value - median) / mad
```

Правила классификации:

- минимальная история перед детекцией: конфигурируемо, например `min.history.windows=5`;
- порог: `threshold=3.5`;
- для BOLA в MVP интересует положительный всплеск, поэтому условие лучше делать `robust_z > threshold`, а не `abs(robust_z) > threshold`;
- если `MAD = 0`, нельзя делить на ноль. Варианты:
  - если `current_window_value == median`, считать `robust_z = 0`;
  - если `current_window_value > median`, считать окно аномальным только при превышении дополнительного минимального прироста, например `current_window_value - median >= min.absolute.increase`;
  - если `current_window_value < median`, для BOLA не генерировать инцидент;
- аномальное окно не добавляется в историю;
- нормальное окно добавляется в кольцевой буфер после проверки.

Эта логика защищает профиль от резкого отравления и не создает ложные срабатывания на этапе холодного старта.

## Модель состояния Flink

Состояние должно быть keyed по `tpp_id`.

Минимальная модель для MVP:

```json
{
  "tpp_id": "client_A",
  "last_updated_ts": 1777913400000,
  "metric_windows": {
    "Unique_Account_IDs_Count": [12.0, 14.0, 13.0, 15.0]
  },
  "baseline_profile": {
    "current_median_account_ids": 13.5,
    "current_mad_account_ids": 1.0
  }
}
```

Практическая реализация во Flink:

- `ValueState<TppProfileState>` для профиля партнера;
- внутри `TppProfileState` хранить bounded deque/ring buffer последних `N` нормальных окон;
- `StateTtlConfig` для выгрузки профиля неактивных партнеров;
- медиану и MAD пересчитывать только при закрытии окна;
- `baseline_profile` кэшировать в state, чтобы не пересчитывать статистику чаще нужного;
- размер истории сделать конфигурируемым, например `history.window.capacity=60`.

В PDF приведены также метрики `Privileged_Methods_Rate`, но для текущего этапа и текущего gateway-контракта реалистичный MVP должен стартовать с `Unique_Account_IDs_Count`. Вторую метрику можно добавить после появления данных о привилегированных методах или ролях.

## План реализации

1. Подготовить модуль `flink-anomaly-detector`.
2. Зафиксировать конфигурацию:
   - Kafka bootstrap servers;
   - input topic `raw-api-logs`;
   - output topic `security-incidents`;
   - consumer group id;
   - window size и slide;
   - watermark out-of-orderness;
   - threshold;
   - history capacity;
   - min history windows;
   - state TTL.
3. Создать DTO:
   - `RawApiLogEvent`;
   - `WindowMetricEvent`;
   - `TppProfileState`;
   - `BaselineProfile`;
   - `SecurityIncidentEvent`.
4. Реализовать JSON serde на Jackson.
5. Реализовать парсер account id из endpoint.
6. Реализовать расчет медианы, MAD и robust z-score отдельным чистым Java-классом.
7. Реализовать оконную агрегацию `Unique_Account_IDs_Count`.
8. Реализовать keyed state processor:
   - загрузка профиля;
   - проверка cold start;
   - расчет baseline;
   - классификация окна;
   - защита от `MAD = 0`;
   - выпуск инцидента;
   - обновление истории только нормальными окнами.
9. Подключить `KafkaSink<SecurityIncidentEvent>`.
10. Добавить конфигурацию Kafka topic `security-incidents` в инфраструктуру или startup-инструкцию.
11. Обновить README/AGENTS после реализации.

Перед выбором конкретной версии Flink нужно свериться с актуальной документацией и совместимостью Kafka connector. В план сейчас не стоит жестко зашивать версию.

## План тестирования

### Unit-тесты

- `RobustZScoreCalculatorTest`:
  - median для четного и нечетного количества значений;
  - MAD;
  - robust z-score;
  - `MAD = 0`;
  - insufficient history.
- `AccountIdExtractorTest`:
  - `/api/v1/accounts/123` распознается;
  - query string не ломает извлечение;
  - нерелевантный endpoint игнорируется.
- `TppProfileStateTest`:
  - bounded ring buffer;
  - аномальное окно не попадает в историю;
  - нормальное окно обновляет baseline.
- `SecurityIncidentSerdeTest`:
  - snake_case JSON;
  - обязательные поля;
  - ISO timestamp.

### Flink operator tests

- тест keyed processor через Flink test harness;
- сценарий cold start: первые окна только обучают профиль;
- сценарий нормального трафика: инцидентов нет;
- сценарий BOLA-всплеска: появляется один `security-incidents`;
- сценарий `MAD = 0`: нет деления на ноль, всплеск классифицируется по fallback-правилу;
- сценарий разных `tpp_id`: профили изолированы.

### Интеграционный smoke

Минимальный smoke после реализации:

1. Поднять Docker-инфраструктуру.
2. Запустить Gateway.
3. Запустить Flink job с короткими окнами, например `30s/10s`.
4. Запустить traffic generator с ускоренной BOLA-атакой.
5. Проверить Kafka topic `raw-api-logs`.
6. Проверить Kafka topic `security-incidents`.
7. Убедиться, что в инциденте есть `tpp_id`, `Unique_Account_IDs_Count`, baseline, robust z-score и recent endpoints.

Полный сценарий с Redis-блокировкой появится только после этапа 4, когда AI Decision Service начнет читать `security-incidents` и писать `block:tpp:{id}` в Redis.

## Риски и открытые вопросы

- Текущий `raw-api-logs` не содержит отдельного `account_id`; Flink будет парсить его из `endpoint`. Это нормально для MVP, но хрупко для реального API.
- При пятиминутных окнах smoke-тесты будут медленными. Нужны конфигурируемые окна.
- Если история короткая или `MAD = 0`, без специальных правил будут ложные срабатывания или деление на ноль.
- В PDF упоминается `Privileged_Methods_Rate`, но в текущей системе нет достаточного контракта для этой метрики.
- Нужно решить, учитывать ли `403` в статистике BOLA. Для MVP разумнее считать только успешные `2xx`, чтобы уже заблокированный трафик не искажал профиль.
- Точные версии Flink и Kafka connector нужно выбрать на этапе реализации после проверки актуальной совместимости.

## Критерии готовности этапа

Этап 3 можно считать готовым, когда:

- Flink job запускается отдельно от Gateway;
- job читает `raw-api-logs`;
- события корректно группируются по `tpp_id`;
- метрика `Unique_Account_IDs_Count` считается по скользящим event-time окнам;
- профиль партнера хранится в keyed state с ограниченной историей и TTL;
- Robust Z-Score покрыт unit-тестами;
- BOLA-всплеск из traffic generator приводит к JSON-инциденту в `security-incidents`;
- нормальный трафик не генерирует инциденты на коротком smoke-сценарии;
- README и AGENTS содержат команды запуска и проверки.
