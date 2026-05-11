# Платформа задач и подписок

Проект реализует два самостоятельных сервиса на Kotlin:

- сервис очереди задач на обработку файлов;
- сервис учёта пользовательских подписок.

Оба сервиса находятся в одном Gradle-проекте, используют общий модуль `common`, но не зависят от баз данных и внутренней логики друг друга. Такой вариант удобен для тестового задания: общие технические решения вынесены в одно место, а доменные модели, API и хранилища остаются разделёнными.

## Как связаны сервисы

Сервисы представляют два разных контекста. Очередь задач отвечает за приём и асинхронную обработку файловых задач. Сервис подписок отвечает за жизненный цикл подписок пользователей, историю статусов, напоминания и выгрузку данных.

Прямого синхронного вызова между сервисами нет: каждый сервис можно запускать, тестировать и разворачивать отдельно. Общая кодовая база используется только для повторяемой инфраструктуры: обработки ошибок, пагинации и настройки JSON. Если в будущем понадобится интеграция, например обработка CSV-экспорта подписок через файловую очередь, её лучше добавить через событие или внешний API, не связывая сервисы общей базой данных.

## Технологии

- JDK 25.0.2;
- Kotlin 2.3.21;
- Gradle 9.3.0 с Kotlin DSL;
- Spring Boot 4.0.6;
- PostgreSQL;
- Spring Data JPA;
- Liquibase;
- Kotlin Coroutines;
- JUnit 5, AssertJ, Testcontainers;
- OpenAPI / Swagger UI;
- Actuator и Micrometer.

## Структура

```text
common/                 общий технический модуль
file-task-service/      сервис очереди задач на обработку файлов
subscription-service/   сервис учёта пользовательских подписок
docker-compose.yml      локальные PostgreSQL для двух сервисов
```

Внутри сервисов код разделён по слоям: доменная модель, прикладная логика, порты хранилища и инфраструктурные адаптеры. Работа с PostgreSQL изолирована в JPA-адаптерах и Liquibase-миграциях, поэтому замену СУБД можно выполнить без переписывания доменной логики: нужно добавить новый адаптер хранилища и соответствующие миграции.

## Возможности

Сервис очереди задач:

- создание задачи с метаданными файла;
- просмотр задачи по `id`;
- список задач с фильтрами по статусу, типу и времени создания;
- пагинация и сортировка, включая приоритет;
- отмена задачи;
- запуск фоновой обработки;
- асинхронная обработка через Kotlin Coroutines;
- ограничение числа параллельных задач через конфигурацию;
- retry для упавших задач;
- восстановление зависших задач по расписанию;
- история смены статусов;
- отдельная таблица событий;
- метрики времени обработки.

Сервис подписок:

- создание подписки;
- изменение статуса;
- просмотр подписки по `id`;
- список подписок с фильтрами по пользователю, сервису, статусу и диапазону дат;
- пагинация и сортировка;
- отмена и приостановка подписки;
- получение активных подписок пользователя;
- проверка жизненного цикла статусов;
- валидация дат и стоимости;
- автоперевод истёкших подписок в `EXPIRED`;
- планирование напоминаний о скором окончании;
- история статусов;
- статистика по подпискам;
- экспорт списка подписок в CSV.

## Запуск

Нужны JDK 25.0.2 и Docker.

Поднять базы данных:

```bash
docker compose up -d
```

Запустить сервис очереди задач в первом терминале:

```bash
./gradlew :file-task-service:bootRun
```

Запустить сервис подписок во втором терминале:

```bash
./gradlew :subscription-service:bootRun
```

Адреса:

- очередь задач: `http://localhost:8081`;
- подписки: `http://localhost:8082`;
- Swagger UI очереди задач: `http://localhost:8081/swagger-ui.html`;
- Swagger UI подписок: `http://localhost:8082/swagger-ui.html`;
- health-check очереди задач: `http://localhost:8081/actuator/health`;
- health-check подписок: `http://localhost:8082/actuator/health`.

Остановить базы:

```bash
docker compose down
```

## Проверка

Запустить все тесты:

```bash
./gradlew test
```

Отдельно по сервисам:

```bash
./gradlew :file-task-service:test
./gradlew :subscription-service:test
```

Интеграционные тесты используют Testcontainers и поднимают PostgreSQL автоматически.

## Примеры запросов

Создать задачу на обработку файла:

```bash
curl -X POST http://localhost:8081/api/tasks \
  -H 'content-type: application/json' \
  -d '{
    "type": "IMAGE_RESIZE",
    "fileName": "photo.jpg",
    "filePath": "/uploads/photo.jpg",
    "contentType": "image/jpeg",
    "sizeBytes": 204800,
    "priority": 100,
    "metadata": {
      "source": "manual"
    }
  }'
```

Запустить обработку очереди:

```bash
curl -X POST http://localhost:8081/api/tasks/processing/start
```

Создать подписку:

```bash
curl -X POST http://localhost:8082/api/subscriptions \
  -H 'content-type: application/json' \
  -d '{
    "userId": "11111111-1111-1111-1111-111111111111",
    "serviceCode": "cloud-storage",
    "tariffName": "standard",
    "startDate": "2026-05-11",
    "endDate": "2026-06-11",
    "price": 399.00,
    "currency": "RUB"
  }'
```

Экспорт подписок в CSV:

```bash
curl http://localhost:8082/api/subscriptions/export.csv
```

## Конфигурация

Основные настройки находятся в:

- `file-task-service/src/main/resources/application.yml`;
- `subscription-service/src/main/resources/application.yml`.

Важные параметры очереди задач:

- `file-task.processing.max-concurrency`;
- `file-task.processing.batch-size`;
- `file-task.processing.max-attempts`;
- `file-task.processing.retry-delay`;
- `file-task.processing.stale-timeout`;
- `file-task.processing.auto-start`.

Важные параметры подписок:

- `subscription.scheduler.expiration-delay-ms`;
- `subscription.scheduler.notification-delay-ms`;
- `subscription.notifications.reminder-days-before-end`;
- `subscription.notifications.delivery-enabled`.

Подключение к другой СУБД меняется через стандартные свойства Spring `spring.datasource.*`. Для полноценной замены PostgreSQL также нужно добавить драйвер, JPA-адаптер при необходимости и миграции Liquibase для целевой СУБД.
