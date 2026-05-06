# Аналитика этапа 4: AI Decision Service

## Оглавление

1. [Цель этапа](#цель-этапа)
2. [Текущее место в архитектуре](#текущее-место-в-архитектуре)
3. [Границы модуля](#границы-модуля)
4. [Сверка с PDF-проектированием](#сверка-с-pdf-проектированием)
5. [Вывод по LLM/API](#вывод-по-llmapi)
6. [Поток обработки](#поток-обработки)
7. [Контракты данных](#контракты-данных)
8. [Модель хранения PostgreSQL](#модель-хранения-postgresql)
9. [Логика принятия решения](#логика-принятия-решения)
10. [Конфигурация](#конфигурация)
11. [План реализации](#план-реализации)
12. [План тестирования](#план-тестирования)
13. [Smoke-сценарий этапа](#smoke-сценарий-этапа)
14. [Риски и открытые вопросы](#риски-и-открытые-вопросы)
15. [Критерии готовности](#критерии-готовности)
16. [Источники по API/LLM](#источники-по-apillm)

## Цель этапа

Этап 4 должен замкнуть контур реагирования:

```text
Flink -> Kafka security-incidents -> AI Decision Service -> PostgreSQL
                                                  -> Redis block:tpp:{id} -> Gateway 403
                                                  -> REST/WS API for SOC UI
```

После этапа 3 система уже умеет находить технические инциденты BOLA и писать их в `security-incidents`.
Этап 4 добавляет бизнес-решение: сохранить инцидент, получить структурированный AI-вердикт, при высоком риске записать Redis-блокировку и дать API для будущего SOC-интерфейса.

## Текущее место в архитектуре

Сейчас реализовано:

- gateway пишет `raw-api-logs`;
- Flink читает `raw-api-logs`;
- Flink пишет `security-incidents`;
- gateway умеет блокировать TPP по Redis-ключу `block:tpp:{tpp_id}`;
- автоматического читателя `security-incidents` пока нет.

Новый модуль должен стать первым потребителем `security-incidents`.

## Границы модуля

Рекомендуемое имя: `soc-decision-engine`.

Форма: отдельное Spring Boot приложение, а не часть gateway.

Причины:

- gateway должен оставаться быстрым enforcer/wire tap и не зависеть от LLM/БД;
- AI/DB/Kafka consumer можно запускать и останавливать отдельно;
- на слабом ПК можно поднимать только нужные части;
- будущий frontend будет работать именно с этим backend, а не с gateway.

Ответственность модуля:

- читать Kafka topic `security-incidents`;
- идемпотентно сохранять инциденты в PostgreSQL;
- формировать компактный prompt для LLM;
- получать structured verdict;
- сохранять вердикт;
- при `risk_level=CRITICAL` и достаточной уверенности писать Redis-ключ блокировки;
- публиковать событие для UI через WebSocket;
- отдавать REST API для истории инцидентов и ручных действий.

Не ответственность модуля:

- не принимать TPP-трафик;
- не считать Robust Z-Score заново;
- не хранить сырые API-логи целиком;
- не заменять Flink.

## Сверка с PDF-проектированием

Проверены разделы PDF:

- `2.3.3 Инфологическая модель предметной области`;
- `2.3.4 Даталогическая модель реляционного хранилища`;
- `2.4 Проектирование микросервисной архитектуры и паттернов интеграции`;
- `2.4.4 Паттерны проектирования в коде`;
- `2.5 Проектирование логики сервиса и интеграция с генеративным ИИ`.

Рисунки 7, 8, 12 и 13 удалось просмотреть как изображения из PDF. Вывод: проектная модель в целом корректная и реализуемая, но первая версия этой аналитики была слишком узкой. Для этапа 4 нельзя ограничиваться только `incidents`, `ai_verdicts`, `tpp_registry`, `soc_audit_logs`: в схеме ВКР также заложены `roles`, `users`, `tpp_historical_profiles` и `automated_responses`.

Что оставить из PDF без принципиальной переработки:

- разделение на блоки `roles/users`, `tpp_registry/profiles`, `incidents/verdicts/responses/audit`;
- связь `tpp_registry 1 -> M incidents`;
- связь `tpp_registry 1 -> M tpp_historical_profiles`;
- связь `incidents 1 -> 1 ai_verdicts`;
- связь `incidents 1 -> 1 automated_responses`;
- связь `incidents 1 -> M soc_audit_logs`;
- `roles 1 -> M users`;
- `users 1 -> M soc_audit_logs`;
- хранение structured output и raw context в JSONB;
- UUID для ключей;
- TTL у автоматической реакции, чтобы блокировка не была перманентной.

Что стоит уточнить относительно текста ВКР:

- В рисунке 8 таблица `automated_responses` отражает не "автоматический вердикт", а именно исполненную или предложенную реакцию системы. AI-смысл должен жить в `ai_verdicts`, а факт блокировки/TTL/source/status - в `automated_responses`.
- `tpp_historical_profiles` полезна не для текущей online-детекции Flink, а для ретроспективной аналитики, отображения baseline в UI и будущего переобучения порогов. Flink state остается оперативным источником истины для streaming baseline.
- `users/roles` можно реализовать минимально уже в этапе 4 как модель данных и audit linkage, даже если полноценная авторизация появится позже.
- `incidents` в реализации лучше сделать богаче, чем на рисунке 8: сохранить поля окна, threshold, algorithm и recent endpoints отдельными колонками/JSONB. Это не ломает проектную модель, а уточняет физическую схему под уже реализованный контракт Flink.

Паттерн Strategy из раздела 2.4.4 не является ошибкой. Его стоит реализовать, но не переусложнять:

```text
IncidentProcessorFacade
  -> PromptStrategyResolver
  -> PromptStrategy
       -> BolaPromptStrategy
       -> BflaPromptStrategy
       -> DefaultPromptStrategy
  -> LlmClientPort
       -> MockLlmClient
       -> RuleBasedDecisionClient
       -> OpenAiCompatibleLlmClient
       -> OllamaLlmClient
```

Для текущего этапа реально реализовать `BolaPromptStrategy` и `DefaultPromptStrategy`. `BflaPromptStrategy` можно заложить интерфейсно, но не активировать до появления соответствующей метрики во Flink.

Паттерн Adapter тоже уместен: внешний LLM должен быть скрыт за `LlmClientPort`, чтобы можно было переключаться между mock/rule-based/OpenAI-compatible/Ollama без переписывания `IncidentProcessorFacade`.

## Вывод по LLM/API

Локальную модель через Ollama на текущем слабом компьютере лучше не поднимать как основной путь. Даже небольшая локальная LLM добавит заметную нагрузку по RAM/CPU и усложнит smoke. Ollama можно оставить как будущий optional profile.

Практичный путь для ВКР:

1. Реализовать `LlmDecisionClient` как интерфейс.
2. Добавить `mock-llm` режим, который имитирует внешний API, но возвращает заранее подготовленный structured output по правилам значений.
3. Добавить `rule-based` fallback, который работает без внешнего API и нужен для тестов/smoke.
4. Добавить внешний `openai-compatible` профиль через Spring AI или небольшой HTTP-клиент.
5. Секреты хранить только в environment variables, не в git.

Про ChatGPT Plus: подписка ChatGPT Plus не включает API-использование. ChatGPT и API Platform имеют разные биллинговые системы, а API оплачивается отдельно. Значит, текущая Plus-подписка полезна для ручной работы в web-интерфейсе, но не дает готовый внешний API-ключ для приложения.

Рекомендуемые варианты ключа:

- **Mistral Experiment**: хороший бесплатный вариант для прототипа. По официальной документации Experiment plan дает бесплатный API-доступ без банковской карты, но нужен аккаунт и верификация телефона. Есть API keys и JSON mode.
- **GroqCloud Free**: хороший вариант для быстрых ответов и слабого ПК, потому что инференс внешний. Есть free plan и OpenAI-compatible API. Для нашей задачи подойдет, если выбранная модель стабильно возвращает JSON.
- **OpenAI API**: наиболее прямой вариант для structured outputs, но это отдельный платный API-аккаунт, не ChatGPT Plus.
- **OpenRouter free models**: возможный fallback для экспериментов, но для дипломного прототипа хуже как основной вариант из-за маршрутизации по разным моделям и менее предсказуемого поведения.

Архитектурное решение: не привязывать бизнес-логику к одному провайдеру. В конфиге должны быть `provider`, `base-url`, `api-key`, `model`, `timeout`, `mode`.

Режимы принятия решения:

- `mock-llm`: имитация внешнего LLM API, возвращает deterministic JSON и подходит для демонстрации "как будто сходили в модель";
- `rule-based`: полностью детерминированная бизнес-логика без LLM-обертки;
- `llm`: только внешний провайдер, при ошибке инцидент помечается `LLM_FAILED`;
- `llm-with-rule-fallback`: сначала внешний провайдер, при ошибке применяется rule-based решение;
- `ollama`: будущий локальный профиль, сейчас не основной из-за памяти.

## Поток обработки

1. Kafka consumer получает `SecurityIncidentEvent` из topic `security-incidents`.
2. Сервис проверяет идемпотентность по `incident_id`.
3. Если инцидент новый, сохраняет его в таблицу `incidents` со статусом `RECEIVED`.
4. Формирует prompt из технического контекста:
   - `tpp_id`;
   - метрика;
   - baseline median/MAD;
   - текущее значение окна;
   - robust z-score;
   - recent endpoints;
   - алгоритм;
   - порог;
   - правила классификации BOLA.
5. Выбирает prompt strategy по типу инцидента.
6. Вызывает mock/rule-based/LLM client согласно `soc.decision.mode`.
7. Валидирует structured output.
8. Сохраняет `ai_verdicts`.
9. Если решение требует блокировки, создает `automated_responses` и пишет Redis:

```text
SET block:tpp:{tpp_id} {decision_id} EX {ttl_seconds}
```

10. Обновляет статус инцидента:
   - `VERDICT_READY`;
   - `BLOCKED`;
   - `LLM_FAILED`;
   - `IGNORED`;
   - `FALSE_POSITIVE`.
11. Пишет `soc_audit_logs`.
12. Отправляет WebSocket-событие для SOC UI.

## Контракты данных

### Вход: Kafka `security-incidents`

Текущий контракт от Flink:

```json
{
  "incident_id": "uuid",
  "tpp_id": "client_A",
  "timestamp": "2026-05-05T10:05:00Z",
  "window_start": "2026-05-05T10:00:00Z",
  "window_end": "2026-05-05T10:05:00Z",
  "tripped_metric": "Unique_Account_IDs_Count",
  "baseline_median": 3.0,
  "baseline_mad": 0.0,
  "current_window_value": 25.0,
  "calculated_robust_z_score": 4.5,
  "threshold": 3.5,
  "algorithm": "ROBUST_Z_SCORE_MEDIAN_MAD",
  "history_windows_count": 3,
  "recent_endpoints_accessed": ["/api/v1/accounts/101"]
}
```

### Structured output: AI verdict

Рекомендуемый JSON:

```json
{
  "risk_level": "CRITICAL",
  "confidence_score": 0.95,
  "attack_type": "BOLA",
  "recommended_action": "IMMEDIATE_BLOCK",
  "block_ttl_seconds": 3600,
  "reasoning_summary": "Резкий рост числа уникальных account_id относительно baseline; паттерн похож на горизонтальный перебор ресурсов.",
  "operator_note": "Проверить легитимность доступа TPP к затронутым счетам."
}
```

Разрешенные значения:

- `risk_level`: `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`;
- `attack_type`: `BOLA`, `BFLA`, `RATE_ABUSE`, `UNKNOWN`;
- `recommended_action`: `ALLOW`, `MONITOR`, `MANUAL_REVIEW`, `IMMEDIATE_BLOCK`;
- `confidence_score`: `0.0..1.0`;
- `block_ttl_seconds`: `0..86400`.

Важно: не хранить и не показывать chain-of-thought. Для диплома достаточно `reasoning_summary`.

### REST API MVP

Минимальный API для будущего frontend:

```text
GET  /api/incidents
GET  /api/incidents/{incidentId}
POST /api/incidents/{incidentId}/false-positive
POST /api/incidents/{incidentId}/block
POST /api/tpp/{tppId}/unblock
GET  /api/tpp/{tppId}/status
```

### WebSocket MVP

Endpoint:

```text
/ws/incidents
```

События:

```text
/topic/incidents
```

Payload:

```json
{
  "type": "INCIDENT_BLOCKED",
  "incident_id": "uuid",
  "tpp_id": "client_A",
  "risk_level": "CRITICAL",
  "recommended_action": "IMMEDIATE_BLOCK",
  "created_at": "2026-05-05T10:05:01Z"
}
```

## Модель хранения PostgreSQL

Для этапа 4 принимаем модель из PDF как базовую и расширяем ее техническими полями, которые уже появились в контракте Flink. Минимальная схема должна включать восемь таблиц:

- `roles`;
- `users`;
- `tpp_registry`;
- `tpp_historical_profiles`;
- `incidents`;
- `ai_verdicts`;
- `automated_responses`;
- `soc_audit_logs`.

Это лучше, чем урезанная схема только из четырех таблиц, потому что сразу сохраняет соответствие тексту ВКР и не потребует болезненной миграции перед frontend/role-based UI.

### `roles`

```text
id INT PK
name VARCHAR(50) UNIQUE NOT NULL
permissions JSONB NOT NULL
```

Базовые роли:

- `ADMIN`: настройка параметров системы, просмотр всех данных, ручная блокировка/разблокировка, управление пользователями;
- `SOC_ANALYST`: просмотр инцидентов, подтверждение/отклонение реакций, комментарии расследования.

### `users`

```text
id UUID PK
username VARCHAR(100) UNIQUE NOT NULL
password_hash VARCHAR(255) NOT NULL
role_id INT FK roles(id) NOT NULL
created_at TIMESTAMP WITH TIME ZONE NOT NULL
```

На этапе 4 можно не делать полноценный login/JWT, но таблицы и связи нужны для аудита ручных действий. Для smoke допустим системный пользователь `system` или `admin`.

### `tpp_registry`

```text
id UUID PK
client_id VARCHAR(255) UNIQUE NOT NULL
org_name VARCHAR(255)
status VARCHAR(50) NOT NULL
registered_at TIMESTAMP WITH TIME ZONE NOT NULL
updated_at TIMESTAMP WITH TIME ZONE NOT NULL
```

Статусы: `ACTIVE`, `BLOCKED`, `MANUAL_REVIEW`, `DISABLED`.

Важное уточнение: во входящих событиях gateway/Flink поле называется `tpp_id`, а в БД на рисунке 8 используется `client_id`. В коде лучше явно развести:

```text
SecurityIncidentEvent.tpp_id -> TppRegistry.client_id
```

Если TPP еще нет в реестре, сервис может создать запись автоматически с `org_name = null` и `status = ACTIVE`.

### `tpp_historical_profiles`

```text
id UUID PK
tpp_id UUID FK tpp_registry(id) NOT NULL
profile_date DATE NOT NULL
metric_name VARCHAR(100) NOT NULL
agg_median NUMERIC(10,4)
agg_mad NUMERIC(10,4)
created_at TIMESTAMP WITH TIME ZONE NOT NULL
```

Назначение:

- хранение дневных агрегированных профилей для UI;
- ретроспективный анализ трендов;
- будущая настройка порогов;
- объяснение baseline оператору.

На этапе 4 можно создать таблицу и entity, но заполнять ее отложенно. Текущий Flink хранит online baseline в keyed state и не пишет historical profiles напрямую.

### `incidents`

```text
id UUID PK
incident_id VARCHAR UNIQUE NOT NULL
tpp_id UUID FK tpp_registry(id) NOT NULL
event_timestamp TIMESTAMP WITH TIME ZONE NOT NULL
window_start TIMESTAMP WITH TIME ZONE
window_end TIMESTAMP WITH TIME ZONE
tripped_metric VARCHAR NOT NULL
baseline_median NUMERIC(10,4)
baseline_mad NUMERIC(10,4)
current_window_value NUMERIC(10,4)
calculated_robust_z_score NUMERIC(10,4)
threshold NUMERIC(10,4)
algorithm VARCHAR
history_windows_count INTEGER
recent_endpoints_accessed JSONB
raw_incident JSONB NOT NULL
status VARCHAR NOT NULL
created_at TIMESTAMP WITH TIME ZONE NOT NULL
updated_at TIMESTAMP WITH TIME ZONE NOT NULL
```

Статусы: `RECEIVED`, `VERDICT_READY`, `RESPONSE_PROPOSED`, `BLOCKED`, `LLM_FAILED`, `FALSE_POSITIVE`, `RESOLVED`.

Физическая схема сознательно богаче рисунка 8: это корректное уточнение, потому что Flink уже отдает окно, threshold, algorithm и recent endpoints. Сохранять это только внутри `raw_context` неудобно для SQL-фильтрации и UI.

### `ai_verdicts`

```text
id UUID PK
incident_id UUID FK incidents(id) UNIQUE NOT NULL
provider VARCHAR NOT NULL
model VARCHAR NOT NULL
risk_level VARCHAR NOT NULL
confidence_score NUMERIC(5,4) NOT NULL
attack_type VARCHAR
recommended_action VARCHAR NOT NULL
block_ttl_seconds INTEGER
reasoning_text TEXT
reasoning_summary TEXT
operator_note TEXT
raw_prompt TEXT
structured_output JSONB NOT NULL
raw_response JSONB
is_processed_by_soc BOOLEAN NOT NULL DEFAULT false
created_at TIMESTAMP WITH TIME ZONE NOT NULL
```

`structured_output` соответствует рисунку 8. Отдельные колонки нужны для индексов и сортировки.

### `automated_responses`

```text
id UUID PK
incident_id UUID FK incidents(id) UNIQUE NOT NULL
action_taken VARCHAR(50) NOT NULL
redis_key VARCHAR(255)
block_ttl_sec INT
source VARCHAR(50) NOT NULL
status VARCHAR(50) NOT NULL
reason TEXT
executed_at TIMESTAMP WITH TIME ZONE
expires_at TIMESTAMP WITH TIME ZONE
created_at TIMESTAMP WITH TIME ZONE NOT NULL
```

Назначение таблицы: отделить AI-вердикт от факта реакции. LLM может рекомендовать `IMMEDIATE_BLOCK`, но реакция может быть:

- предложена, но ожидает оператора;
- выполнена автоматически;
- отменена оператором;
- истекла по TTL.

Значения:

- `action_taken`: `NONE`, `MONITOR`, `MANUAL_REVIEW`, `IMMEDIATE_BLOCK`, `UNBLOCK`;
- `source`: `AI`, `RULE_BASED`, `MOCK_LLM`, `SOC_OPERATOR`, `ADMIN`;
- `status`: `PROPOSED`, `EXECUTED`, `EXPIRED`, `CANCELLED`, `FAILED`.

Redis value лучше хранить JSON-строкой, а не просто `1`, чтобы gateway-логи в будущем могли объяснить причину:

```json
{
  "incident_id": "uuid",
  "response_id": "uuid",
  "reason": "BOLA detected by Robust Z-Score and confirmed by AI",
  "source": "MOCK_LLM",
  "ttl_seconds": 3600
}
```

Gateway сейчас проверяет только наличие ключа, поэтому такой value совместим с текущей реализацией.

### `soc_audit_logs`

```text
id UUID PK
incident_id UUID NULL
user_id UUID FK users(id) NULL
tpp_id UUID FK tpp_registry(id) NULL
manual_action VARCHAR(50) NOT NULL
resolution_comment TEXT
details JSONB
logged_at TIMESTAMP WITH TIME ZONE NOT NULL
```

Для автоматических событий, где оператора нет, можно использовать `user_id = null` и `details.actor = AI_DECISION_SERVICE`.

Рекомендуемые значения `manual_action`:

```text
AUTO_BLOCK_CREATED
MANUAL_BLOCK_CONFIRMED
FALSE_POSITIVE_MARKED
TPP_UNBLOCKED
INCIDENT_COMMENTED
SETTINGS_CHANGED
```

### Индексы и ограничения

```text
UNIQUE incidents(incident_id)
UNIQUE tpp_registry(client_id)
UNIQUE ai_verdicts(incident_id)
UNIQUE automated_responses(incident_id)
INDEX incidents(tpp_id, event_timestamp DESC)
INDEX incidents(status, event_timestamp DESC)
INDEX ai_verdicts(risk_level, confidence_score)
INDEX automated_responses(status, expires_at)
INDEX soc_audit_logs(incident_id, logged_at DESC)
```

Миграции лучше делать через Flyway, чтобы схема была воспроизводимой.

### Соответствие моей прошлой аналитике PDF

Предыдущий набор `incidents`, `ai_verdicts`, `tpp_registry`, `soc_audit_logs` был неполным, но не принципиально неверным. Для реализации этапа 4 принимаем расширенную схему выше. В тексте ВКР менять модель данных не требуется, но стоит в пояснении к реализации указать, что физическая таблица `incidents` расширена дополнительными колонками для удобства фильтрации и отображения.

## Логика принятия решения

### Фасад и стратегии prompt

Проектная идея с `IncidentProcessorFacade` и `PromptStrategy` корректна. Реализация должна выглядеть так:

```text
IncidentKafkaConsumer
  -> IncidentProcessorFacade
       -> IncidentService
       -> PromptStrategyResolver
       -> DecisionClientPort
       -> VerdictService
       -> AutomatedResponseService
       -> AuditService
       -> NotificationService
```

`PromptStrategy` выбирается по типу инцидента. На первом шаге тип можно вывести из `tripped_metric`:

```text
Unique_Account_IDs_Count -> BOLA
Privileged_Methods_Rate  -> BFLA
unknown metric           -> DEFAULT
```

Интерфейс:

```java
public interface PromptStrategy {
    AttackType supports();
    IncidentPromptContext buildContext(IncidentEntity incident);
    String buildPrompt(IncidentPromptContext context, String outputSchema);
}
```

MVP-реализации:

- `BolaPromptStrategy`: описывает горизонтальный перебор account/resource id;
- `DefaultPromptStrategy`: нейтральный шаблон для неизвестной метрики;
- `BflaPromptStrategy`: можно создать как заглушку/скелет, но включить позже, когда Flink начнет отдавать BFLA-метрику.

Это не "фигня в проектировании": Strategy здесь действительно полезна, потому что BOLA и BFLA требуют разного объяснения контекста для LLM. Важно только не делать слишком сложную иерархию раньше появления второй метрики.

### Decision client port

Все варианты "модели" должны реализовывать один порт:

```java
public interface DecisionClientPort {
    AiVerdictResponse analyze(IncidentPromptContext context);
}
```

Реализации:

- `MockLlmDecisionClient`: имитирует внешний API и возвращает structured output по правилам значений;
- `RuleBasedDecisionClient`: не имитирует LLM, а прямо принимает детерминированное решение;
- `OpenAiCompatibleDecisionClient`: ходит во внешний OpenAI-compatible endpoint;
- `OllamaDecisionClient`: будущий локальный adapter.

Отличие `mock-llm` от `rule-based`:

- `mock-llm` нужен для демонстрации архитектурного сценария "мы вызвали AI-клиент и получили JSON";
- `rule-based` нужен как честный fallback без симуляции LLM.

### Rule-based fallback

Нужен обязательно, чтобы:

- smoke работал без API-ключа;
- unit/integration tests были стабильными;
- можно было показать замкнутый контур даже без внешнего провайдера.

Предлагаемое правило:

```text
if tripped_metric == Unique_Account_IDs_Count
and calculated_robust_z_score >= critical_z_score
and current_window_value - baseline_median >= min_unique_accounts_increase
then CRITICAL / IMMEDIATE_BLOCK
else MANUAL_REVIEW or MONITOR
```

Дефолты:

```text
critical_z_score = 3.5
min_unique_accounts_increase = 10
confidence_score = 0.92 for rule-based critical verdict
block_ttl_seconds = 3600
```

### LLM decision

LLM не должен быть единственной защитой. Он интерпретирует уже найденный Flink-инцидент и формирует человекочитаемый вердикт.

Prompt должен быть коротким и жестко структурированным:

- роль: security analyst for Open Banking API;
- задача: classify BOLA risk;
- вход: только JSON инцидента и правила;
- выход: строго JSON по схеме;
- запрет: не выдумывать поля, не добавлять markdown.

После ответа:

- распарсить JSON;
- проверить enum-значения;
- ограничить `confidence_score`;
- ограничить `block_ttl_seconds`;
- если парсинг не удался, сохранить ошибку и применить fallback-политику.

## Конфигурация

Файл будущего модуля:

```text
soc-decision-engine/src/main/resources/application.yaml
```

Рекомендуемые секции:

```yaml
server:
  port: 8081

soc:
  decision:
    mode: mock-llm # mock-llm | rule-based | llm | llm-with-rule-fallback | ollama
    block-threshold-risk: CRITICAL
    block-min-confidence: 0.90
    block-ttl: PT1H
    fail-open-on-llm-error: false
    require-human-approval-for-block: false
    critical-z-score: 3.5
    min-unique-accounts-increase: 10

  kafka:
    bootstrap-servers: localhost:9094
    incidents-topic: security-incidents
    group-id: soc-decision-engine
    auto-offset-reset: latest

  redis:
    block-key-prefix: block:tpp:

  llm:
    provider: openai-compatible
    base-url: https://api.groq.com/openai/v1
    model: llama-3.3-70b-versatile
    api-key-env: SOC_LLM_API_KEY
    timeout: PT20S
    temperature: 0.0

  mock-llm:
    enabled-delay: PT0.2S
    critical-confidence: 0.95
    medium-confidence: 0.70
```

Spring infrastructure:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/openbanking_soc
    username: soc_admin
    password: soc_password

  jpa:
    hibernate:
      ddl-auto: validate

  flyway:
    enabled: true

  data:
    redis:
      host: localhost
      port: 6379
```

Environment variables:

```text
SOC_LLM_API_KEY
SOC_LLM_BASE_URL
SOC_LLM_MODEL
SOC_DECISION_MODE
SOC_BLOCK_TTL
SOC_REQUIRE_HUMAN_APPROVAL_FOR_BLOCK
SOC_KAFKA_BOOTSTRAP_SERVERS
SOC_POSTGRES_URL
SOC_POSTGRES_USER
SOC_POSTGRES_PASSWORD
```

Секреты нельзя коммитить. Для локального запуска можно использовать PowerShell:

```powershell
$env:SOC_LLM_API_KEY="..."
```

## План реализации

1. Создать отдельный Maven-проект `soc-decision-engine`.
2. Добавить зависимости:
   - Spring Boot web;
   - Spring Kafka;
   - Spring Data JPA;
   - PostgreSQL driver;
   - Flyway;
   - Redis;
   - WebSocket;
   - Jackson;
   - Spring AI или HTTP-клиент для OpenAI-compatible API.
3. Зафиксировать `application.yaml` со всеми параметрами.
4. Создать DTO:
   - `SecurityIncidentEvent`;
   - `AiVerdictResponse`;
   - `IncidentPromptContext`;
   - REST response DTO.
5. Создать JPA entities:
   - `RoleEntity`;
   - `UserEntity`;
   - `IncidentEntity`;
   - `AiVerdictEntity`;
   - `TppRegistryEntity`;
   - `TppHistoricalProfileEntity`;
   - `AutomatedResponseEntity`;
   - `SocAuditLogEntity`.
6. Добавить Flyway migration `V1__init_soc_decision_engine.sql`.
7. Реализовать Kafka consumer:
   - чтение `security-incidents`;
   - идемпотентность по `incident_id`;
   - обработка ошибок без падения consumer loop.
8. Реализовать `IncidentProcessorFacade`.
9. Реализовать `IncidentService`.
10. Реализовать `PromptStrategyResolver`.
11. Реализовать `BolaPromptStrategy` и `DefaultPromptStrategy`.
12. Заложить `BflaPromptStrategy` как расширение под будущую метрику.
13. Реализовать `DecisionClientPort`.
14. Реализовать `MockLlmDecisionClient`.
15. Реализовать `RuleBasedDecisionClient`.
16. Реализовать `OpenAiCompatibleDecisionClient` для внешнего API.
17. Реализовать валидацию structured output.
18. Реализовать `AutomatedResponseService`.
19. Реализовать `RedisBlockService`.
20. Реализовать `AuditService`.
21. Реализовать REST API.
22. Реализовать WebSocket notification service.
23. Добавить unit/integration tests.
24. Добавить smoke-скрипт `src/test/resources/smoke-soc-decision-engine.ps1`.
25. Обновить README/AGENTS/PLAN_DEV по результатам реализации.

## План тестирования

### Unit tests

- JSON mapping `SecurityIncidentEvent`;
- idempotency key по `incident_id`;
- `PromptStrategyResolver` выбирает BOLA strategy по `Unique_Account_IDs_Count`;
- `BolaPromptStrategy` строит контекст без сырых логов;
- `MockLlmDecisionClient` возвращает deterministic structured output;
- rule-based verdict:
  - critical BOLA;
  - low/monitor;
  - boundary values;
- validation of LLM output;
- сохранение `AutomatedResponseEntity` отдельно от `AiVerdictEntity`;
- Redis key format and TTL;
- audit log для automated/manual actions;
- REST DTO mapping.

### Integration tests без Docker

- Spring context на random port;
- mocked Kafka/Redis/LLM;
- H2 или Testcontainers PostgreSQL по возможности. Если Testcontainers тяжелый для ПК, для unit слоя использовать H2, а PostgreSQL проверять smoke-скриптом.

### Smoke с Docker

- поднять PostgreSQL, Redis, Kafka;
- запустить `soc-decision-engine` в `rule-based` mode;
- отправить тестовый инцидент в `security-incidents`;
- проверить запись в PostgreSQL;
- проверить Redis key `block:tpp:{id}`;
- отправить запрос в gateway от этого TPP;
- получить `403`.

## Smoke-сценарий этапа

Минимальная последовательность после реализации:

```powershell
docker compose up -d
.\mvnw.cmd spring-boot:run
.\mvnw.cmd -f .\flink-anomaly-detector\pom.xml package -DskipTests
java -jar flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar --window-size=PT20S --window-slide=PT10S --min-history-windows=2 --history-capacity=10 --min-absolute-increase=5 --watermark-out-of-orderness=PT1S --group-id=flink-stage4-smoke
.\mvnw.cmd -f .\soc-decision-engine\pom.xml spring-boot:run -Dspring-boot.run.profiles=local -Dspring-boot.run.arguments="--soc.decision.mode=mock-llm"
python traffic-generator\traffic_generator.py --gateway-url http://localhost:8080 --attack-min-interval 1 --attack-max-interval 1 --attack-min-requests 30 --attack-max-requests 50
```

Ожидаемый результат:

- Flink пишет инцидент в `security-incidents`;
- `soc-decision-engine` сохраняет инцидент и вердикт;
- `soc-decision-engine` сохраняет запись в `automated_responses`;
- при CRITICAL пишет Redis key;
- последующие запросы атакующего TPP получают `403`;
- Kafka UI показывает оба потока;
- PostgreSQL содержит `incidents`, `ai_verdicts`, `automated_responses`, `soc_audit_logs`.

## Риски и открытые вопросы

- Spring Boot 4 и Spring AI совместимость нужно проверить перед реализацией по актуальной версии dependency management.
- Внешние free API имеют rate limits и могут быть недоступны; smoke не должен от них зависеть.
- LLM может вернуть невалидный JSON; нужен строгий parser + fallback.
- Нельзя коммитить API keys.
- Если consumer повторно получит тот же `incident_id`, блокировку и вердикт нельзя создавать дублем.
- Автоблокировка должна иметь TTL, иначе можно навсегда заблокировать тестового TPP.
- Для диплома надо явно объяснить, что ИИ принимает бизнес-вердикт на основе уже детектированной математической аномалии, а не ищет аномалии с нуля.
- В тексте PDF упоминается локальная Ollama как основной вариант ради конфиденциальности. В реализации для слабого ПК нужен внешний или mock-профиль; в тексте ВКР стоит отразить это как ограничение прототипного окружения, а не как отказ от целевой архитектуры.
- BFLA strategy нельзя полноценно активировать до появления BFLA-метрики во Flink.

## Критерии готовности

Этап 4 готов, когда:

- отдельный модуль `soc-decision-engine` запускается независимо;
- Kafka consumer читает `security-incidents`;
- инциденты сохраняются в PostgreSQL идемпотентно;
- схема содержит `roles`, `users`, `tpp_registry`, `tpp_historical_profiles`, `incidents`, `ai_verdicts`, `automated_responses`, `soc_audit_logs`;
- есть structured verdict;
- есть `mock-llm` режим без внешнего API;
- есть `rule-based` fallback без внешнего API;
- есть Strategy-подбор prompt для BOLA и default-сценария;
- есть LLM-профиль через внешний ключ;
- при CRITICAL создается Redis key `block:tpp:{id}`;
- gateway начинает возвращать `403` после решения сервиса;
- REST API отдает историю;
- WebSocket публикует событие нового инцидента;
- smoke подтверждает полный контур `attack -> incident -> verdict -> block -> 403`.

## Источники по API/LLM

- OpenAI Help Center: ChatGPT и API Platform имеют раздельный биллинг, API usage не входит в ChatGPT Plus.
- OpenAI Help Center: API service оплачивается отдельно от ChatGPT, для API нужен отдельный pay-as-you-go или иной API plan.
- Spring AI Reference: `BeanOutputConverter`, `StructuredOutputConverter`, `ChatClient.entity(...)`, native structured output и JSON mode.
- Spring AI Reference: OpenAI chat model properties `spring.ai.openai.api-key`, `spring.ai.openai.base-url`.
- Mistral Docs: Experiment plan дает бесплатный API-доступ без банковской карты, API keys создаются в Studio, есть JSON mode.
- GroqCloud: есть Free plan, OpenAI-compatible API и API keys в console.
