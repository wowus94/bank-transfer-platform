# Bank Transfer Platform

Учебная микросервисная платформа банковских переводов на Kotlin / Spring Boot 4.
Два независимых сервиса (счета и переводы), у каждого своя база данных, и API-шлюз,
который принимает внешние запросы и маршрутизирует их в нужный сервис.

## Архитектура

```
                          ┌──────────────────────────────┐
     client  ───────────▶ │  api-gateway  :8080          │
                          │  Spring Cloud Gateway 5.1    │
                          │  WebFlux / Reactor Netty     │
                          └───────┬──────────────┬───────┘
                                  │              │
                    /api/accounts/**        /api/transfers/**
                                  │              │
                    ┌─────────────▼────┐  ┌──────▼────────────┐
                    │ account-service  │  │ transfer-service  │
                    │      :8081       │  │      :8082        │
                    └────────┬─────────┘  └────────┬──────────┘
                             │                     │
                        account_db            transfer_db
                             └─────────┬───────────┘
                               PostgreSQL 17  :5432
```

Принципы:

* **Database per Service** — сервисы не делят таблицы, связи только по идентификаторам.
* **Схема БД только через Flyway** — `spring.jpa.hibernate.ddl-auto: validate`,
  ручных правок схемы нет.
* **Шлюз без бизнес-логики** — реактивный стек, без БД, только маршрутизация.

## Модули

| Модуль | Порт | Назначение | База данных |
|---|---|---|---|
| `api-gateway` | 8080 | Точка входа, маршрутизация | — |
| `account-service` | 8081 | Управление счетами | `account_db` |
| `transfer-service` | 8082 | Переводы между счетами | `transfer_db` |

## Стек

| Компонент | Версия |
|---|---|
| Kotlin | 2.4.21 |
| Java (toolchain) | 21 |
| Spring Boot | 4.2.0 |
| Spring Cloud BOM | 2026.0.0 |
| Spring Cloud Gateway | 5.1.0 |
| Gradle (wrapper) | 9.9.3 |
| PostgreSQL | 17 (alpine) |
| Flyway | версия из Spring Boot BOM |

Особенности Spring Boot 4, учтённые в проекте:

* стартеры MVC/WebFlux называются `spring-boot-starter-webmvc` и `spring-boot-starter-webflux`;
* Jackson 3 — модуль Kotlin подключается как `tools.jackson.module:jackson-module-kotlin`;
* для тестов отдельные стартеры `spring-boot-starter-<tech>-test`;
* в Spring Cloud Gateway 5.x маршруты объявляются под `spring.cloud.gateway.server.webflux.routes`,
  а actuator-эндпоинт `gateway` по умолчанию выключен (`management.endpoint.gateway.access: unrestricted`).

## Требования

* JDK 21+ (toolchain подтягивается автоматически через foojay-resolver)
* Docker + Docker Compose

## Быстрый старт

```bash
# 1. Базы данных: контейнер PostgreSQL и init-скрипт с account_db + transfer_db
docker compose up -d

# 2. Сборка всех модулей и запуск тестов
./gradlew build

# 3. Запуск сервисов (каждый в своём терминале)
./gradlew :account-service:bootRun
./gradlew :transfer-service:bootRun
./gradlew :api-gateway:bootRun        # если 8080 занят: GATEWAY_PORT=8090 ./gradlew :api-gateway:bootRun
```

При первом старте Flyway применяет `V1__init_schema.sql` и создаёт таблицы;
Hibernate только валидирует схему. Все параметры подключения вынесены в env (см. ниже).

## Проверка

```bash
curl http://localhost:8081/actuator/health          # account-service + db
curl http://localhost:8082/actuator/health          # transfer-service + db
curl http://localhost:8080/actuator/health          # health шлюза
curl http://localhost:8080/actuator/gateway/routes  # активные маршруты
curl http://localhost:8080/api/accounts/1           # → account-service
curl http://localhost:8080/api/transfers/1          # → transfer-service
```

Маршруты описаны без `StripPrefix`, поэтому путь передаётся в сервис как есть:
контроллеры в `account-service` должны отвечать на `/api/accounts/**`,
в `transfer-service` — на `/api/transfers/**`.

## Конфигурация

| Переменная | По умолчанию | Модуль |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/account_db` / `.../transfer_db` | account-service, transfer-service |
| `DB_USERNAME` | `bank_user` | account-service, transfer-service |
| `DB_PASSWORD` | `bank_password` | account-service, transfer-service |
| `GATEWAY_PORT` | `8080` | api-gateway |
| `ACCOUNT_SERVICE_URI` | `http://localhost:8081` | api-gateway |
| `TRANSFER_SERVICE_URI` | `http://localhost:8082` | api-gateway |

Пример — подключение к другому хосту БД без изменения кода:

```bash
DB_URL=jdbc:postgresql://db-host:5432/account_db ./gradlew :account-service:bootRun
```

## Структура проекта

```
bank-transfer-platform/
├── build.gradle.kts                     # версии плагинов, toolchain, репозитории
├── settings.gradle.kts                  # состав multi-project сборки
├── docker-compose.yml                   # PostgreSQL 17 + init-скрипт
├── infrastructure/postgres/init.sql     # CREATE DATABASE account_db / transfer_db
├── account-service/
│   └── src/main/resources/db/migration/V1__init_schema.sql
├── transfer-service/
│   └── src/main/resources/db/migration/V1__init_schema.sql
└── api-gateway/
    └── src/main/resources/application.yml   # маршруты и actuator
```

Версии плагинов объявлены один раз в корневом `build.gradle.kts` (`apply false`),
модули подключают их без версии. Java toolchain 21 и `useJUnitPlatform()`
настроены централизованно для всех подпроектов в блоке `subprojects`.

## Команды Gradle

```bash
./gradlew projects                        # список модулей
./gradlew build                           # сборка + тесты всех модулей
./gradlew clean test                      # только тесты
./gradlew :account-service:bootRun        # запуск модуля
./gradlew :api-gateway:bootJar            # исполняемый jar
java -jar api-gateway/build/libs/api-gateway-0.0.1-SNAPSHOT.jar
```

## Схема данных

`account_db.accounts`

| Поле | Тип | Примечание |
|---|---|---|
| `id` | UUID | PK |
| `account_number` | VARCHAR(34) | UNIQUE |
| `owner_name` | VARCHAR(255) | |
| `balance` | NUMERIC(19,2) | `CHECK (balance >= 0)` |
| `currency` | VARCHAR(3) | |
| `status` | VARCHAR(20) | `ACTIVE` / `BLOCKED` / `CLOSED` |
| `version` | BIGINT | оптимистичная блокировка |
| `created_at`, `updated_at` | TIMESTAMPTZ | |

Индексы: `owner_name`, `status`.

`transfer_db.transfers`

| Поле | Тип | Примечание |
|---|---|---|
| `id` | UUID | PK |
| `source_account_id`, `target_account_id` | UUID | `CHECK (source <> target)` |
| `amount` | NUMERIC(19,2) | `CHECK (amount > 0)` |
| `currency` | VARCHAR(3) | |
| `status` | VARCHAR(20) | `PENDING` / `COMPLETED` / `FAILED` / `CANCELLED` |
| `idempotency_key` | VARCHAR(64) | UNIQUE, NOT NULL |
| `description` | VARCHAR(255) | |
| `version` | BIGINT | оптимистичная блокировка |
| `created_at`, `updated_at` | TIMESTAMPTZ | |

Индексы: `source_account_id`, `target_account_id`, `created_at`.
История миграций — `flyway_schema_history` в каждой базе.

> Применённую миграцию редактировать нельзя (Flyway сверяет checksum):
> любое изменение схемы оформляется новой версией `V2__...sql`.

## Дальнейшие шаги

- [ ] REST-контроллеры и DTO: `/api/accounts/**`, `/api/transfers/**`
- [ ] Логика перевода: списание/зачисление, идемпотентность, обработка ошибок
- [ ] Интеграционные тесты на Testcontainers
- [ ] Dockerfile для сервисов и запуск всего стека через `docker-compose`
- [ ] Service discovery и балансировка (`lb://account-service`) вместо статических URI
- [ ] Метрики, трассировка, структурированные логи
