# Система записи и учёта прохождения курсов повышения квалификации

Три приложения Spring Boot 4.0.8 на Java 21. Auth использует БД `auth_db`, Courses — `courses_db`, Payment — `payment_db`. В Docker Compose входящий трафик маршрутизирует Nginx. Код сервисов расположен в отдельных папках и собирается независимо.

## Релиз v0.1.0
**Идентификатор версии:** v0.1.0  
**Commit ID:** `5005bce`

## Документация
Вся проектная документация находится в папке [`docs/`](docs/):
- [Архитектурный план](docs/Архитектурный%20план.pdf) 
- [Описание Auth & Users Service](docs/auth-service-explanation.doc)
- [Описание Courses & Learning Service](docs/courses-service-explanation.doc)
- [Описание Payment Service](docs/payment-service-explanation.doc)
- [Фронтенд и развертывание (Docker)](docs/frontend-and-deployment-explanation.doc)

## Запуск в браузере

### Windows с Docker Desktop

Запустите Docker Desktop, откройте PowerShell в распакованной папке и выполните `powershell -NoProfile -ExecutionPolicy Bypass -File .\start.ps1`. При первом запуске скрипт создаёт локальный `.env` со случайными паролями, печатает данные администратора в консоли и после запуска сервисов открывает [учебный центр](http://localhost:8000). Первый запуск может занять несколько минут.

В браузере можно зарегистрировать слушателя, подать заявку на роль преподавателя и проверить весь сценарий обучения. Войдите под администратором, одобрите заявку преподавателя в разделе «Заявки». После повторного входа под преподавателем создайте курс, добавьте поток, уроки и тест, затем отправьте курс на модерацию. Опубликуйте курс через панель администратора.

Для оформления платной записи в учебном режиме на странице платежа нажмите «Провести тестовую оплату», затем одобрите покупку в разделе «Платежи» под администратором. По окончании обучения преподаватель подтверждает результат, а слушатель скачивает сертификат в личном кабинете.

### Ручной запуск с Docker Compose

1. Скопируйте `.env.example` в `.env`. В PowerShell используйте `Copy-Item .env.example .env`, в Bash — `cp .env.example .env`.
2. В `.env` задайте `DATABASE_PASSWORD`, `INTERNAL_SECRET`, `JWT_SECRET`, `ADMIN_EMAIL` и `ADMIN_PASSWORD`. Для JWT нужен секрет из 32 и более байт. Для пароля администратора минимум 8 символов и максимум 72 байта. Администратор создаётся при первом запуске, когда его email отсутствует в базе.
3. Выполните `docker compose up --build` в корневой папке. Откройте [http://localhost:8000](http://localhost:8000). Состояние сервисов доступно по `/auth/health`, `/courses/health` и `/payments/health`.

### Запуск из IDE или через Maven

Создайте три базы PostgreSQL скриптом `create-databases.sql` и задайте `DATABASE_USER`, `DATABASE_PASSWORD`, общий `INTERNAL_SECRET` для Courses и Payment, а для Auth — `JWT_SECRET`, `ADMIN_EMAIL` и `ADMIN_PASSWORD`. Запустите каждый сервис из его папки через IDE или командой `./mvnw spring-boot:run` (в PowerShell — `.\mvnw.cmd spring-boot:run`). Порты Auth, Courses и Payment — 8080, 8081 и 8082. Из корневой папки запустите `python serve-web.py` (Python 3.10+), затем откройте [http://localhost:8000](http://localhost:8000).

Unit-тесты запускаются из папки сервиса командой `./mvnw test` или `.\mvnw.cmd test`. Настройка схемы выполняется через Hibernate `ddl-auto=update`. Перед подключением к существующим учебным БД сделайте копии.

## Последовательность запросов

Защищённые запросы передаются с заголовком `Authorization: Bearer <token>`. В таблице приведены пути через Nginx. В локальном запуске отправляйте запросы на порт соответствующего сервиса.

| Кто | Что делает | Запросы |
|---|---|---|
| Слушатель | Регистрируется, входит, заполняет имя для сертификата | `POST /auth/register` и `POST /auth/login` с `email` и `password`, `PUT /me` с `displayName` |
| Слушатель | Подаёт заявку преподавателя | `POST /teacher/applications` с `qualification` и массивом ссылок `works`. Свои заявки доступны по `GET /teacher/applications/my` |
| Администратор | Рассматривает заявку | `GET /admin/teacher/applications`, `POST /admin/teacher/applications/{id}/approve` или `/reject?comment=...` |
| Преподаватель | Создаёт курс, поток, модули и уроки | `POST /courses`, `POST /courses/{id}/flows`, `POST /courses/{id}/modules`, `POST /modules/{id}/lessons`. Поток принимает `title`, `startsOn`, `endsOn`, `capacity`, `format`. Модуль и урок принимают `title`, `sortOrder`, урок также принимает `materials` |
| Преподаватель и администратор | Публикуют курс | `POST /courses/{id}/moderation` с `{"status":"PENDING_MODERATION"}` от владельца, затем с `{"status":"PUBLISHED"}` от администратора. Очередь доступна по `GET /admin/courses?status=PENDING_MODERATION` |
| Слушатель | Выбирает курс и поток | `GET /courses`, `GET /courses/{id}/flows`, `POST /courses/{id}/enroll?flowId=...`. Если потоков нет, допустима запись без `flowId`. Для бесплатного курса запись активируется сразу |
| Слушатель | Оплачивает курс в тестовом режиме | Запись на платный курс возвращает `payment.id` и `payment.paymentUrl`. В тестовом режиме отправьте `POST /payments/{id}/sandbox` с токеном покупателя |
| Администратор | Проверяет покупку и при необходимости оформляет возврат | `GET /admin/payments?status=PENDING_REVIEW`, `POST /admin/payments/{id}/review` с `{"approved":true,"comment":"Проверено"}`, `POST /admin/payments/{id}/refund`. Отклонение требует комментария. Реализован полный возврат |
| Слушатель | Открывает материалы, проходит уроки | `GET /me/enrollments`, `GET /courses/{id}/materials?enrollmentId=...`, `POST /lessons/{id}/complete?enrollmentId=...` |
| Преподаватель | Отмечает посещаемость, выставляет оценку, создаёт тест | `PUT /enrollments/{id}/lessons/{lessonId}/attendance` с `attended`, `grade` (0–100), `POST /courses/{id}/tests` с `title`, `passingScore` (1–100) и массивом `questions`. Вопрос содержит `text`, `options` и правильный вариант `answer` (индекс с нуля) |
| Слушатель | Сдаёт итоговый тест | После завершения уроков `GET /courses/{id}/tests?enrollmentId=...`, затем `POST /tests/{id}/submit` с `enrollmentId` и объектом `answers` вида `{"uuid-вопроса":0}` |
| Преподаватель | Подтверждает результат | `POST /enrollments/{id}/complete`. Система проверяет теорию и проходной балл, сохраняет результат и выдаёт один PDF на запись |
| Слушатель | Скачивает документы | `GET /me/certificates`, `GET /certificates/{id}`, `GET /payments/{id}/invoice`, `GET /payments/{id}/invoice/document`, `GET /me/notifications` |

### Отчёты и журнал

Excel-выгрузки доступны по `/reports/enrollments` (администратор или преподаватель по своим курсам), `/admin/reports/teacher-applications` и `/admin/reports/payments`. Фильтры перечислены в контроллерах. В журналах `/auth/admin/audit`, `/courses/admin/audit` и `/payments/admin/audit` видны действия и изменения статусов. Для локального запуска без Nginx используйте `/admin/audit` на порту каждого сервиса.

В Docker логи пишутся в `/var/log/kpk-system`. Обычные журналы хранятся 90 дней, журналы интеграций — 30 дней, записи аудита — 365 дней. PDF хранится в файловом томе `certificates`, а его ключ — в БД Courses.

### Внешние интеграции

- **SMTP.** Для `POST /auth/forgot-password` настройте переменные `SPRING_MAIL_*` и `MAIL_FROM`. Запрос принимает `email`. Полученный по почте одноразовый код используется в `POST /auth/reset-password` с полями `token` и `newPassword`.
- **Платёжный провайдер.** Без `PROVIDER_URL` доступен явный тестовый режим. Для внешнего подключения укажите HTTPS-адрес, ключ и секрет подписи. Контракт адаптера: `POST /payments` принимает `orderId`, `amount`, `currency`, `callbackUrl` и возвращает `reference`, `url`. `GET /payments/{ref}` возвращает `amount`, `currency`, `state` (`PAID`, `FAILED`, `CANCELLED` или ожидание). `POST /payments/{ref}/refunds` возвращает `reference` и подтверждённый `state=REFUNDED`. В callback передаётся `{"id":"UUID заказа"}` и `X-Provider-Signature` с HMAC-SHA256 от текстового UUID в hex. Для реального провайдера его конкретный API сопоставляется в `PaymentAdapter`.
- **LMS.** Для `POST /enrollments/{id}/lms/sync` настройте `LMS_URL` (HTTPS), `LMS_API_KEY` и `LMS_RESPONSE_SECRET`. Адаптер запрашивает `GET /progress` с `enrollmentId`, `userId`, `courseId`. JSON-ответ возвращает эти идентификаторы, `completedLessonIds`, необязательные `testId` и `score`, а также ISO-время `updatedAt`. Заголовок `X-LMS-Signature` содержит hex HMAC-SHA256 от байтов ответа. Синхронизация доступна преподавателю курса и администратору.

Интерфейс в папке `frontend` использует HTML, CSS и JavaScript и запускается вместе с API. Промокоды и оплата частями в текущей версии отсутствуют.
