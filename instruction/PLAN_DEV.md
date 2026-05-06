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
- [ ] **Добавить ручные endpoints:** **/api/incidents/{id}/block**, **/api/tpp/{tppId}/unblock**, **/api/tpp/{tppId}/status**. Реализованы `/api/tpp/{tppId}/unblock` и `/api/tpp/{tppId}/status`; ручное подтверждение block будет уточняться вместе с фронтом и ролевой моделью.
- [x] **Настроить WebSockets** **(**/ws/incidents**), чтобы при появлении нового инцидента фронтенд мгновенно получал уведомление без перезагрузки страницы.**

* **Тестирование и smoke:**

- [x] **Покрыть unit-тестами rule-based decision, validation structured output, Redis key/TTL, idempotency.**
- [x] **Подготовить smoke-скрипт** **src/test/resources/smoke-soc-decision-engine.ps1**.
- [x] **Подтвердить полный контур:** **traffic-generator/gateway traffic -> gateway -> raw-api-logs -> Flink -> security-incidents -> soc-decision-engine -> Redis -> gateway 403**. Проверено скриптом **src/test/resources/smoke-full-contour.ps1** на контролируемых HTTP-запросах через gateway.
- [x] **Проверить реальный OpenAI-compatible provider:** добавлен opt-in тест **OpenAiCompatibleDecisionClientProviderIT** и smoke **src/test/resources/smoke-llm-provider.ps1**; OpenRouter проверен через `.env-llm` без вывода API-ключа в консоль.
- [x] **Улучшить observability/logging:** добавлены информативные `INFO`-логи во Flink при генерации инцидента и в `soc-decision-engine` при получении инцидента, вызове LLM/mock/rule-based клиента, сохранении вердикта и выполнении Redis-блокировки. Для технической диагностики добавлены `DEBUG`-логи и конфигурируемые уровни `FLINK_LOG_LEVEL`, `SOC_LOG_LEVEL`, `SOC_ROOT_LOG_LEVEL`, `SOC_KAFKA_LOG_LEVEL`, `SOC_HIBERNATE_LOG_LEVEL`.

#### Этап 5: Визуализация (SOC Dashboard)

**Название модуля:** **soc-frontend** **(React + TypeScript/JavaScript)**

- [ ] **Поднять базовый React-проект (Vite / Create React App).**
- [ ] **Сверстать главный дашборд и боковое меню (в темной теме по макетам).**
- [ ] **Интегрировать REST API: загрузка истории инцидентов при открытии страницы.**
- [ ] **Интегрировать WebSockets: динамическое добавление новых красных/желтых плашек алертов.**
- [ ] **Сверстать карточку расследования (Split-Screen) с отображением сырых метрик и текста от AI.**
- [ ] **Реализовать кнопки действий (API-вызовы на разблокировку или подтверждение** **False Positive**).

