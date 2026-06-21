# Meteo — проектная документация

## Назначение

Система для загрузки, хранения, обработки, анализа и визуализации исторических
метеорологических данных, а также построения простых прогнозных моделей.
ETL-загрузка из открытого источника → хранение в БД → аналитика → поиск аномалий →
прогноз → PDF-отчёт.

## Технологический стек

- Язык: Java (JDK 23), сборка Maven (исполняемый shaded jar).
- БД: PostgreSQL 17 (docker-compose).
- Источник данных: Open-Meteo Archive API (реанализ ERA5), почасовые исторические данные.
- Вывод: PDF-отчёт и командный интерфейс.
- Библиотеки: PostgreSQL JDBC, picocli, Jackson, SnakeYAML, JFreeChart, OpenPDF, Logback.

## Архитектура (пакеты)

```
meteo.cli        — точка входа, команды: ingest | analyze | report
meteo.config     — загрузка config.yml (города, период, параметры БД)
meteo.model      — доменные сущности (City, Observation, Anomaly, Forecast, IngestionLog)
meteo.ingest     — HTTP-клиент Open-Meteo (почасовые данные)
meteo.etl        — валидация, обработка пропусков, агрегация час→сутки
meteo.db         — JDBC, миграция схемы, DAO
meteo.analytics  — агрегации, тренды, сравнения городов
meteo.anomaly    — поиск аномалий
meteo.forecast   — скользящее среднее, эксп. сглаживание, линейная регрессия
meteo.stat       — статистические утилиты
meteo.viz        — построение графиков JFreeChart → PNG
meteo.report     — сборка PDF-отчёта
```

## Поток данных (ETL)

Open-Meteo (почасовые: temperature_2m, relative_humidity_2m, surface_pressure,
wind_speed_10m, precipitation, cloud_cover) → валидация и обработка пропусков →
агрегация в суточные (mean/min/max temp, ср. влажность/давление/облачность,
ср./макс ветер, сумма осадков) → запись в PostgreSQL → журнал загрузки.

## Схема базы данных

- `city` (id, name, latitude, longitude, country, timezone)
- `observation` (id, city_id→city, obs_date, temp_mean, temp_min, temp_max,
  humidity, pressure, wind_speed, wind_max, precipitation, cloud_cover);
  UNIQUE(city_id, obs_date)
- `ingestion_log` (id, city_id, started_at, finished_at, status, rows_loaded, error_message)
- `anomaly` (id, city_id, obs_date, metric, value, expected, deviation, type, detected_at)
- `forecast` (id, city_id, metric, target_date, method, predicted, lower_bound, upper_bound, created_at)

## Данные по умолчанию

5 городов России (Москва, Санкт-Петербург, Новосибирск, Сочи, Екатеринбург),
суточные данные 2015–2024 (~18 тыс. записей). Настраивается через config.yml.

## Аналитика

Средняя/минимальная/максимальная температура; динамика по месяцам и сезонам; анализ
осадков; сравнение городов; долгосрочный климатический тренд (линейная регрессия по
годовым средним); число дней с осадками выше порога; самые тёплые и холодные периоды.

## Поиск аномалий

- Отклонение от сезонной нормы: среднее ± k·σ по дню года.
- Резкие суточные скачки температуры.
- Фиксированные пороги (осадки, ветер).
- Длительный бездождевой период.

## Прогнозирование

Скользящее среднее, экспоненциальное сглаживание, линейная регрессия по недавнему окну.
Прогноз средней температуры на N дней с доверительным диапазоном; оценка точности
бэктестом (MAE/RMSE).

## Тестирование

Модульные тесты (JUnit 5) для вычислительных модулей: stat, analytics, anomaly, forecast,
etl (агрегация и обработка пропусков) на синтетических данных.
