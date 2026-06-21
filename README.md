# Meteo — информационно-аналитическая система метеоданных

Загрузка, хранение, анализ, поиск аномалий, прогнозирование и визуализация
исторических метеорологических данных. Источник — Open-Meteo Archive API (ERA5),
хранилище — PostgreSQL, вывод — PDF-отчёт.

## Требования

- JDK 23
- Apache Maven 3.9+
- Docker (для PostgreSQL)

## Запуск

Возможны два способа: полностью в Docker (рекомендуется) либо локальный JDK + БД в Docker.

### Способ A. Полностью в Docker (рекомендуется)

Приложение и база данных запускаются контейнерами; локальный JDK не нужен.

```
# 1. Поднять базу данных
docker compose up -d postgres

# 2. Собрать образ приложения
docker compose build meteo

# 3. Выполнить конвейер (каждая команда — отдельный запуск контейнера)
docker compose run --rm meteo ingest
docker compose run --rm meteo analyze
docker compose run --rm meteo report -o /app/out/meteo-report.pdf
```

Схема базы данных создаётся автоматически при первом запуске `ingest`.

Готовый PDF появится в каталоге `./out` (он смонтирован в контейнер как `/app/out`).
Параметры подключения к БД и путь к шрифту PDF внутри контейнера задаются переменными
окружения в `docker-compose.yml` (`METEO_DB_URL`, `METEO_DB_USER`, `METEO_DB_PASSWORD`,
`METEO_PDF_FONT`) и переопределяют значения из `config.yml`.

### Способ B. Локальный JDK + БД в Docker

```
# 1. Поднять базу данных
docker compose up -d postgres
```

PostgreSQL доступен на `localhost:5433` (БД `meteo`, пользователь `meteo`, пароль `meteo`).

```
# 2. Собрать проект
mvn package          # создаёт target/meteo.jar
```

Так как в `PATH` по умолчанию может находиться JRE 8, запускать jar следует JDK 23:

```
JAVA="C:/Program Files/Eclipse Adoptium/jdk-23.0.2.7-hotspot/bin/java.exe"
"$JAVA" -jar target/meteo.jar ingest
"$JAVA" -jar target/meteo.jar analyze
"$JAVA" -jar target/meteo.jar report --output meteo-report.pdf
```

Схема базы данных создаётся автоматически при первом запуске `ingest`.

У всех команд есть опция `--config <путь>` (по умолчанию `config.yml`); у `ingest` —
опция `--city <имя>` для загрузки отдельных городов.

## Архитектура

| Пакет | Назначение |
|-------|------------|
| `meteo.cli` | Командный интерфейс (picocli) |
| `meteo.config` | Загрузка конфигурации (SnakeYAML) |
| `meteo.model` | Доменные сущности |
| `meteo.ingest` | Загрузка данных Open-Meteo |
| `meteo.etl` | Валидация, обработка пропусков, агрегация час→сутки |
| `meteo.db` | Доступ к PostgreSQL (JDBC) |
| `meteo.analytics` | Аналитические расчёты |
| `meteo.anomaly` | Поиск аномалий |
| `meteo.forecast` | Прогнозирование |
| `meteo.stat` | Статистические утилиты |
| `meteo.viz` | Графики (JFreeChart) |
| `meteo.report` | Генерация PDF (OpenPDF) |

## Тесты

```
mvn test
```
