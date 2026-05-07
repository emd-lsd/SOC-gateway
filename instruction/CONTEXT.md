# Контекст ВКР и актуальное состояние реализации

Документ предназначен для передачи контекста в новые чаты и для дообогащения второй главы ВКР фрагментами реализации.

Дата актуализации: 2026-05-07.

## 1. Тема ВКР

«Система автономного анализа аномалий и принятия решений на платформе Open Banking API».

Система реализуется как прототип центра мониторинга и реагирования для Open Banking API. Основной сценарий: легитимный TPP начинает аномально обращаться к большому числу счетов, система обнаруживает BOLA-поведение, формирует инцидент, интерпретирует его через AI Decision Service и применяет блокировку через gateway.

## 2. Предметная область и проблема

Домен: корпоративные информационные системы в области FinTech и Open Banking.

Объект: Open Banking API, через который сторонние поставщики услуг, TPP, обращаются к банковским ресурсам.

Проблема: традиционные WAF/API Gateway/static rate limiting решения анализируют запросы локально и плохо учитывают временной поведенческий контекст. Это оставляет слепую зону для логических атак вроде BOLA/BFLA, когда партнер формально авторизован, но злоупотребляет доступом.

Цель прототипа: показать замкнутый контур обнаружения, анализа и реагирования:

```text
сбор API-событий -> потоковая аналитика -> инцидент -> AI/rule verdict -> реакция -> audit/frontend
```

## 3. Актуальная архитектура реализации

Фактический контур проекта:

```text
traffic-generator -> Security Gateway -> Kafka raw-api-logs -> Flink anomaly detector
Flink anomaly detector -> Kafka security-incidents -> SOC Decision Engine -> PostgreSQL
SOC Decision Engine -> Redis block:tpp:{client_id} -> Security Gateway -> HTTP 403
SOC Frontend -> REST /api/** + STOMP /ws/incidents -> SOC Decision Engine
```

Основные модули:
- `ob-security-gateway` - Spring Cloud Gateway, enforcer и wire tap.
- `flink-anomaly-detector` - отдельный Maven-проект с Apache Flink job.
- `soc-decision-engine` - Spring Boot backend для инцидентов, AI verdict, реакции, REST/WS и auth.
- `traffic-generator` - Python-генератор нормального и атакующего TPP-трафика.
- `soc-frontend` - Vite + React + TypeScript SOC Dashboard.

Инфраструктура в `docker-compose.yaml`:
- PostgreSQL `ob-postgres`;
- Redis `ob-redis`;
- Kafka KRaft `ob-kafka`;
- Kafka UI `ob-kafka-ui`;
- Ollama-заглушка `ob-ollama`.

## 4. Security Gateway

Технологии:
- Java 17;
- Spring Boot 4.0.6;
- Spring Cloud Gateway WebFlux;
- Reactive Redis;
- Spring Kafka.

Ключевые классы:
- `SecurityAuditGlobalFilter` - глобальный фильтр gateway.
- `RawApiLogProducer` - отправка событий в Kafka.
- `RawApiLogDto` - контракт события `raw-api-logs`.
- `MockCoreBankingController` - локальная заглушка core banking backend.
- `KafkaTopicConfig` - создание topic `raw-api-logs`.

Логика:
1. Gateway принимает запросы `/api/v1/**`.
2. Читает `X-TPP-ID`.
3. Проверяет Redis key `block:tpp:{tpp_id}`.
4. Если ключ есть, возвращает `403 Forbidden`.
5. Если ключа нет, прокидывает запрос в mock core backend.
6. Асинхронно пишет событие в Kafka topic `raw-api-logs`.

Пример события:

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

## 5. Traffic Generator

Путь: `traffic-generator/traffic_generator.py`.

Реализует:
- нормальный режим: `client_A`, `client_B`, `client_C` ходят к счетам `1..20`;
- BOLA-всплеск: один клиент делает серию быстрых запросов к счетам `1..1000`;
- заголовок `X-TPP-ID` обязателен;
- `403` логируется как `[BLOCKED]`.

Выбран Python, потому что отдельный процесс с `requests` легче для слабого компьютера, чем дополнительный JVM-модуль.

## 6. Flink Anomaly Detector

Путь: `flink-anomaly-detector/`.

Ключевые классы:
- `AnomalyDetectorJob`;
- `UniqueAccountsWindowFunction`;
- `AnomalyDetectionProcessFunction`;
- `AnomalyDetectorConfig`;
- model/serde/service/util классы.

Текущая активная метрика:

```text
Unique_Account_IDs_Count
```

Алгоритм:
1. Flink читает Kafka topic `raw-api-logs`.
2. Фильтрует успешные `2xx` ответы, чтобы `403` после блокировки не портил baseline.
3. Делает `keyBy(tpp_id)`.
4. Считает количество уникальных account id в sliding event-time window.
5. Для каждого TPP хранит историю нормальных окон.
6. Считает median, MAD и robust z-score.
7. Если порог превышен, публикует инцидент в `security-incidents`.
8. Аномальное окно не добавляется в baseline, чтобы не отравлять профиль.

Контракт `security-incidents`:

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

## 7. SOC Decision Engine

Путь: `soc-decision-engine/`.

Технологии:
- Spring Boot 4.0.6;
- Spring Web MVC;
- Spring Kafka;
- Spring Data JPA;
- Flyway;
- PostgreSQL;
- Redis;
- Spring WebSocket/STOMP;
- Spring Security;
- OpenAI Java SDK для OpenAI-compatible provider.

Ключевые пакеты:
- `controller` - REST endpoints;
- `service` - orchestration, auth, Redis, audit, user management;
- `kafka` - consumer `security-incidents`;
- `entity` и `repository` - JPA;
- `notification` - WebSocket notification;
- `config` - properties, security, logging/web config.

Основная логика:
1. Kafka consumer читает `security-incidents`.
2. `IncidentProcessorFacade` нормализует событие.
3. Инцидент сохраняется в PostgreSQL.
4. Выбирается decision client:
   - `mock-llm`;
   - `rule-based`;
   - `llm`;
   - `llm-with-rule-fallback`.
5. Prompt strategy формирует русскоязычный контекст для LLM. Enum-поля остаются английскими, но reasoning/operator note должны быть на русском.
6. Вердикт сохраняется в `ai_verdicts`.
7. Реакция сохраняется в `automated_responses`.
8. При критичном решении создается Redis key `block:tpp:{client_id}`.
9. Пишется audit log.
10. Во frontend отправляется STOMP-уведомление.

## 8. База данных

Flyway-миграции:
- `V1__init_soc_decision_engine.sql`;
- `V2__auth_operator_role.sql`.

Основные таблицы:
- `roles`;
- `users`;
- `tpp_registry`;
- `tpp_historical_profiles`;
- `incidents`;
- `ai_verdicts`;
- `automated_responses`;
- `soc_audit_logs`.

`V2__auth_operator_role.sql` добавляет роль `OPERATOR`. Первые пользователи создаются не SQL-миграцией, а bootstrap-сервисом при запуске.

## 9. Auth и роли SOC

Реализовано в `soc-decision-engine` через Spring Security + stateless JWT.

Endpoints:
- `POST /api/auth/login`;
- `GET /api/auth/me`;
- `GET /api/admin/users`;
- `POST /api/admin/users`.

Роли:
- `ADMIN`;
- `OPERATOR`.

Dev-пользователи создаются автоматически при старте, если `SOC_AUTH_BOOTSTRAP_ENABLED=true`:

```text
admin / admin123
operator / operator123
```

Настройки:
- `SOC_AUTH_JWT_SECRET`;
- `SOC_AUTH_TOKEN_TTL`;
- `SOC_AUTH_BOOTSTRAP_ENABLED`;
- `SOC_AUTH_ADMIN_USERNAME`;
- `SOC_AUTH_ADMIN_PASSWORD`;
- `SOC_AUTH_OPERATOR_USERNAME`;
- `SOC_AUTH_OPERATOR_PASSWORD`.

Frontend хранит Bearer token в `localStorage` и добавляет `Authorization: Bearer ...` во все REST-запросы.

Важно: если при логине появляется `No static resource api/auth/login`, значит запущен старый jar/процесс `soc-decision-engine` без `AuthController`. Нужно остановить процесс, пересобрать jar и запустить заново.

## 10. SOC Frontend

Путь: `soc-frontend/`.

Технологии:
- Vite;
- React;
- TypeScript;
- TanStack Query;
- React Router;
- STOMP client;
- Recharts;
- lucide-react.

Экраны:
- `/login` - backend-auth login;
- `/dashboard` - KPI, график time-series, последние инциденты;
- `/incidents` - список инцидентов, серверные фильтры и сортировка;
- `/incidents/:incidentId` - карточка расследования;
- `/tpp-clients` - TPP clients и unblock;
- `/reports` - базовые агрегаты;
- `/settings` - admin cabinet: runtime settings read-only, список пользователей, создание пользователей.

REST/WS интеграция:
- `GET /api/dashboard/summary`;
- `GET /api/dashboard/timeseries`;
- `GET /api/incidents`;
- `GET /api/incidents/{incidentId}`;
- `POST /api/incidents/{incidentId}/false-positive`;
- `POST /api/incidents/{incidentId}/block`;
- `GET /api/tpp`;
- `GET /api/tpp/{tppId}/status`;
- `POST /api/tpp/{tppId}/unblock`;
- `GET /api/settings/runtime`;
- `STOMP /ws/incidents`, subscription `/topic/incidents`.

Особенности:
- UI полностью русский.
- Основная тема темная, есть переключение темы.
- Header: `Мониторинг Open Banking API`.
- Dashboard graph: `Динамика инцидентов безопасности`.
- Toast по новым инцидентам скрывается автоматически примерно через 7 секунд.
- При вводе в фильтры инцидентов используется `keepPreviousData`, чтобы input не терял фокус на каждом refetch.

## 11. Проверки и тесты

Gateway:

```powershell
.\mvnw.cmd test
```

Flink:

```powershell
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml test
```

SOC Decision Engine:

```powershell
.\mvnw.cmd -f .\soc-decision-engine\pom.xml test
```

На текущем состоянии проходят 19 тестов `soc-decision-engine`, включая:
- `AuthServiceTest`;
- `JwtServiceTest`;
- `RuleBasedDecisionClientTest`;
- `MockLlmDecisionClientTest`;
- `RedisBlockServiceTest`;
- controller tests для dashboard/incidents.

Frontend:

```powershell
cd soc-frontend
npm.cmd run build
```

Build проходит, остается стандартный Vite warning о размере чанка.

## 12. Ручной запуск актуального контура

1. Поднять инфраструктуру:

```powershell
docker compose up -d
```

2. Запустить gateway:

```powershell
.\mvnw.cmd spring-boot:run
```

3. Собрать и запустить Flink с короткими окнами:

```powershell
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml package -DskipTests
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --bootstrap-servers=localhost:9094 --input-topic=raw-api-logs --output-topic=security-incidents --group-id=flink-manual-quick-1 --starting-offsets=latest --window-size=PT20S --window-slide=PT10S --watermark-out-of-orderness=PT1S --history-capacity=10 --min-history-windows=2 --min-absolute-increase=5 --threshold=3.5
```

4. Собрать и запустить SOC Decision Engine:

```powershell
.\mvnw.cmd -f .\soc-decision-engine\pom.xml package -DskipTests
java -jar soc-decision-engine\target\soc-decision-engine-0.0.1-SNAPSHOT.jar --soc.decision.mode=mock-llm --spring.kafka.consumer.group-id=soc-manual-1
```

5. Запустить frontend:

```powershell
cd soc-frontend
npm.cmd install
npm.cmd run dev
```

6. Запустить traffic generator:

```powershell
python traffic-generator\traffic_generator.py --gateway-url http://localhost:8080 --attack-min-interval 1 --attack-max-interval 1 --attack-min-requests 20 --attack-max-requests 30
```

7. Открыть frontend:

```text
http://localhost:5173
```

Войти:
- `operator / operator123`;
- `admin / admin123`.

## 13. Текущие ограничения и backlog

Ограничения:
- Gateway пока не реализует настоящую авторизацию TPP; `X-TPP-ID` тестовый.
- Flink сейчас детектирует только BOLA по `Unique_Account_IDs_Count`.
- BFLA prompt strategy заложена, но активных BFLA-метрик нет.
- WebSocket handshake `/ws/**` пока public; полноценная STOMP-auth остается backlog.
- `settings` read-only, mutable runtime settings API еще не реализован.
- Default dev users/passwords подходят только для локального прототипа.
- Reports пока базовые.

Ближайший backlog:
- mutable runtime settings API с ролью `ADMIN`;
- смена пароля, отключение пользователей, audit admin user-management действий;
- STOMP-auth;
- TPP filters по текущей Redis-блокировке;
- новые Flink-метрики: `Request_Rate`, `Failed_Auth_Count`, `Unique_Endpoint_Count`;
- severity-сценарии `LOW/MEDIUM/HIGH/CRITICAL`, `MANUAL_REVIEW`, non-blocking anomalies;
- полноценные Reports и frontend tests.

## 14. Материалы для главы 2 ВКР

Для описания реализации можно опираться на:
- архитектурный контур `Gateway -> Kafka -> Flink -> Kafka -> SOC Decision Engine -> Redis/PostgreSQL -> Frontend`;
- паттерн Wire Tap в gateway;
- robust z-score median/MAD во Flink;
- защиту baseline от отравления через запрет добавления аномальных окон;
- Strategy-подход для prompt generation;
- mock/rule-based/LLM decision modes;
- Redis как быстрый enforcement store;
- PostgreSQL как audit/persistence store;
- Spring Security + JWT для SOC frontend auth;
- frontend как SOC dashboard для оператора и администратора.
