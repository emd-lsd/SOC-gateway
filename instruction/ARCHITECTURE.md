# Архитектурный контекст проекта: Центр управления безопасностью Open Banking API

## 1. Описание системы (System Overview)

Система представляет собой событийно-ориентированную (Event-Driven) платформу для выявления логических аномалий (BOLA, BFLA) в API-трафике Открытого банкинга.
Традиционные средства защиты работают в режиме "жесткой" блокировки по сигнатурам. Наша система реализует паттерн гибридной логики:

1. **Математическая детекция (Apache Flink)** — выявляет статистические отклонения (Robust Z-Score) на потоке данных.
2. **Семантическая интерпретация (LLM Llama 3)** — анализирует инцидент (AI-as-a-Judge) и выдает человекочитаемый вердикт (Structured Output). Подключение через клиента, подготовить к интеграции через api?
3. **Асинхронная блокировка (Spring Cloud Gateway + Redis)** — исполнение решения без задержки основного легитимного трафика (паттерн Wire Tap).

## 2. Технологический стек

* **Оркестрация:** Docker, Docker Compose
* **API Gateway (Enforcer):** Spring Cloud Gateway (Java 17+, Spring Boot 3)
* **Message Broker:** Apache Kafka (Топики: `raw-api-logs`, `security-incidents`)
* **Stream Analytics:** Apache Flink (Java API)
* **AI Decision Service:** Spring Boot 3, Spring AI, PostgreSQL (JPA/Hibernate)
* **LLM Server:** Ollama (Модель: Llama 3 8B Instruct) (Любая внешняя модель)
* **In-Memory Cache:** Redis (Lettuce/Jedis клиент)
* **Traffic Generator:** Python 3 (Скрипт для эмуляции BOLA/BFLA атак)
* **Frontend:** React, SPA

## 3. Микросервисная архитектура и потоки данных

### 3.1. API Gateway (Spring Cloud Gateway)

* **Функция:** Точка входа для TPP (Сторонних поставщиков).
* **Логика:** На каждый входящий запрос срабатывает глобальный фильтр. Он асинхронно проверяет `tpp_id` в Redis (по ключу `block:tpp:{id}`). Если ключ есть -> возврат `403 Forbidden`. Если ключа нет -> запрос проксируется дальше.
* **Wire Tap:** Метаданные ВСЕХ запросов асинхронно отправляются в Kafka топик `raw-api-logs`.

### 3.2. Apache Flink (Аналитический модуль)

* **Функция:** Stateful-обработка потока и вычисление математических аномалий.
* **Логика:**
  * Читает `raw-api-logs`.
  * Делает `keyBy(tpp_id)`.
  * Применяет `Sliding Event-Time Window` (Размер: 5 минут, Шаг: 1 минута).
  * Внутри окна считает метрики (например, `Unique_Account_IDs_Count`).
  * Считает **Robust Z-Score** на основе медианы и MAD (Абсолютное медианное отклонение). Порог `M_threshold = 3.5`.
  * Если порог превышен, генерирует JSON-алерт и отправляет его в Kafka топик `security-incidents`.

### 3.3. AI Decision Service (Spring Boot + Spring AI)

* **Функция:** Ядро системы, оркестратор ИИ и работы с БД.
* **Логика:**
  * Слушает топик `security-incidents`.
  * Сохраняет сырой инцидент в PostgreSQL.
  * Формирует системный промпт через `PromptTemplate` Spring AI.
  * Вызывает Ollama с требованием `Structured Output` (формат JSON).
  * Сохраняет `AI_Verdict` в PostgreSQL (`JSONB` колонка).
  * Если `risk_level == CRITICAL` и `confidence > 0.90`, то пишет команду блокировки в Redis с TTL = 3600 сек.
  * Отправляет уведомление на Frontend через WebSocket.

## 4. Контракты данных (JSON Schemas)

### 4.1. Kafka Topic: `raw-api-logs`

Сырое событие от шлюза.

```json
{
  "event_id": "uuid",
  "timestamp": "2026-04-04T10:11:00Z",
  "tpp_id": "client_8f92a1b",
  "http_method": "GET",
  "endpoint": "/v1/accounts/102",
  "response_status": 200
}
```

### 4.2. Kafka Topic: `security-incidents`

Алерт от Flink в Spring Boot.

```json
{
  "incident_id": "uuid",
  "tpp_id": "client_8f92a1b",
  "timestamp": "2026-04-04T10:15:30Z",
  "tripped_metric": "Unique_Account_IDs_Count",
  "baseline_median": 13.0,
  "baseline_mad": 1.0,
  "current_window_value": 89.0,
  "calculated_robust_z_score": 51.26,
  "recent_endpoints_accessed": ["/v1/accounts/102", "/v1/accounts/103"]
}
```

### 4.3. Structured Output от Ollama (Llama 3)

Ожидаемый ответ от нейросети.

```json
{
  "risk_level": "CRITICAL",
  "confidence_score": 0.95,
  "reasoning_text": "Выявлен резкий всплеск по метрике уникальных счетов. Паттерн запросов характерен для горизонтального перебора ID ресурсов (уязвимость BOLA).",
  "recommended_action": "IMMEDIATE_BLOCK"
}
```

## 5. Схема базы данных (PostgreSQL)

Схема использует UUID и JSONB для гибкости.

* **Таблица `tpp_registry`**: `id`, `client_id`, `org_name`, `status`.
* **Таблица `incidents`**: `id`, `tpp_id`, `timestamp`, `metric_name`, `robust_z_score`, `raw_context (JSONB)`.
* **Таблица `ai_verdicts`**: `id`, `incident_id`, `structured_output (JSONB)`, `generated_at`.
* **Таблица `soc_audit_logs`**: `id`, `incident_id`, `user_id`, `manual_action` (BLOCK, FALSE_POSITIVE), `logged_at`.

## 6. Алгоритм Robust Z-Score (Для реализации во Flink)

Вместо классического отклонения использовать медиану:

1. `X_med = median(X)`
2. `MAD = median(|X_i - X_med|)`
3. `M_i = (0.6745 * (x_t - X_med)) / MAD`
4. Если `|M_i| > 3.5` -> генерируем инцидент.

## 7. Frontend / SOC Dashboard

Фронтенд реализуется как отдельный SPA-модуль `soc-frontend` на React + TypeScript + Vite. Он подключается не к gateway, а к `soc-decision-engine`, потому что именно этот сервис владеет SOC-данными, PostgreSQL-сущностями, REST API и WebSocket-уведомлениями.

Целевая связка:

```text
SOC Frontend -> REST /api/* -> SOC Decision Engine -> PostgreSQL/Redis
SOC Frontend -> STOMP /ws/incidents -> SOC Decision Engine -> /topic/incidents
```

Основные экраны:
- `Login` - русскоязычная страница входа; до появления backend-auth может использовать mock/dev-auth, но структура должна быть готова к реальной авторизации;
- `Dashboard` - сводка состояния, KPI, график активности, последние инциденты;
- `Incidents` - таблица инцидентов с фильтрами и поиском;
- `Incident Details` - split-screen карточка расследования: технические метрики Flink, raw JSON, AI verdict, confidence, automated response;
- `TPP Clients` - состояние партнеров, блокировки и unblock;
- `Reports` - агрегированные отчеты на будущих backend endpoints;
- `Settings/Profile` - зона администратора и ролевой модели.

Ролевая модель на фронте закладывается сразу:
- `OPERATOR` - просмотр инцидентов, расследование, false positive, подтверждение блокировки и unblock при наличии backend-разрешений;
- `ADMIN` - права оператора плюс runtime-настройки алгоритма, TTL блокировки, decision mode, LLM provider/model, observability, users/roles.

Frontend-auth реализуется через `soc-decision-engine`: `POST /api/auth/login` выдает stateless Bearer JWT, `GET /api/auth/me` возвращает текущего пользователя, а `GET/POST /api/admin/users` доступен только роли `ADMIN`. Spring Security проверяет роли на backend-слое; React role guard остается UX-навигацией, но не является единственной защитой. Первые локальные пользователи создаются bootstrap-сервисом из `SOC_AUTH_*` переменных.

Интерфейс этапа 5 фиксируется полностью русскоязычным. Основная тема - темная SOC-тема из макетов; поддержку инвертированной темы нужно заложить через CSS variables/theme-provider, чтобы не переписывать компоненты позже.

Дизайн-референсы:
- `exmples-front/Mockup1.png` - главный dashboard;
- `exmples-front/Mockup2.png` - карточка инцидента;
- `exmples-front/AdobeColor-My Color Theme.jpeg` - палитра;
- `soc-dashboard-wireframes/` - Figma AI export на React/Vite, используется как визуальный референс, а не как production-код.

Подробная аналитика этапа 5: `ANALYTICS_STAGE_5.md`.

Актуальный архитектурный backlog по SOC Dashboard:
- `GET /api/incidents` развился от простого списка к серверной фильтрации, сортировке и пагинации по статусу, TPP, уровню риска, периоду и времени события/создания.
- Dashboard получил отдельный time-series API `GET /api/dashboard/timeseries` с выбором метрики и периода агрегации: `1h`, `24h`, `7d`, `30d`.
- Названия графиков и метрик на UI должны оставаться человекочитаемыми и не привязываться к одной внутренней Flink-метрике; текущий заголовок графика: `Динамика инцидентов безопасности`.
- Текущий демонстрационный поток в основном приводит к `CRITICAL`/block сценариям. Для полноценного SOC UI нужны сценарии `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`, `MANUAL_REVIEW` и нормальные/пороговые окна без автоматической блокировки.
- Flink-аналитика сейчас реализует BOLA по `Unique_Account_IDs_Count`. Будущие метрики для dashboard и rule/LLM decisioning: `Request_Rate`, `Failed_Auth_Count`, `Unique_Endpoint_Count` и BFLA/abuse-метрики после расширения raw API events.

