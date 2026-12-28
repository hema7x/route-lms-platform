# Route LMS

Backend of a learning platform: courses, cohorts, enrollment, grading and certificates.

| Folder | Port | What it does |
|---|---|---|
| `lms-service` | 8080 | All business features |
| `assistant-service` | 8081 | AI assistant. Only `lms-service` calls it |
| `gateway-service` | 8082 | The single entry point. With Docker Compose it is on port 8080 |

The root `pom.xml` only builds the services together.

## Architecture

```mermaid
flowchart LR
    client["Browser, Swagger UI, Postman"]
    subgraph docker["Docker network"]
        gateway["gateway-service<br/>Spring Cloud Gateway"]
        lms["lms-service<br/>all business features"]
        assistant["assistant-service<br/>prompts and embeddings"]
        oracle[("Oracle 23ai<br/>data and lesson vectors")]
        redis[("Redis<br/>course details cache")]
        mailhog["MailHog<br/>catches the emails"]
    end
    gemini["Google Gemini"]

    client -->|"HTTP, JWT, port 8080"| gateway
    gateway -->|"/api/**"| lms
    lms -->|"JPA, JDBC"| oracle
    lms --> redis
    lms -->|"SMTP"| mailhog
    lms -->|"HTTP, X-Internal-Key"| assistant
    assistant -->|"Spring AI"| gemini
```

Clients reach only the gateway. `assistant-service` has no database and is the only part that talks to the AI provider.

## Run everything with Docker

1. Copy `.env.example` to `.env` and fill in the empty values.
2. Run `docker compose up --build` and open http://localhost:8080/swagger-ui.html.

This starts Oracle, Redis, MailHog and the three services. The first start downloads several gigabytes. Only port 8080 is open to
other machines.
The data stays in Docker volumes; `docker compose down -v` deletes it.

On a server, set `SPRING_PROFILES_ACTIVE=prod`. There is no sample data then: the first start creates one admin from
`LMS_ADMIN_EMAIL` and `LMS_ADMIN_PASSWORD`, and stops with a message when they are missing or not valid. Once an admin
exists, both are ignored, so changing them later does not change the password.

## Run it without Docker

You need JDK 21, Oracle Database Free with an empty schema user, and a
[Gemini API key](https://aistudio.google.com/apikey) for the AI features. Redis is optional here: without it the
application logs a warning and reads from the database.

1. Create the user in `FREEPDB1` as an administrator:

   ```sql
   CREATE USER ROUTE_LMS IDENTIFIED BY "<password>" DEFAULT TABLESPACE USERS QUOTA UNLIMITED ON USERS;
   GRANT CREATE SESSION, CREATE TABLE, CREATE VIEW, CREATE SEQUENCE TO ROUTE_LMS;
   ```

2. Copy `.env.example` to `.env` and fill in the empty values.
3. Run the services, each in its own terminal:

   ```
   ./mvnw -pl lms-service spring-boot:run
   ./mvnw -pl assistant-service spring-boot:run
   ```

4. Open http://localhost:8080/swagger-ui.html, log in, and paste the access token into **Authorize**.

The tables are created at startup from `lms-service/src/main/resources/schema.sql`. The `dev` profile,
which is the default, also adds sample data to an empty database: `admin@route.test`, `mona@route.test` and
`karim@route.test` (instructors), and `student1@route.test` to `student5@route.test`. Their password is
`LMS_SEED_PASSWORD` from `.env`.

## Tests

```
./mvnw test
```

Docker must be running: the `lms-service` tests start their own Oracle and Redis containers and need no `.env`.
No test calls Gemini: the `assistant-service` tests use a small fake server.

## Environment variables

They are all in `.env.example`. Never commit `.env`.

| Variable | Meaning |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` adds sample data to an empty database. Use `prod` on a server |
| `LMS_DB_URL`, `LMS_DB_USERNAME`, `LMS_DB_PASSWORD` | The Oracle connection. Docker Compose sets the URL by itself |
| `LMS_REDIS_HOST`, `LMS_REDIS_PORT` | The Redis cache. The application also runs without it, only slower |
| `LMS_JWT_SECRET` | Signs the access tokens. At least 32 characters, for example from `openssl rand -hex 32` |
| `LMS_TIME_ZONE` | Docker only: the time zone of the due dates |
| `LMS_CORS_ORIGIN` | The one frontend origin that CORS allows |
| `LMS_SEED_PASSWORD` | `dev` only: the password of the sample users. At least 8 characters, with a letter and a digit |
| `LMS_ADMIN_EMAIL`, `LMS_ADMIN_PASSWORD` | `prod` only: the first admin, created when the database has none. Same password rules |
| `LMS_PUBLIC_URL` | The address people use, for the links in emails |
| `LMS_MAIL_HOST`, `LMS_MAIL_PORT` | The mail server, without Docker. Docker Compose always uses MailHog, which only shows the emails |
| `LMS_MAIL_AUTH`, `LMS_MAIL_USERNAME`, `LMS_MAIL_PASSWORD` | Without Docker, for a real mail server: `true` and its login |
| `LMS_MAIL_FROM` | Without Docker: the sender of the emails |
| `ASSISTANT_INTERNAL_KEY` | The secret that both services share, for example from `openssl rand -hex 32` |
| `ASSISTANT_URL` | Where `lms-service` finds `assistant-service`. Docker Compose sets it by itself |
| `ASSISTANT_PROVIDER` | `google-genai` (Gemini) or `ollama` (a local model) |
| `GEMINI_API_KEY` | Create one at https://aistudio.google.com/apikey |
| `GEMINI_MODEL`, `GEMINI_EMBEDDING_MODEL` | The Gemini models for the answers and for the course search |
| `OLLAMA_BASE_URL` | Only for `ollama`. From Docker, use `http://host.docker.internal:11434` |
| `OLLAMA_MODEL`, `OLLAMA_EMBEDDING_MODEL` | The local models. The second one must return 768 numbers |

## Database

![ERD](docs/erd.png)

Not in the diagram: `lesson_chunks`, which holds the lesson parts and their vectors for the AI search. It has a foreign
key to `lessons`.

## Endpoints

| Method | Path | Role | Description |
|---|---|---|---|
| POST | `/api/v1/auth/register` | public | Create a student account |
| POST | `/api/v1/auth/login` | public | Get an access token (15 minutes) and a refresh token (7 days) |
| POST | `/api/v1/auth/refresh` | public | Get a new access token |
| POST | `/api/v1/auth/logout` | any user | Revoke the user's refresh tokens |
| GET | `/api/v1/users/me` | any user | The logged-in user's details |
| POST | `/api/v1/admin/users` | ADMIN | Create an instructor |
| GET | `/api/v1/courses` | any user | Published courses. Filters: `q`, `level`, `tag`. Paging: `page`, `size` (10, at most 50). `sort=title` or `newest` |
| GET | `/api/v1/courses/{id}` | any user | Course with tags and lessons. A draft is visible only to its instructor and admins |
| POST | `/api/v1/courses` | INSTRUCTOR, ADMIN | Create a draft course |
| PUT | `/api/v1/courses/{id}` | the course's instructor, ADMIN | Update a course that is not archived |
| POST | `/api/v1/courses/{id}/lessons` | the course's instructor, ADMIN | Add a lesson |
| PATCH | `/api/v1/courses/{id}/publish` | the course's instructor, ADMIN | Publish a draft that has a lesson |
| PATCH | `/api/v1/courses/{id}/archive` | the course's instructor, ADMIN | Archive a published course |
| POST | `/api/v1/admin/cohorts` | ADMIN | Open a cohort of a published course |
| PATCH | `/api/v1/admin/cohorts/{id}/status` | ADMIN | Start a cohort (`IN_PROGRESS`) or cancel it (`CANCELLED`) |
| GET | `/api/v1/admin/cohorts/{id}/enrollments` | the course's instructor, ADMIN | Students of the cohort, in pages, without those who withdrew |
| POST | `/api/v1/cohorts/{id}/enrollments` | STUDENT | Enroll in an open cohort |
| DELETE | `/api/v1/enrollments/{id}` | the enrolled student | Withdraw, which frees the seat |
| GET | `/api/v1/enrollments/me` | STUDENT | My enrollments with progress |
| POST | `/api/v1/enrollments/{id}/lessons/{lessonId}/complete` | the enrolled student | Complete a lesson. Calling it again returns the same record |
| POST | `/api/v1/cohorts/{id}/assignments` | the course's instructor | Create an assignment |
| POST | `/api/v1/assignments/{id}/submissions` | STUDENT with an active enrollment | Submit once. Late work follows the assignment's late policy |
| GET | `/api/v1/submissions/{id}` | its student, the course's instructor, ADMIN | View a submission. Everyone else gets 404 |
| PUT | `/api/v1/submissions/{id}/grade` | the course's instructor | Grade it, or correct the grade until the cohort ends |
| POST | `/api/v1/admin/cohorts/{id}/close` | ADMIN | Compute the final grades, issue certificates from grade 60, and complete the cohort |
| GET | `/api/v1/certificates/verify/{code}` | public | Check a certificate |
| GET | `/api/v1/cohorts/{id}/leaderboard` | the cohort's students, its instructor, ADMIN | Top 10 by final grade. Empty until the cohort is closed |
| GET | `/api/v1/admin/reports/cohorts?minEnrollments=5` | ADMIN | Enrolled, passed and average grade per cohort |
| POST | `/api/v1/lessons/{id}/ask` | STUDENT enrolled in the course | Ask the AI about a lesson, at most 10 times an hour (then 429) |
| POST | `/api/v1/courses/{id}/ask` | STUDENT enrolled in the course | Ask the AI about the whole course. Shares the hourly limit with the lesson questions |
| POST | `/api/v1/assignments/{id}/ai-feedback` | the course's instructor | Draft AI feedback for every ungraded submission. Returns `total`, `succeeded` and `failed` |

## Postman

1. Import both files from the `postman` folder and choose the environment **Route LMS**.
2. Fill in `adminPassword`: `LMS_SEED_PASSWORD` with `dev`, `LMS_ADMIN_PASSWORD` with `prod`. Never commit or share
   an environment that holds it. For a deployed system also change `baseUrl` and `adminEmail`.
3. Run the folders in order, by hand or with the Collection Runner. They cover every endpoint.

Each login request saves its token, and the other requests use it. The collection creates its own instructor, student
and course, so it can run many times and needs only an admin. A certificate code reaches the student only by email, so one
request reads it from MailHog. MailHog listens only on the machine itself: for a remote server, open a tunnel with
`ssh -L 8025:localhost:8025 <server>`, or set `certificateCode` by hand.

## AI assistant

`lms-service` calls `POST /internal/assist` on `assistant-service`, which builds the prompt and asks Gemini
through Spring AI. Both services hold the same `ASSISTANT_INTERNAL_KEY`. A request without it in the `X-Internal-Key`
header gets 401.

- **Questions** wait at most 20 seconds. After that, or when the assistant is down, the answer is 503
  `ASSISTANT_UNAVAILABLE`. The rest of the LMS keeps working.
- **Feedback drafts** run on virtual threads, at most 5 at a time, with 90 seconds for each. One failed draft does not
  stop the others. Only the instructor sees a draft, and the AI never sets a score.
- **The provider** is Gemini by default. `ASSISTANT_PROVIDER=ollama` uses a local [Ollama](https://ollama.com) model
  instead, without a key and without changing code.
- Without a valid `GEMINI_API_KEY` only the AI endpoints return 503.

## Short answers

### 1. Why is it safe to disable CSRF in this API?

A CSRF attack works because browsers attach cookies to requests by themselves, even to requests made by another site.
This API uses no cookies: the token is in the `Authorization` header, which another site cannot read or attach.
A forged request therefore arrives without a token and gets 401.

### 2. What was the N+1 problem in course details, and how was it fixed?

The simple version used `findById`. Hibernate then ran another query for each relationship when the response
read it, so one request cost four queries:

```sql
select c1_0.id,c1_0.created_at,c1_0.description,c1_0.instructor_id,c1_0.course_level,c1_0.prerequisite_id,c1_0.status,c1_0.title,c1_0.updated_at from courses c1_0 where c1_0.id=?
select u1_0.id,u1_0.created_at,u1_0.email,u1_0.full_name,u1_0.password,u1_0.phone,u1_0.role from users u1_0 where u1_0.id=?
select t1_0.course_id,t1_1.id,t1_1.name from course_tags t1_0 join tags t1_1 on t1_1.id=t1_0.tag_id where t1_0.course_id=?
select l1_0.course_id,l1_0.id,l1_0.content,l1_0.duration_minutes,l1_0.order_index,l1_0.title from lessons l1_0 where l1_0.course_id=? order by l1_0.order_index
```

`@EntityGraph(attributePaths = {"instructor", "tags", "lessons"})` on `CourseRepository.findWithDetailsById`
loads everything in one query:

```sql
select c1_0.id,c1_0.created_at,c1_0.description,c1_0.instructor_id,i1_0.id,i1_0.created_at,i1_0.email,i1_0.full_name,i1_0.password,i1_0.phone,i1_0.role,l1_0.course_id,l1_0.id,l1_0.content,l1_0.duration_minutes,l1_0.order_index,l1_0.title,c1_0.course_level,c1_0.prerequisite_id,c1_0.status,t1_0.course_id,t1_1.id,t1_1.name,c1_0.title,c1_0.updated_at from courses c1_0 join users i1_0 on i1_0.id=c1_0.instructor_id left join lessons l1_0 on c1_0.id=l1_0.course_id left join course_tags t1_0 on c1_0.id=t1_0.course_id left join tags t1_1 on t1_1.id=t1_0.tag_id where c1_0.id=? order by l1_0.order_index
```

The joins return each lesson once per tag, so `Course.lessons` is a `Set`: a `List` would hold duplicates.
`CourseCatalogTests.detailsUseOneQuery` checks that it stays at one query.

### 3. Why cache course details and not the course list?

Course details are read often, are the same for every reader, and have one key: the course id. A change to a course
removes exactly that one entry. The list has a different result for each mix of `q`, `level`, `tag`, `sort` and page, so
most entries would be read once or never. Any new, renamed, published or archived course could also change any of those
pages, so every one of them would have to be removed.

Course details stay in Redis for 10 minutes, in the cache `courses`. Updating, publishing or archiving the
course, or adding a lesson, removes it before the request ends. This is the SQL log of two calls to
`GET /api/v1/courses/19`:

First call:

```sql
select c1_0.id,c1_0.created_at,c1_0.description,c1_0.instructor_id,i1_0.id,i1_0.created_at,i1_0.email,i1_0.full_name,i1_0.password,i1_0.phone,i1_0.role,l1_0.course_id,l1_0.id,l1_0.content,l1_0.duration_minutes,l1_0.order_index,l1_0.title,c1_0.course_level,c1_0.prerequisite_id,c1_0.status,t1_0.course_id,t1_1.id,t1_1.name,c1_0.title,c1_0.updated_at from courses c1_0 join users i1_0 on i1_0.id=c1_0.instructor_id left join lessons l1_0 on c1_0.id=l1_0.course_id left join course_tags t1_0 on c1_0.id=t1_0.course_id left join tags t1_1 on t1_1.id=t1_0.tag_id where c1_0.id=? order by l1_0.order_index
```

Second call: no SQL at all. `CourseCacheTests` checks this against a real Redis server.

### 4. What happens to the LMS when assistant-service is down?

Only the AI features stop. A question gets 503 `ASSISTANT_UNAVAILABLE` after at most 2 seconds without a connection, or 20
seconds without an answer. Feedback drafts are counted as `failed`, and the instructor can still grade by hand. No
transaction or database connection is held during the call, so a slow assistant cannot block the others. Login, courses,
enrollment, grading and certificates keep working.

## Why the report never joins strings into SQL

`CohortReportDao` sends the SQL with a `?` and the value separately, so the database treats the value only as
data. If the SQL were built as `"... HAVING SUM(enrolled_count) >= " + value`, the text of the caller would become
part of the command. A value such as `0 UNION SELECT id, email, password, 0, 0, 0 FROM users` would then run as
SQL and could return the password hashes of every user. That is SQL injection.

## Bonus tasks

- **API gateway.** `gateway-service` (Spring Cloud Gateway) sends `/api/**` and the Swagger pages to `lms-service`.
  In Docker it is the only service with an open port, so `assistant-service` cannot be reached from outside. When
  `lms-service` is down the answer is 503 `LMS_UNAVAILABLE`.
- **Last-seat protection.** Enrolling raises the `@Version` of the cohort, so of all enrollments that run at the same
  moment only one can commit. The others run once more with the new seat count. If that second try also loses, the
  answer is 409 `CONCURRENT_CHANGE`. `LastSeatTests` starts 10 enrollments at once for one free seat, and exactly 1
  succeeds. Without the version all 10 did.
- **Email notifications.** A student gets an email after enrolling, and one with the certificate code and its
  verification link after passing. Emails are sent after the commit, on another thread. A mail server that is down is
  only logged. With Docker Compose, MailHog shows every email at http://localhost:8025.
- **Testcontainers.** Every `@SpringBootTest` of `lms-service` runs against real Oracle and Redis containers, on a
  developer machine and in GitHub Actions. They use the same images as `docker-compose.yml`.
- **Course-wide AI answers.** `POST /api/v1/courses/{id}/ask` answers from all lessons of a course. At the first
  question the lessons are split into parts of at most 1000 characters, embedded with `gemini-embedding-2` and stored
  in a `VECTOR(768, FLOAT32)` column. Each question is embedded too, and Oracle returns the 5 closest parts with
  `VECTOR_DISTANCE(..., COSINE)`. Only those go to the model, and the response names their lessons in `sources`. New
  lessons are added at the next question. After a change of the embedding model the lessons are embedded again,
  because vectors of two models cannot be compared.
