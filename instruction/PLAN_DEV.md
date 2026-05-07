### Дорожная карта разработки (План по сервисам)

**Мы будем двигаться от генерации данных к их анализу и интерфейсу. Это позволит на каждом этапе видеть реальный результат и легко отлаживать компоненты.**

**Этап 1: Инфраструктура (Базовый слой)**
В первую очередь мы поднимаем «фундамент» — базы данных и брокер сообщений. Без них ни один из наших сервисов просто не запустится. Это PostgreSQL, Redis, Kafka (в режиме KRaft, без устаревшего Zookeeper для экономии ресурсов) и сервер Ollama.

**Этап 2: Генератор трафика и API Gateway (Слой сбора данных)**
Сначала мы пишем **Spring Cloud Gateway**. Это будет небольшое Spring Boot приложение, которое принимает HTTP-запросы, проверяет Redis на наличие блокировки (Enforcer) и асинхронно кидает сырые логи в Kafka.
Сразу после этого мы пишем **Python-генератор**, который начнет бить по этому шлюзу.
Итог этапа: **Мы видим, как в Kafka сыпятся легитимные логи и логи перебора (BOLA), а шлюз отбивает заблокированных.**

**Этап 3: Apache Flink (Слой потоковой аналитики)**
Теперь, когда у нас есть поток данных в Kafka, мы пишем Flink-приложение. Мы настроим окна по 5 минут, реализуем математику **Robust Z-Score** **(Медиана и MAD) и настроим отправку алерта (JSON-инцидента) в другой топик Kafka.**
Итог этапа: **На фоне обычного трафика Flink будет ловить аномалии и генерировать технические алерты.**

**Этап 4: AI Decision Service (Слой бизнес-логики и ИИ)**
Пишем основное приложение на Spring Boot. Оно будет слушать алерты от Flink, сохранять их в PostgreSQL, формировать красивый промпт и стучаться в Ollama (Llama 3) через Spring AI. Получив Structured Output (оценку риска), сервис запишет токен нарушителя в Redis.
Итог этапа: **Петля замкнется. Python-генератор начнет получать ошибку 403 (блокировка) абсолютно автономно благодаря вердикту ИИ.**

**Этап 5: Фронтенд (Слой визуализации)**
В самом конце мы быстро соберем React-дашборд, который будет ходить по REST API в наш Spring Boot сервис, читать историю из БД и отображать инциденты оператору по тем макетам, которые мы спроектировали.

#### Этап 1: Инфраструктура (Базовый слой)

**Название модуля:** **docker-env** **(Просто папка с docker-compose)**

- [x] **Подготовить** **docker-compose.yml** **(Kafka, PostgreSQL, Redis, Kafka-UI).**
- [x] **Успешно запустить контейнеры.**
- [x] **Проверить доступность баз данных и интерфейса Kafka-UI (порт 8090).**

#### Этап 2: Сбор данных и маршрутизация (API Gateway + Генератор)

**Название модуля:** **security-gateway** **(Spring Boot)**

- [x] **Настроить проект на Spring Cloud Gateway + Reactive Redis + Kafka.**
- [x] **Создать DTO** **RawApiLogDto** **для сериализации логов в JSON.**
- [x] **Написать** **SecurityAuditFilter** **(Global Filter).**
- [x] **Реализовать логику** **Enforcer**: асинхронный поход в Redis (проверка ключа **block:tpp:{id}**). Если есть — возврат **403**.
- [x] **Реализовать логику** **Wire Tap**: отправка метаданных запроса в топик **raw-api-logs**.

* **Название модуля:** **traffic-generator** **(Python-скрипт)\***

- [x] **Написать скрипт, который в цикле шлет легитимные GET/POST запросы на шлюз.**
- [x] **Добавить в скрипт триггер атаки (резкий флуд запросами с разными ID счетов — эмуляция BOLA).**

#### Этап 3: Потоковая аналитика (Apache Flink)

**Название модуля:** **flink-anomaly-detector** **(Java / Flink API)**

- [x] **Зафиксировать отдельный модуль** **flink-anomaly-detector**: отдельный запуск Flink job, без смешивания с gateway-приложением.
- [x] **Настроить подключение к Kafka:** Source **raw-api-logs**, Sink **security-incidents**, отдельный consumer group.
- [x] **Описать DTO/контракты:** **RawApiLogEvent**, **WindowMetricEvent**, **TppProfileState**, **SecurityIncidentEvent**.
- [x] **Реализовать парсинг resource/account id** из endpoint вида **/api/v1/accounts/{id}** для метрики **Unique_Account_IDs_Count**.
- [x] **Реализовать event-time обработку:** timestamp из события gateway, watermark, конфигурируемые задержки.
- [x] **Реализовать партицирование потока:** **keyBy(tpp\_id)**.
- [x] **Настроить скользящее окно:** основной профиль **5 минут / 1 минута**, smoke-профиль с короткими окнами для быстрой проверки.
- [x] **Реализовать оконную метрику** **Unique_Account_IDs_Count** и сбор **recent_endpoints_accessed**.
- [x] **Реализовать хранение состояния (Keyed State):** bounded ring buffer последних нормальных окон, cached baseline median/MAD, **State TTL** для неактивных TPP.
- [x] **Написать алгоритм** **Robust Z-Score**: расчет медианы, расчет MAD, вычисление отклонения, порог **3.5**.
- [x] **Обработать edge cases:** холодный старт профиля, недостаточная история, **MAD = 0**, запрет добавления аномального окна в baseline.
- [x] **При превышении порога** **M > 3.5** **по положительному всплеску** генерировать JSON-алерт и отправлять в topic **security-incidents**.
- [x] **Покрыть модуль unit-тестами:** математика, парсинг, enrichment, state/decision engine, JSON-контракт.
- [x] **Подготовить smoke-скрипт** для Kafka/Flink проверки: **src/test/resources/smoke-flink-anomaly-detector.ps1**.
- [x] **Прогнать Docker smoke** на поднятой инфраструктуре и при необходимости подправить параметры job.

#### Этап 4: Бизнес-логика, ИИ и REST/WS API (Ядро системы)

**Название модуля:** **soc-decision-engine** **(или** **soc-backend**) (Spring Boot)

Подробная аналитика этапа: `ANALYTICS_STAGE_4.md`.

* **Подключение к данным:**

- [x] **Создать отдельный модуль** **soc-decision-engine** **как самостоятельное Spring Boot приложение, не смешивая его с gateway.**
- [x] **Зафиксировать конфигурацию модуля в** **application.yaml**: Kafka, PostgreSQL, Redis, LLM provider, режим decision engine.
- [x] **Добавить Flyway-миграции для PostgreSQL.**
- [x] **Настроить JPA/Hibernate для PostgreSQL и создать сущности по PDF-схеме:** **Role**, **User**, **TppRegistry**, **TppHistoricalProfile**, **Incident**, **AiVerdict**, **AutomatedResponse**, **SocAuditLog**.
- [x] **Настроить Kafka-консьюмер для чтения из топика** **security-incidents** **с идемпотентностью по** **incident_id**.
- [x] **Сохранять raw incident JSON и нормализованные поля инцидента в PostgreSQL.**

* **Интеграция с LLM (Внешнее API):**

- [ ] **Подключить Spring AI.** На текущей реализации вместо Spring AI добавлен официальный OpenAI Java SDK `com.openai:openai-java`; Spring AI оставлен как возможная замена после выбора провайдера.
- [x] **Важно:** **Настроить внешний OpenAI-compatible или Mistral-compatible API-клиент, так как локальная Ollama отключена для экономии памяти.**
- [x] **Сделать интерфейс** **LlmDecisionClient**, **чтобы не привязывать бизнес-логику к одному провайдеру.**
- [x] **Реализовать режим** **mock-llm** **в конфигурации: имитация внешнего API с заранее сформированным Structured Output по значениям инцидента.**
- [x] **Реализовать обязательный** **rule-based fallback** **для smoke-тестов без API-ключа.**
- [x] **Реализовать паттерн Strategy для prompt-контекста:** **PromptStrategy**, **BolaPromptStrategy**, **DefaultPromptStrategy**, скелет **BflaPromptStrategy** под будущую метрику.
- [x] **Сформировать** **PromptTemplate** **со схемой Structured Output для вердикта: risk_level, confidence_score, attack_type, recommended_action, block_ttl_seconds, reasoning_summary.**
- [x] **Добавить строгую валидацию structured output и fallback-поведение при невалидном JSON.**

* **Принятие решений (AI-as-a-Judge):**

- [x] **Получив инцидент из Kafka -> сохранить в БД -> отправить контекст в LLM.**
- [x] **Получить JSON-вердикт -> сохранить в БД.**
- [x] **Создать запись** **AutomatedResponse** **для предложенной или выполненной реакции, отделив ее от AI-вердикта.**
- [x] **Если риск CRITICAL и confidence_score >= порога -> записать ключ** **block:tpp:{id}** **в Redis с TTL.**
- [x] **Обновлять статус инцидента:** **RECEIVED**, **VERDICT_READY**, **BLOCKED**, **LLM_FAILED**, **FALSE_POSITIVE**.
- [x] **Писать audit log для автоматической блокировки и ручных действий.**

* **API для Фронтенда (То, что мы забыли явно выделить):**

- [x] **Разработать REST-контроллеры (**/api/incidents**,** **/api/incidents/{id}/false-positive**).
- [x] **Добавить ручные endpoints:** **/api/incidents/{id}/block**, **/api/tpp/{tppId}/unblock**, **/api/tpp/{tppId}/status**. Реализованы `/api/incidents/{incidentId}/block`, `/api/tpp`, `/api/tpp/{tppId}/unblock`, `/api/tpp/{tppId}/status`, `/api/dashboard/summary` и расширенная карточка `/api/incidents/{incidentId}` для фронта.
- [x] **Настроить WebSockets** **(**/ws/incidents**), чтобы при появлении нового инцидента фронтенд мгновенно получал уведомление без перезагрузки страницы.**

* **Тестирование и smoke:**

- [x] **Покрыть unit-тестами rule-based decision, validation structured output, Redis key/TTL, idempotency.**
- [x] **Подготовить smoke-скрипт** **src/test/resources/smoke-soc-decision-engine.ps1**.
- [x] **Подтвердить полный контур:** **traffic-generator/gateway traffic -> gateway -> raw-api-logs -> Flink -> security-incidents -> soc-decision-engine -> Redis -> gateway 403**. Проверено скриптом **src/test/resources/smoke-full-contour.ps1** на контролируемых HTTP-запросах через gateway.
- [x] **Проверить реальный OpenAI-compatible provider:** добавлен opt-in тест **OpenAiCompatibleDecisionClientProviderIT** и smoke **src/test/resources/smoke-llm-provider.ps1**; OpenRouter проверен через `.env-llm` без вывода API-ключа в консоль.
- [x] **Улучшить observability/logging:** добавлены информативные `INFO`-логи во Flink при генерации инцидента и в `soc-decision-engine` при получении инцидента, вызове LLM/mock/rule-based клиента, сохранении вердикта и выполнении Redis-блокировки. Для технической диагностики добавлены `DEBUG`-логи и конфигурируемые уровни `FLINK_LOG_LEVEL`, `SOC_LOG_LEVEL`, `SOC_ROOT_LOG_LEVEL`, `SOC_KAFKA_LOG_LEVEL`, `SOC_HIBERNATE_LOG_LEVEL`.

#### Этап 5: Визуализация (SOC Dashboard)

**Название модуля:** **soc-frontend** **(React + TypeScript/JavaScript)**

- [x] **Провести аналитику этапа 5:** зафиксирована в `ANALYTICS_STAGE_5.md`; сверены `PLAN_DEV.md`, `ARCHITECTURE.md`, `AGENTS.md`, текущие REST/WS-контракты `soc-decision-engine`, макеты `exmples-front/` и Figma-экспорт `soc-dashboard-wireframes/`.
- [x] **Поднять отдельный модуль** **soc-frontend** **на Vite + React + TypeScript.**
- [x] **Настроить базовую инфраструктуру фронта:** theme tokens из палитры `#121212/#BC13FE/#76E889/#FFEB00/#EC2E5F`, Vite proxy на `soc-decision-engine`, React Router, TanStack Query, theme-provider под темную и будущую инвертированную тему.
- [x] **Сделать русскоязычный UI и страницу Login:** полноценный `/login`, mock-auth до появления backend-auth, роли `ADMIN` и `OPERATOR`.
- [x] **Сверстать AppShell:** боковое меню Dashboard / Incidents / TPP Clients / Reports, верхняя панель, профиль пользователя, role guard.
- [x] **Интегрировать REST API:** `GET /api/dashboard/summary`, `GET /api/incidents`, `GET /api/incidents/{incidentId}`, `POST /api/incidents/{incidentId}/false-positive`, `POST /api/incidents/{incidentId}/block`, `GET /api/tpp`, `GET /api/tpp/{tppId}/status`, `POST /api/tpp/{tppId}/unblock`, `GET /api/settings/runtime`.
- [x] **Интегрировать WebSockets/STOMP:** endpoint `/ws/incidents`, подписка `/topic/incidents`, toast-уведомления и refetch списка инцидентов.
- [x] **Сверстать Dashboard по макету:** KPI-карточки, activity chart, recent incidents table, system health.
- [x] **Сверстать страницу Incidents:** таблица, поиск по `incidentId`/`tppId`, переход в карточку.
- [x] **Сверстать карточку расследования:** split-screen с техническими метриками Flink, raw JSON, AI verdict, confidence, recommended action и automated response.
- [x] **Заложить UI для ручных действий оператора:** false positive, unblock TPP, обязательное подтверждение блокировки через backend endpoint `/api/incidents/{incidentId}/block`.
- [x] **Подготовить разделы TPP Clients / Reports / Settings:** рабочие части подключены к текущим ручкам, Reports сделан отдельной страницей с агрегатами, Settings/Admin Cabinet читает read-only runtime-настройки алгоритма, TTL, decision mode, LLM provider/model и observability через backend.
- [x] **Добавить диагностику REST-запросов фронта:** `soc-decision-engine` логирует `/api/**` запросы и возвращает структурированные JSON errors, фронт показывает HTTP-причину ошибки и пишет dev-логи в browser console.
- [x] **Исправить UX/данные после ручного прогона фронта:** авто‑скрытие WS-toast через 5-10 секунд, сортировка dashboard/incidents от новых к старым, корректное обновление карточки/списков после confirm block, компактные размеры шрифтов по макету, русскоязычный AI verdict/mock verdict для mock и реального OpenAI-compatible provider, актуальный статус TPP по Redis, а не только по историческому статусу БД.
- [ ] **Покрыть фронт тестами:** unit/component tests для mappers/hooks/role guard и Playwright smoke для dashboard -> incident details -> action -> WS notification.

**Backlog после базовой реализации этапа 5:**

- [x] **Проверить frontend production build:** `npm.cmd run build`.
- [ ] **Прогнать frontend dev server вместе с реальными backend-сервисами:** проверить dashboard, список инцидентов, карточку, WS-уведомления, false-positive, confirm block, unblock.
- [x] **Добавить настоящую backend-auth:** Spring Security + stateless JWT, `/api/auth/login`, `/api/auth/me`, Bearer token на фронте, backend role checks для `/api/admin/**`.
- [x] **Добавить users admin UI:** `/api/admin/users` для просмотра и создания `OPERATOR`/`ADMIN`, frontend форма в admin cabinet, bootstrap dev-пользователей `admin/operator`.
- [ ] **Расширить runtime settings API до изменяемого режима:** изменение TTL, decision mode, LLM provider/model, thresholds, observability; часть параметров может требовать restart и должна быть явно помечена.
- [x] **Расширить фильтрацию backend:** `GET /api/incidents?status=&riskLevel=&tppId=&from=&to=&search=&sort=&direction=`, сортировка и серверная пагинация для больших данных.
- [x] **Добавить UI-фильтры и сортировку:** фильтры инцидентов по статусу, TPP, risk level, периоду; выбор сортировки `createdAt/eventTimestamp/riskLevel/status/tppId`.
- [x] **Расширить dashboard analytics:** backend endpoint `/api/dashboard/timeseries` для временных рядов и агрегатов с выбором периода `1h/24h/7d/30d`, bucket size, metric selector; UI-контролы выбора метрики и таймлайна на dashboard.
- [ ] **Расширить модель severity:** сейчас практический happy-path генерирует в основном `CRITICAL`; нужны сценарии и тестовые данные для `LOW/MEDIUM/HIGH`, `MANUAL_REVIEW`, нормальных/пороговых окон без блокировки.
- [ ] **Расширить Flink-метрики:** кроме `Unique_Account_IDs_Count` добавить `Request_Rate`, `Failed_Auth_Count`, `Unique_Endpoint_Count` и другие метрики из dashboard wireframe; зафиксировать отдельные prompt strategies/контракты для новых типов атак.
- [ ] **Сделать Reports полноценным:** период, группировка по TPP/risk/status, CSV export.
- [ ] **Покрыть frontend unit/component tests и Playwright smoke.**

