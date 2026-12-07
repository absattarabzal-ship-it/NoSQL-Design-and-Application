# Lab 15 — Запись на курсы в MongoDB (Вариант 3)

Приложение на **Java 21 + Maven + MongoDB Sync Driver (5.2.1)** для реализации логики записи студентов на курсы с контролем доступных мест и уникальности записи.

## Коллекции и индексы
- `courses`: `{ _id: courseId, title: String, seats: int }` — атомарное списание места через `updateOne` с условием `seats > 0` и `inc("seats", -1)`, с откатом при ошибке записи.
- `enrollments`: `{ studentId: int, courseId: int, semester: int, status: String, createdAt: String }`.
- Уникальный составной индекс `uq_student_course_semester` по `(studentId, courseId, semester)` защищает от повторной записи (`E11000`).
- Поисковый составной индекс `idx_course_semester_status` по `(courseId, semester, status)` ускоряет выборку активных записей на курс в семестре.

## Настройка и запуск
1. Скопируйте `.env.example` в `.env` при необходимости.
2. Убедитесь, что локальный сервер MongoDB запущен на `localhost:27017`.
3. Запустите класс `kz.atu.lab15.Main` из IntelliJ IDEA или через Maven Wrapper:
   ```cmd
   .\mvnw.cmd compile exec:java -Dexec.mainClass=kz.atu.lab15.Main