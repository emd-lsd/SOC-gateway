# Аналитика этапа 5: SOC Frontend

Документ фиксирует подготовительную аналитику для разработки фронтенда SOC Dashboard. Основание: `instruction/PLAN_DEV.md`, `instruction/ARCHITECTURE.md`, `AGENTS.md`, текущие REST/WS-контракты `soc-decision-engine`, дизайн-референсы из `exmples-front/` и Figma-экспорт `soc-dashboard-wireframes/`.

## 1. Цель этапа

Этап 5 должен дать оператору SOC рабочий интерфейс поверх уже реализованного контура:

```text
Gateway -> Kafka -> Flink -> security-incidents -> SOC Decision Engine -> PostgreSQL/Redis -> SOC Frontend
```

Фронт не участвует в детекции и принятии автоматического решения. Его задача:
- показывать состояние инцидентов и TPP;
- отображать технический контекст Flink-детекции;
- показывать AI verdict и фактическую реакцию системы;
- принимать real-time уведомления через WebSocket/STOMP;
- дать оператору и администратору разные права и разные рабочие сценарии;
- подготовить UI-слой под ручные действия, которые будут дополняться REST-ручками на следующих итерациях.

## 2. Вывод по текущим дизайн-материалам

В `exmples-front/` лежат:
- `Mockup1.png` - главный SOC Dashboard;
- `Mockup2.png` - карточка инцидента;
- `AdobeColor-My Color Theme.jpeg` - цветовая палитра.

Фактическая папка называется `exmples-front`, не `examples-front`. Это стоит либо оставить как исторический источник референсов, либо отдельной аккуратной итерацией переименовать в `examples-front`.

Палитра из проектирования:

```text
background: #121212
accent-purple: #BC13FE
success-green: #76E889
warning-yellow: #FFEB00
critical-pink: #EC2E5F
```

В `soc-dashboard-wireframes/` лежит полноценный Vite/React-проект, созданный Figma AI. По стеку это:
- React;
- Vite;
- Tailwind CSS 4;
- Radix/shadcn-like UI components;
- `lucide-react`;
- `recharts`;
- `react-router`.

Рекомендация: не переносить Figma-проект целиком как production-код. Он полезен как визуальный прототип и источник некоторых UI-компонентов, но содержит моковые данные, лишние зависимости и компоненты "на всякий случай". Рабочий фронт лучше создать заново как отдельный модуль, перенеся дизайн-токены, layout-идею, часть shadcn/Radix-компонентов и визуальную композицию.

## 3. Рекомендуемый модуль и стек

Рекомендуемый модуль:

```text
soc-frontend/
```

Причины отдельного модуля:
- фронт запускается отдельным lightweight dev-server и не увеличивает память Java-процессов;
- проще разрабатывать в IntelliJ/WebStorm с hot reload;
- backend остается независимым REST/WS API;
- позже фронт можно собрать в статические файлы и либо отдавать отдельно, либо упаковать за reverse proxy.

Рекомендуемый стек:
- TypeScript;
- React;
- Vite;
- React Router;
- Tailwind CSS;
- shadcn/Radix primitives точечно, без копирования всей библиотеки из Figma-экспорта;
- `lucide-react` для иконок;
- TanStack Query для REST-запросов, кеша, refetch и loading/error states;
- `@stomp/stompjs` для WebSocket/STOMP;
- Recharts для графиков;
- Zod для runtime-валидации внешних DTO, если не будет генерации типов из OpenAPI;
- Vitest + React Testing Library;
- Playwright для smoke/e2e после появления рабочего UI.

От MUI из Figma-экспорта лучше отказаться: в текущем дизайне он не нужен, добавляет вес и смешивает два UI-подхода.

## 4. Предлагаемая структура `soc-frontend`

```text
soc-frontend/
  package.json
  vite.config.ts
  tsconfig.json
  index.html
  src/
    main.tsx
    app/
      App.tsx
      router.tsx
      providers/
        QueryProvider.tsx
        AuthProvider.tsx
    shared/
      api/
        httpClient.ts
        queryKeys.ts
      config/
        env.ts
      ui/
        button.tsx
        badge.tsx
        table.tsx
        dialog.tsx
        tabs.tsx
        tooltip.tsx
        skeleton.tsx
      lib/
        formatDate.ts
        formatNumber.ts
        risk.ts
        cn.ts
      styles/
        globals.css
        theme.css
    entities/
      incident/
        api.ts
        model.ts
        mappers.ts
      tpp/
        api.ts
        model.ts
      user/
        model.ts
    features/
      incident-actions/
        MarkFalsePositiveButton.tsx
        ConfirmBlockButton.tsx
        UnblockTppButton.tsx
      incident-notifications/
        useIncidentSocket.ts
      auth/
        LoginPage.tsx
        RoleGuard.tsx
    widgets/
      app-shell/
        AppShell.tsx
        Sidebar.tsx
        TopBar.tsx
      incident-table/
        IncidentTable.tsx
        IncidentFilters.tsx
      incident-card/
        IncidentTechnicalPanel.tsx
        IncidentVerdictPanel.tsx
      dashboard-stats/
        DashboardStats.tsx
      activity-chart/
        ActivityChart.tsx
    pages/
      dashboard/
        DashboardPage.tsx
      incidents/
        IncidentsPage.tsx
        IncidentDetailsPage.tsx
      tpp-clients/
        TppClientsPage.tsx
      reports/
        ReportsPage.tsx
      settings/
        SettingsPage.tsx
```

Подход близок к feature-sliced structure, но без лишней догматичности. Для ВКР-прототипа это даст понятное разделение:
- `shared` - инфраструктура, UI-kit, форматирование;
- `entities` - типы и API конкретных доменных сущностей;
- `features` - пользовательские действия;
- `widgets` - крупные визуальные блоки;
- `pages` - маршруты.

## 5. Маршруты фронта

Минимальный набор маршрутов:

```text
/login
/dashboard
/incidents
/incidents/:incidentId
/tpp-clients
/reports
/settings
/profile
```

Для MVP можно сделать `/dashboard`, `/incidents`, `/incidents/:incidentId`, `/tpp-clients`, `/reports` и заглушечные `/settings`/`/profile` под ролевую модель.

Уточнение по продуктовым требованиям: страница `/login` нужна уже в этапе 5. На первом шаге она может работать через mock-auth/dev-auth, пока backend-auth не реализован, но визуально и архитектурно это должна быть полноценная страница входа, а не временный переключатель на dashboard.

Сайдбар из макета логично сохранить:
- Dashboard;
- Incidents;
- TPP Clients;
- Reports.

Для администратора добавить Settings/User Management, но можно скрыть до появления backend-ручек.

## 6. Ролевая модель во фронте

В PostgreSQL уже заложены `roles` и `users`, но полноценной auth-системы на backend пока нет. Поэтому фронт должен быть спроектирован так, чтобы не переписывать его при появлении JWT/session-auth.

Рекомендуемая модель:

```ts
type UserRole = "ADMIN" | "OPERATOR";

type CurrentUser = {
  id: string;
  username: string;
  role: UserRole;
};
```

На первом MVP:
- сделать полноценную страницу `/login`;
- временно авторизовывать через dev/mock credentials до появления backend-auth;
- роль можно выбирать только в dev-режиме или получать из mock user;
- хранить роль в `localStorage`;
- все реальные security-гарантии пока не заявлять как production-защиту.

Права:

```text
OPERATOR:
- смотреть dashboard;
- смотреть список инцидентов;
- открывать карточку инцидента;
- отмечать false positive;
- подтверждать блокировку инцидента;
- снимать блокировку TPP, если это разрешено бизнес-правилами текущего workflow;
- смотреть TPP status.

ADMIN:
- все права OPERATOR;
- видеть Settings/Admin Cabinet;
- управлять runtime-настройками алгоритма и системы;
- настраивать thresholds/window/history для Flink-детекции, если backend даст runtime API;
- настраивать decision thresholds, TTL блокировки, human approval mode, LLM provider/model/mode;
- управлять пользователями/ролями после появления backend endpoints;
- видеть расширенный audit/reporting.
```

Важно: фронтовой RoleGuard нужен для UX, но не заменяет backend authorization. На backend позже понадобится реальная проверка роли.

Операторское подтверждение блокировки не ломает архитектуру. В модели уже есть `automated_responses` и status `PROPOSED`, а в `PLAN_DEV.md` уже был backlog endpoint `/api/incidents/{incidentId}/block`. Нужно лишь явно довести backend workflow:
- режим `require-human-approval-for-block=true` создает `AutomatedResponse` со статусом `PROPOSED`;
- оператор на фронте нажимает "Подтвердить блокировку";
- backend выполняет Redis block, переводит response в `EXECUTED`, incident в `BLOCKED`, пишет audit;
- frontend обновляет карточку по REST/WS.

## 7. Текущие backend-контракты

SOC Decision Engine сейчас слушает `http://localhost:8081`.

### REST

Список инцидентов:

```http
GET /api/incidents?page=0&size=20
```

Ответ: стандартный Spring `Page<IncidentResponse>`.

Текущий `IncidentResponse`:

```json
{
  "incidentId": "47b914e5-accb-36f5-a24e-173a4807ff59",
  "tppId": "client_B",
  "status": "BLOCKED",
  "eventTimestamp": "2026-05-06T10:30:32.598692Z",
  "trippedMetric": "Unique_Account_IDs_Count",
  "currentWindowValue": 89.0,
  "robustZScore": 51.26
}
```

Карточка инцидента:

```http
GET /api/incidents/{incidentId}
```

Отметить false positive:

```http
POST /api/incidents/{incidentId}/false-positive?comment=...
```

Статус TPP:

```http
GET /api/tpp/{tppId}/status
```

Ответ:

```json
{
  "tppId": "client_A",
  "status": "BLOCKED"
}
```

Снять блокировку:

```http
POST /api/tpp/{tppId}/unblock
```

### WebSocket/STOMP

Endpoint:

```text
ws://localhost:8081/ws/incidents
```

Broker topic:

```text
/topic/incidents
```

Текущий payload:

```json
{
  "type": "INCIDENT_EXECUTED",
  "incident_id": "47b914e5-accb-36f5-a24e-173a4807ff59",
  "tpp_id": "client_B",
  "risk_level": "CRITICAL",
  "recommended_action": "IMMEDIATE_BLOCK",
  "created_at": "2026-05-06T10:30:42.292995Z"
}
```

Замечание: REST DTO сейчас camelCase, а WebSocket payload snake_case, потому что WS собирается через `Map`. Фронт должен нормализовать это в `entities/incident/mappers.ts`, либо backend позже стоит привести к единому DTO-стилю.

## 8. Что уже можно подключить к фронту

Уже можно сделать работающий MVP:
- список инцидентов из `GET /api/incidents`;
- страницу деталей инцидента из `GET /api/incidents/{incidentId}`;
- действие `false-positive`;
- проверку статуса TPP;
- снятие блокировки TPP;
- WebSocket toast/notification о новом обработанном инциденте;
- refetch списка инцидентов при WS-событии.

Но текущий backend DTO недостаточно богат для красивой карточки из `Mockup2.png`. В карточке нужны AI verdict, reasoning, confidence, action, baseline/MAD/window, recent endpoints, raw incident JSON, automated response, expires_at. Эти данные в БД уже есть, но текущий `IncidentResponse` их не отдает.

Подтверждение блокировки оператором сейчас требует backend-доработки `POST /api/incidents/{incidentId}/block`. Это не меняет фронтовую концепцию, но влияет на порядок разработки: перед полноценной кнопкой "Подтвердить блокировку" нужно реализовать backend endpoint и DTO ответа.

## 9. Backend gaps для полноценного UI

Для удобной реализации этапа 5 желательно добавить в `soc-decision-engine` следующие ручки/DTO.

### Инциденты

Расширить `GET /api/incidents/{incidentId}` до `IncidentDetailsResponse`:

```json
{
  "incident": {
    "incidentId": "...",
    "tppId": "client_A",
    "status": "BLOCKED",
    "eventTimestamp": "...",
    "windowStart": "...",
    "windowEnd": "...",
    "trippedMetric": "Unique_Account_IDs_Count",
    "baselineMedian": 13.0,
    "baselineMad": 1.0,
    "currentWindowValue": 89.0,
    "robustZScore": 51.26,
    "threshold": 3.5,
    "algorithm": "ROBUST_Z_SCORE_MEDIAN_MAD",
    "historyWindowsCount": 12,
    "recentEndpointsAccessed": [],
    "rawIncident": {}
  },
  "verdict": {
    "riskLevel": "CRITICAL",
    "confidenceScore": 0.95,
    "attackType": "BOLA",
    "recommendedAction": "IMMEDIATE_BLOCK",
    "reasoningSummary": "...",
    "provider": "openai-compatible",
    "model": "..."
  },
  "response": {
    "actionTaken": "IMMEDIATE_BLOCK",
    "status": "EXECUTED",
    "redisKey": "block:tpp:client_A",
    "blockTtlSec": 180,
    "expiresAt": "..."
  }
}
```

Добавить фильтры списка:

```http
GET /api/incidents?status=BLOCKED&riskLevel=CRITICAL&tppId=client_A&page=0&size=20&sort=createdAt,desc
```

Добавить ручное подтверждение блокировки:

```http
POST /api/incidents/{incidentId}/block
```

В текущем плане эта ручка уже отмечена как незавершенная.

Ожидаемая логика endpoint:
- доступен оператору и администратору;
- если response `PROPOSED`, выполняет предложенное действие;
- если response еще не создан, может создать manual response `IMMEDIATE_BLOCK` по решению оператора;
- пишет Redis key `block:tpp:{tppId}`;
- обновляет `automated_responses.status = EXECUTED`;
- обновляет `incidents.status = BLOCKED`;
- пишет `soc_audit_logs` с actor/current user.

Также нужен endpoint для получения текущих proposed responses:

```http
GET /api/incidents?status=RESPONSE_PROPOSED
```

### Dashboard summary

Для верхних карточек и графиков лучше не считать все на фронте из страницы инцидентов. Нужны агрегаты:

```http
GET /api/dashboard/summary?range=24h
GET /api/dashboard/activity?range=24h&metric=Unique_Account_IDs_Count
```

Минимальный summary:

```json
{
  "activeIncidents": 3,
  "criticalIncidents": 1,
  "blockedTpp": 3,
  "falsePositiveCount": 0,
  "lastIncidentAt": "...",
  "systemStatus": "OPERATIONAL"
}
```

### TPP clients

Нужен список TPP:

```http
GET /api/tpp?page=0&size=20&status=BLOCKED
```

Поля:

```json
{
  "clientId": "client_A",
  "orgName": "client_A",
  "status": "BLOCKED",
  "lastIncidentAt": "...",
  "activeBlockExpiresAt": "...",
  "incidentCount": 4
}
```

### Audit и Reports

Для Reports и карточки расследования нужны:

```http
GET /api/audit?incidentId=...
GET /api/reports/incidents?from=...&to=...
```

В MVP Reports можно оставить read-only заглушкой с пояснением через пустые состояния без in-app текста про техническую незавершенность.

### Auth

Нужны будущие endpoints:

```http
POST /api/auth/login
GET /api/auth/me
POST /api/auth/logout
```

Так как login нужен в этапе 5, рекомендуемый порядок:
- сначала реализовать frontend login page с mock-auth, чтобы не блокировать верстку и интеграцию;
- затем добавить backend-auth в `soc-decision-engine`;
- после этого заменить mock-auth provider на реальный API provider без переписывания страниц.

Минимальный backend-auth для ВКР:

```http
POST /api/auth/login
GET /api/auth/me
POST /api/auth/logout
```

MVP может быть session-based или JWT-based. Для локального прототипа проще JWT/access token в памяти приложения фронта плюс refresh через повторный login, но в тексте ВКР нужно указать, что это демонстрационная схема и production-hardening не входит в текущую цель.

### CORS/proxy

REST endpoints сейчас не имеют явной CORS-конфигурации. Для локальной разработки лучше сделать Vite proxy:

```ts
server: {
  proxy: {
    "/api": "http://localhost:8081"
  }
}
```

Для WebSocket:

```ts
VITE_SOC_WS_URL=ws://localhost:8081/ws/incidents
```

Если фронт будет открываться с `localhost:5173`, а REST дергаться напрямую на `localhost:8081`, потребуется CORS на backend.

## 10. UI-концепция

Фронт должен быть не landing page, а рабочий SOC-инструмент. Первый экран - `/login`, после успешного входа - dashboard.

Язык интерфейса: полностью русский. Технические термины можно оставлять в общепринятом виде только там, где они являются именами сущностей или метрик: TPP, BOLA, Robust Z-Score, Redis, Kafka, Flink.

Дизайн-направление:
- темная рабочая панель;
- плотная таблица инцидентов;
- акцентный фиолетовый только для активной навигации/primary action;
- красный/розовый только для critical/blocking;
- желтый для warning/manual review;
- зеленый для operational/resolved;
- карточки с радиусом не больше 8px;
- без декоративных градиентных фонов и лишних hero-блоков;
- стабильные размеры таблиц, графиков, кнопок и KPI-карточек.

Темная тема является основной. При этом стоит сразу заложить theme-provider и CSS variables, чтобы позже включить инвертированную/светлую тему без переписывания компонентов. На этапе 5 можно реализовать скрытый или admin/settings-переключатель темы, но весь UI должен быть спроектирован через semantic tokens:

```text
--color-bg
--color-surface
--color-surface-raised
--color-border
--color-text-primary
--color-text-muted
--color-accent
--color-critical
--color-warning
--color-success
```

Это не усложняет архитектуру, если сделать сразу. Сложность появится только если жестко прошить hex-цвета во всех компонентах.

Главная страница:
- sidebar;
- system health;
- KPI: active incidents, blocked TPP, critical incidents, last decision latency или system status;
- activity chart по инцидентам/уникальным account ids;
- recent incidents table;
- toast/notification при WS-событии.

Страница инцидентов:
- таблица с фильтрами по status/risk/tpp/date;
- поиск по `incidentId`/`tppId`;
- быстрые бейджи риска и статуса;
- переход в карточку.

Карточка инцидента:
- split layout;
- слева technical data: JSON/raw metrics, robust z-score, baseline median/MAD, window, recent endpoints;
- справа AI verdict: risk, confidence, reasoning summary, recommended action, provider/model;
- блок response: executed/proposed, TTL, expires_at, Redis key;
- actions: confirm block, mark false positive, unblock TPP.

TPP Clients:
- список партнеров;
- status ACTIVE/BLOCKED/MONITORING;
- количество инцидентов;
- текущая блокировка и TTL;
- действие unblock.

Reports:
- на MVP: агрегированная таблица/простые графики из будущих endpoints;
- без сложной BI-логики на первом этапе.

Settings:
- только ADMIN;
- runtime-настройки системы;
- параметры decision engine: режим `mock-llm`/`rule-based`/`llm`, provider, model, confidence threshold, block TTL, human approval mode;
- параметры аналитики: threshold Robust Z-Score, window size/slide, min history windows, min absolute increase, state TTL;
- параметры observability: уровни логирования;
- пользователи и роли;
- пока backend runtime settings API нет, раздел проектируется сразу, а часть контролов работает как read-only/config preview.

## 11. Frontend data model

Базовые типы:

```ts
export type IncidentStatus =
  | "RECEIVED"
  | "VERDICT_READY"
  | "RESPONSE_PROPOSED"
  | "BLOCKED"
  | "LLM_FAILED"
  | "FALSE_POSITIVE";

export type RiskLevel = "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";
export type RecommendedAction = "NO_ACTION" | "MANUAL_REVIEW" | "IMMEDIATE_BLOCK";
export type TppStatus = "ACTIVE" | "BLOCKED" | "MONITORING";

export type IncidentListItem = {
  incidentId: string;
  tppId: string;
  status: IncidentStatus;
  eventTimestamp: string;
  trippedMetric: string;
  currentWindowValue: number | null;
  robustZScore: number | null;
};

export type IncidentNotification = {
  type: string;
  incidentId: string;
  tppId: string;
  riskLevel: RiskLevel;
  recommendedAction: RecommendedAction;
  createdAt: string;
};
```

Для WebSocket нужен mapper из snake_case:

```ts
incident_id -> incidentId
tpp_id -> tppId
risk_level -> riskLevel
recommended_action -> recommendedAction
created_at -> createdAt
```

## 12. Интеграция real-time

Рекомендуемый сценарий:
1. При загрузке dashboard фронт делает `GET /api/incidents?page=0&size=20`.
2. Поднимает STOMP-подключение к `/ws/incidents`.
3. Подписывается на `/topic/incidents`.
4. При событии:
   - показывает toast;
   - инвалидирует TanStack Query key `["incidents"]`;
   - если открыта карточка этого инцидента, инвалидирует `["incident", incidentId]`.

Важно: текущий backend публикует событие после processing, а не в момент RECEIVED. Для UI это нормально: оператор видит уже обработанный инцидент с verdict/response.

## 13. План разработки этапа 5

### Итерация 5.1 - Аналитика и scaffolding

- [x] Проанализировать макеты и текущие backend contracts.
- [ ] Создать `soc-frontend` на Vite + React + TypeScript.
- [ ] Подключить Tailwind, theme tokens, lucide icons.
- [ ] Настроить Vite proxy на `http://localhost:8081`.
- [ ] Сделать базовый AppShell с sidebar.

### Итерация 5.2 - API client и типы

- [ ] Описать `IncidentListItem`, `IncidentDetails`, `TppStatus`, `IncidentNotification`.
- [ ] Реализовать `httpClient`, `incidentApi`, `tppApi`.
- [ ] Подключить TanStack Query.
- [ ] Сделать `/login`, mock-auth provider, хранение пользователя и RoleGuard.

### Итерация 5.3 - Dashboard

- [ ] Реализовать dashboard layout по `Mockup1.png`.
- [ ] Подключить список recent incidents к `GET /api/incidents`.
- [ ] Добавить temporary client-side summary до появления `/api/dashboard/summary`.
- [ ] Подключить chart с fallback/mock data и пометить backend gap.

### Итерация 5.4 - Incidents

- [ ] Сделать `/incidents` с таблицей, фильтрами и поиском.
- [ ] Сделать `/incidents/:incidentId`.
- [ ] Подключить `false-positive`.
- [ ] Подготовить UI под `confirm block`; полноценно подключить после backend endpoint `POST /api/incidents/{incidentId}/block`.

### Итерация 5.5 - WebSocket

- [ ] Подключить `@stomp/stompjs`.
- [ ] Реализовать `useIncidentSocket`.
- [ ] Добавить toast и invalidation queries.
- [ ] Проверить на полном контуре с traffic generator.

### Итерация 5.6 - TPP Clients / Reports / Settings

- [ ] Реализовать TPP Clients на текущих `status/unblock` endpoints и будущем `GET /api/tpp`.
- [ ] Добавить Reports как read-only раздел с агрегатами инцидентов, фильтрами периода и будущим экспортом CSV.
- [ ] Добавить Settings/Profile с role guard под ADMIN и read-only/runtime-ready настройками системы.

### Итерация 5.7 - Тестирование

- [ ] Unit/component tests для mappers, API hooks, role guard.
- [ ] Playwright smoke: dashboard loads, incident opens, false positive action, WS notification.
- [ ] Ручной smoke с локальным SOC Decision Engine.

## 14. Тестирование и smoke фронта

Локальный dev flow после реализации:

```powershell
docker compose up -d
.\mvnw.cmd -f .\soc-decision-engine\pom.xml spring-boot:run
cd soc-frontend
npm install
npm run dev
```

Ожидаемые проверки:
- открыть `http://localhost:5173`;
- увидеть dashboard без моков в таблице инцидентов, если в БД есть данные;
- открыть `/incidents`;
- открыть `/incidents/{incidentId}`;
- нажать false positive на тестовом инциденте;
- вручную/генератором создать новый инцидент и увидеть WS notification;
- проверить, что после автоматической блокировки TPP отображается `BLOCKED`.

Для слабого компьютера frontend dev-server обычно легче, чем дополнительный Java-модуль. Основную нагрузку будут давать Docker/Kafka/Flink/SOC, а не React dev-server.

## 15. Вопросы к уточнению

Уточнения получены:

1. Язык интерфейса - полностью русский.
2. Основная тема - темная; поддержку инвертированной/светлой темы заложить через theme-provider и CSS variables.
3. `OPERATOR` должен иметь возможность подтверждать блокировку.
4. `ADMIN` должен иметь кабинет с максимальным набором runtime-настроек: алгоритм, thresholds, TTL, режимы decision engine, LLM provider/model, пользователи/роли, observability. То, что нельзя менять runtime на текущем backend, показывать как read-only до появления API.
5. Страница login необходима.
6. Reports сделать отдельной страницей сразу; на первом этапе достаточно агрегатов/таблиц/фильтров и плана под CSV-экспорт.
7. `exmples-front` не переименовывать.

Открытые вопросы остаются только техническими:
- выбираем JWT или session-cookie для backend-auth;
- какие именно настройки backend реально сможет менять runtime, а какие потребуют restart;
- нужен ли немедленный CSV export в Reports или достаточно UI-заготовки.

## 16. Решения на текущий момент

- Фронт делать отдельным модулем `soc-frontend`.
- Основной стек: React + TypeScript + Vite + Tailwind + shadcn/Radix + lucide + TanStack Query + STOMP.
- Figma-экспорт использовать как дизайн-референс, не как финальную кодовую базу.
- MVP подключать к существующим REST/WS ручкам `soc-decision-engine`.
- Для недостающих данных карточки инцидента запланировать расширение backend DTO.
- Ролевую модель и login заложить на фронте сразу; реальную backend-auth добавить отдельной backend-итерацией.
- Операторское подтверждение блокировки считать обязательным workflow; backend endpoint `/api/incidents/{incidentId}/block` нужен до финальной интеграции кнопки.
- Админ-кабинет проектировать под runtime settings, даже если часть настроек на первом шаге будет read-only.
- Папку `exmples-front` не переименовывать.

## 17. Итог базовой реализации

После аналитики создан модуль `soc-frontend`:
- Vite + React + TypeScript;
- русский интерфейс;
- mock-login с ролями `OPERATOR` и `ADMIN`;
- theme-provider с темной и инвертированной темой через CSS variables;
- REST client и TanStack Query;
- STOMP client для `/ws/incidents` и `/topic/incidents`;
- страницы `/dashboard`, `/incidents`, `/incidents/:incidentId`, `/tpp-clients`, `/reports`, `/settings`;
- операторские действия: false positive, confirm block, unblock TPP.

Для поддержки фронта расширен `soc-decision-engine`:
- `GET /api/dashboard/summary`;
- `GET /api/incidents/{incidentId}` теперь возвращает расширенную карточку с incident/verdict/response;
- `POST /api/incidents/{incidentId}/block`;
- `GET /api/tpp`.

После ручной проверки полного контура с фронтом дополнительно исправлено:
- WebSocket toast скрывается автоматически примерно через 7 секунд.
- Списки инцидентов сортируются от новых к старым.
- Dashboard использует последние инциденты и человекочитаемый заголовок графика `Динамика инцидентов безопасности`.
- Карточка инцидента и TPP clients учитывают актуальную Redis-блокировку, а не только исторический статус БД.
- Mock verdict и prompt для реального OpenAI-compatible provider требуют русскоязычные `reasoning_text`, `reasoning_summary`, `operator_note`.
- Визуальные размеры карточек/панелей/таблиц уменьшены до более компактного SOC-интерфейса.

Проверка: backend-тесты `soc-decision-engine` проходят, frontend production build проверен командой `npm.cmd run build`.

## 18. Актуальный backlog до полной реализации этапа 5

Этот список фиксирует, что осталось сделать именно для доведения SOC Dashboard до полноценного рабочего инструмента поверх текущего backend.

### 18.1 Incidents: фильтрация, сортировка, пагинация

Текущее состояние:
- `GET /api/incidents` возвращает страницу инцидентов;
- базовый frontend-поиск работает локально по `incidentId` и `tppId`;
- сортировка по умолчанию: новые сверху.

Что нужно добавить:
- backend query params: `status`, `riskLevel`, `tppId`, `from`, `to`, `sort`, `direction`;
- серверную фильтрацию по связанному `ai_verdicts.risk_level`;
- UI-фильтры: статус, TPP, risk level, период;
- UI-сортировку: created time, event time, risk level, status, TPP;
- сохранение выбранных фильтров в URL query params, чтобы страницу можно было обновить/передать ссылкой;
- тесты backend repository/controller на корректную фильтрацию и сортировку;
- frontend unit tests для формирования query params и состояния фильтров.


### 18.2 Dashboard analytics: метрики и таймлайны

Текущее состояние:
- dashboard показывает KPI и график по последним инцидентам;
- график не является полноценной time-series агрегацией, он строится по recent incidents.

Что нужно добавить:
- backend endpoint, например `GET /api/dashboard/timeseries?metric=&period=&bucket=`;
- периоды: `1h`, `24h`, `7d`, `30d`;
- bucket aggregation: минуты/часы/дни в зависимости от периода;
- metric selector на UI:
  - `incidents_count`;
  - `critical_incidents_count`;
  - `blocked_tpp_count`;
  - в будущем технические Flink-метрики;
- корректные пустые bucket значения, чтобы график не прыгал при отсутствии событий;
- тесты агрегации на границах времени и разных time zones.

Название блока на dashboard должно оставаться человекочитаемым и не привязываться к одной технической метрике. Текущий вариант: `Динамика инцидентов безопасности`.

### 18.3 Severity и не критические сценарии

Текущее состояние:
- основной ручной happy-path чаще приводит к `CRITICAL` и блокировке;
- mock/rule-based логика умеет возвращать некритичный результат при слабом сигнале, но в генераторе и демонстрационном workflow почти нет таких сценариев.

Что нужно добавить:
- тестовые сценарии `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`;
- сценарии `MANUAL_REVIEW` без автоматической блокировки;
- генератор traffic profiles для слабых/средних аномалий;
- визуальное отображение warning/non-critical incidents на dashboard и в списке;
- документы с объяснением, почему конкретный robust z-score или прирост приводит к конкретному уровню риска.

Важно: это частично frontend/backlog, но в основном требует развития decisioning rules, тестовых данных и Flink/generator сценариев.

### 18.4 Расширение Flink-метрик

Текущее состояние:
- Flink публикует BOLA-инциденты по `Unique_Account_IDs_Count`;
- prompt strategies заложены под расширение, но активная метрика одна.

Планируемые метрики из dashboard/wireframe и будущего SOC:
- `Request_Rate` - всплеск общего числа запросов;
- `Failed_Auth_Count` - рост ошибок авторизации/аутентификации;
- `Unique_Endpoint_Count` - необычно широкий набор endpoint за окно;
- дополнительные BFLA/abuse метрики после появления richer gateway/core events.

Что потребуется:
- расширить `RawApiLogDto`, если для метрики нужны дополнительные поля;
- добавить новые Flink aggregation/process functions или обобщить текущий metric engine;
- расширить `SecurityIncidentEvent.tripped_metric`;
- добавить prompt strategies или routing для новых metric/attack type;
- добавить frontend labels, filters и chart metric selector;
- добавить unit/smoke tests на каждую новую метрику.

### 18.5 Reports

Текущее состояние:
- Reports страница показывает базовые агрегаты.

Что нужно добавить:
- период отчета;
- группировки по TPP, risk level, status, attack type;
- CSV export;
- отдельный backend endpoint для report data;
- audit-friendly формат для демонстрации ВКР.

### 18.6 Auth, roles и настройки

Текущее состояние:
- frontend использует mock-auth;
- admin settings читает read-only runtime config.

Что нужно добавить:
- backend auth endpoints: login/me/logout;
- JWT или session-cookie;
- backend role checks для operator/admin actions;
- изменяемый runtime settings API с audit trail;
- явная пометка настроек, которые применяются сразу, и настроек, требующих restart.

### 18.7 Testing backlog

Backend:
- controller tests для incident filters/sorting;
- dashboard time-series tests;
- settings update tests после появления mutable API;
- smoke для non-critical scenario.

Frontend:
- unit tests для API query builders/filter state;
- component tests для incident filters, metric selector, time range selector;
- Playwright smoke: login -> dashboard -> filters -> incident details -> action -> websocket notification.

## 19. Реализация backlog 18.1 и 18.2

Выполнено:
- `GET /api/incidents` получил серверные параметры `status`, `riskLevel`, `tppId`, `from`, `to`, `search`, `sort`, `direction`, сохранив пагинацию `page/size`.
- Сортировка поддерживает `createdAt`, `eventTimestamp`, `status`, `tppId`, `riskLevel`.
- В list DTO инцидента добавлены `riskLevel` и `createdAt`, чтобы фронт мог показывать риск и корректно сортировать/объяснять данные.
- Добавлен `GET /api/dashboard/timeseries?metric=&period=&bucket=`. Базовые метрики: `incidents_count`, `critical_incidents_count`, `blocked_tpp_count`. Периоды: `1h`, `24h`, `7d`, `30d`.
- Dashboard UI получил выбор метрики и периода. График больше не строится из последних строк таблицы, а читает отдельный time-series endpoint.
- Страница Incidents получила UI-фильтры по статусу, риску, TPP, периоду, поиску и выбор сортировки.
- Заголовок верхней панели заменен на `Мониторинг Open Banking API`; график называется `Динамика инцидентов безопасности`.

Проверка:
- `soc-decision-engine`: добавлены unit-тесты `IncidentControllerTest` и `DashboardControllerTest`.
- `.\mvnw.cmd -f .\soc-decision-engine\pom.xml test` проходит: 15 tests, failures 0.
- `npm.cmd run build` для `soc-frontend` проходит; остается только стандартный Vite warning о размере чанка.

Что остается после 18.1/18.2:
- TPP filters по текущей Redis-блокировке и поиску client id.
- Более богатые dashboard metrics после расширения Flink/raw events: `Request_Rate`, `Failed_Auth_Count`, `Unique_Endpoint_Count`.
- Playwright smoke для ручного SOC workflow и frontend unit/component tests.

## 20. Аналитика реализации backlog 18.6: Auth, roles и настройки

### 20.1 Цель

Заменить frontend mock-auth на настоящую backend-аутентификацию в `soc-decision-engine`, чтобы REST API фронта и действия оператора/админа были защищены backend-слоем, а не только React role guard.

Граница задачи:
- защищаем SOC API в `soc-decision-engine`;
- gateway для TPP-трафика пока остается отдельным контуром и продолжает использовать `X-TPP-ID`;
- WebSocket `/ws/incidents` на этапе прототипа оставляем доступным для handshake, но REST API требует JWT. Полноценная STOMP-auth может быть отдельной доработкой.

### 20.2 Выбранный механизм

Используем стандартный Spring Security:
- `spring-boot-starter-security`;
- stateless JWT Bearer token;
- HMAC SHA-256 подпись на секрете `SOC_AUTH_JWT_SECRET`;
- роли мапятся в authorities `ROLE_ADMIN` и `ROLE_OPERATOR`.

Почему JWT, а не server session:
- Vite dev server и Spring backend работают на разных портах, session-cookie/CSRF усложнят локальный запуск;
- Bearer token проще прокидывать из `httpClient`;
- stateless-модель хорошо ложится на будущий SPA/REST контур.

### 20.3 Пользователи и первые учетные записи

В БД уже есть таблицы `roles` и `users`. Для практического локального запуска нужны первые пользователи.

Решение:
- добавить startup bootstrap service;
- если в `users` нет `admin` или `operator`, создать их с BCrypt password hash;
- значения настраиваются через env/application.yaml:
  - `SOC_AUTH_BOOTSTRAP_ENABLED=true`;
  - `SOC_AUTH_ADMIN_USERNAME`;
  - `SOC_AUTH_ADMIN_PASSWORD`;
  - `SOC_AUTH_OPERATOR_USERNAME`;
  - `SOC_AUTH_OPERATOR_PASSWORD`.

Default dev-учетки допустимы только для локального прототипа и должны быть явно описаны в README.

Дополнительно добавляется роль `OPERATOR`; историческая роль `SOC_ANALYST` может остаться в БД, но frontend и backend guard используют `OPERATOR`.

### 20.4 Backend API

Новые endpoints:
- `POST /api/auth/login` - принимает username/password, возвращает token и current user;
- `GET /api/auth/me` - возвращает текущего пользователя по Bearer token;
- `GET /api/admin/users` - список пользователей, только `ADMIN`;
- `POST /api/admin/users` - создание пользователя админом, только `ADMIN`.

Защита:
- public: `/api/auth/login`, WebSocket handshake `/ws/**`;
- authenticated: `/api/dashboard/**`, `/api/incidents/**`, `/api/tpp/**`, `/api/settings/runtime`;
- admin-only: `/api/admin/**`;
- operator/admin actions пока допускаются для обоих authenticated roles, но admin endpoints только для `ADMIN`.

### 20.5 Frontend

Изменения:
- `AuthProvider` перестает писать mock user; хранит JWT и current user в `localStorage`;
- при старте вызывает `/api/auth/me`, если token есть;
- `LoginPage` получает password field и вызывает backend login;
- `httpClient` добавляет `Authorization: Bearer <token>`;
- при `401/403` можно очищать local auth state и отправлять пользователя на `/login`;
- `SettingsPage` получает блок просмотра пользователей и форму добавления оператора/админа.

### 20.6 Тестирование

Backend:
- unit-тест JWT issue/parse;
- controller/service tests на login success/fail;
- user creation validation;
- context test со Spring Security.

Frontend:
- `npm.cmd run build`;
- ручной smoke: открыть `/login`, войти admin, увидеть settings/users, создать оператора, выйти, войти оператором, убедиться что `/settings` недоступен.

### 20.7 Риски

- Если включить защиту `/ws/**` без STOMP token propagation, уведомления могут перестать подключаться. Поэтому websocket handshake пока public.
- Default dev passwords нельзя описывать как production-ready механизм.
- Runtime settings mutation лучше делать отдельным подэтапом после auth, чтобы не смешивать учетные записи и изменение критичных параметров decisioning.

### 20.8 Реализация

Выполнено:
- добавлен `spring-boot-starter-security`;
- добавлена миграция `V2__auth_operator_role.sql` с ролью `OPERATOR`;
- добавлены JPA-сущности `RoleEntity`, `UserEntity` и репозитории;
- добавлен startup bootstrap пользователей `admin/admin123` и `operator/operator123` с настройкой через `SOC_AUTH_*`;
- добавлены `JwtService`, `AuthService`, `SecurityConfig`, `JwtAuthenticationFilter`;
- добавлены endpoints `POST /api/auth/login`, `GET /api/auth/me`, `GET /api/admin/users`, `POST /api/admin/users`;
- frontend `AuthProvider` переведен с mock-auth на backend login + Bearer JWT;
- `httpClient` автоматически добавляет `Authorization`;
- страница `/settings` показывает пользователей SOC и форму создания нового `OPERATOR`/`ADMIN`.

Проверка:
- `.\mvnw.cmd -f .\soc-decision-engine\pom.xml test` проходит: 19 tests, failures 0;
- добавлены unit-тесты `JwtServiceTest` и `AuthServiceTest`;
- `npm.cmd run build` проходит; остается стандартный Vite warning о размере чанка.

Осталось после базовой auth-реализации:
- frontend auto-logout/redirect при `401/403`;
- смена пароля, отключение/удаление пользователей;
- audit log для admin user-management действий;
- защита STOMP/WebSocket на уровне CONNECT headers;
- mutable runtime settings API с проверкой роли `ADMIN`.
