# Route LMS

A learning platform for an academy. Students join groups, watch lessons, submit assignments and earn certificates. Instructors write courses and grade. Admins approve instructors and check payments. An AI assistant answers questions about the lessons.

![A course page on the website](docs/screenshots/course.png)

## Features

- **Students:** course catalog with prices and reviews, videos in the lesson, quizzes, private notes, assignments, progress, schedule, certificates.
- **Instructors:** courses with PDFs and uploaded, YouTube or Google Drive videos, groups, student status, grades with average, highest and lowest, live classes.
- **Admins:** approving instructors, accounts, transfer receipts, reports from students, results of every group.
- **Everyone:** group chat, notifications, profile, light and dark mode, desktop and phone.
- **AI:** answers about one lesson or the whole course, and feedback drafts for instructors.

## Folders

| Folder | What it is |
|---|---|
| `route-lms-frontend/` | Website: Angular 22 (port 4200) |
| `gateway-service/` | Entry point of the backend: Spring Cloud Gateway (port 8080 in Docker) |
| `lms-service/` | Backend: Spring Boot, Java 21 |
| `assistant-service/` | AI service: Spring AI with Google Gemini |
| `route-lms-ui/` | UI/UX design: a clickable prototype with sample data. Open `index.html` in a browser |
| `docs/` | Project documents, listed below |
| `postman/` | Postman collection and environment |

## Documents

| Document | What it covers |
|---|---|
| [Backend summary](docs/BACKEND_SUMMARY.md) ([PDF](docs/BACKEND_SUMMARY.pdf)) | How the backend works |
| [Frontend API contract](docs/FRONTEND_API_CONTRACT.md) ([PDF](docs/FRONTEND_API_CONTRACT.pdf)) | Every request and response |
| [AI summary](docs/AI_SUMMARY.md) ([PDF](docs/AI_SUMMARY.pdf)) | How the AI is connected and what it does |
| [Design notes](docs/DESIGN_NOTES.md) | Why the main parts work the way they do |
| [Database diagram](docs/erd.png) | The tables and how they connect |

## Architecture

```mermaid
flowchart LR
    user["Browser"]
    subgraph docker["Docker Compose"]
        web["frontend<br/>Angular on nginx"]
        gateway["gateway-service"]
        lms["lms-service"]
        assistant["assistant-service"]
        oracle[("Oracle 23ai")]
        redis[("Redis")]
        mail["MailHog"]
    end
    gemini["Google Gemini"]

    user -->|"port 4200"| web
    web -->|"/api"| gateway
    gateway --> lms
    lms --> oracle
    lms --> redis
    lms --> mail
    lms -->|"X-Internal-Key"| assistant
    assistant --> gemini
```

## Run with Docker

This needs only [Docker Desktop](https://www.docker.com/products/docker-desktop/), with about 4 GB of free memory. From the project folder:

1. Copy the settings file:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Open `.env` and fill these:

   | Variable | What to write |
   |---|---|
   | `LMS_DB_PASSWORD` | A new password for the database |
   | `LMS_JWT_SECRET` | A random text of at least 32 characters |
   | `ASSISTANT_INTERNAL_KEY` | Another random text |
   | `LMS_SEED_PASSWORD` | The password of the sample accounts: 8 or more characters, with a letter and a digit |
   | `GEMINI_API_KEY` | A key from https://aistudio.google.com/apikey. Without it `assistant-service` keeps restarting and everything else works |

   This prints a random text:

   ```powershell
   [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
   ```

3. Build and start everything. The first time downloads several gigabytes:

   ```powershell
   docker compose up -d --build
   ```

4. After a minute or two, open http://localhost:4200.

| Address | What it is |
|---|---|
| http://localhost:4200 | The website |
| http://localhost:8080/swagger-ui.html | The API, to try by hand |
| http://localhost:8025 | The emails that the system sent |

`docker compose down` stops everything and keeps the data. `docker compose down -v` also deletes the data.

### Sample accounts

| Role | Email |
|---|---|
| Admin | `admin@route.test` |
| Instructors | `mona@route.test`, `karim@route.test` |
| Students | `student1@route.test` to `student5@route.test` |

Their password is your `LMS_SEED_PASSWORD`. Before a student can pay for a course, sign in as the admin and write the transfer details under **Payments**.

## Run without Docker

You need Java 21, Node.js 24 and Oracle Database Free 23ai. Redis and a mail server are optional.

1. **Database.** As an administrator in `FREEPDB1`, create an empty user:

   ```sql
   CREATE USER ROUTE_LMS IDENTIFIED BY "<password>" DEFAULT TABLESPACE USERS QUOTA UNLIMITED ON USERS;
   GRANT CREATE SESSION, CREATE TABLE, CREATE VIEW, CREATE SEQUENCE TO ROUTE_LMS;
   ```

2. **Settings.** Fill `.env` as above, with the password of this user.

3. **Backend.** Run each service in its own terminal from the project folder, or from IntelliJ. The tables and the sample data are created by themselves.

   ```powershell
   .\mvnw.cmd -pl assistant-service spring-boot:run
   ```

   ```powershell
   .\mvnw.cmd -pl lms-service spring-boot:run
   ```

4. **Frontend.** In another terminal:

   ```powershell
   cd route-lms-frontend
   npm install
   npm start
   ```

   Then open http://localhost:4200. It sends `/api` to `http://localhost:8080`.

To work only on the website, keep the backend in Docker and stop its copy of the website first with `docker compose stop frontend`, because both use port 4200. Then do step 4.

## Tests

The backend tests need Docker running, and start their own database:

```powershell
.\mvnw.cmd test
```

```powershell
cd route-lms-frontend
npm test
```

## Settings

They are all in `.env.example`. Never commit `.env`.

| Variable | Meaning |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` adds sample data to an empty database. Use `prod` on a server |
| `LMS_DB_URL`, `LMS_DB_USERNAME`, `LMS_DB_PASSWORD` | The Oracle connection. Docker Compose sets the URL by itself |
| `LMS_REDIS_HOST`, `LMS_REDIS_PORT` | The Redis cache |
| `LMS_JWT_SECRET` | Signs the login tokens |
| `LMS_TIME_ZONE` | Docker only: the time zone of the due dates |
| `LMS_FRONTEND_URL`, `LMS_CORS_ORIGIN` | The address of the website, for links in emails and for CORS |
| `LMS_PUBLIC_URL` | The address of the API, for the certificate links in emails |
| `LMS_FILES_PATH` | Without Docker: where uploads are saved |
| `LMS_SEED_PASSWORD` | `dev` only: the password of the sample accounts |
| `LMS_ADMIN_EMAIL`, `LMS_ADMIN_PASSWORD` | `prod` only: the first admin, created when the database has none |
| `LMS_MAIL_HOST`, `LMS_MAIL_PORT`, `LMS_MAIL_AUTH`, `LMS_MAIL_USERNAME`, `LMS_MAIL_PASSWORD`, `LMS_MAIL_FROM` | Without Docker: the mail server |
| `ASSISTANT_INTERNAL_KEY`, `ASSISTANT_URL` | The secret and the address between the two services |
| `ASSISTANT_PROVIDER` | `google-genai` (Gemini) or `ollama` (a local model) |
| `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_EMBEDDING_MODEL` | Gemini |
| `OLLAMA_BASE_URL`, `OLLAMA_MODEL`, `OLLAMA_EMBEDDING_MODEL` | The local model |

## Postman

Import both files from `postman/`, choose the environment **Route LMS** and set `adminPassword` to your `LMS_SEED_PASSWORD`. Run the folders in order. They cover the main journey, from the admin to the certificate. The full list of requests is in the [API contract](docs/FRONTEND_API_CONTRACT.md).
