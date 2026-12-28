# Route LMS

Backend of a learning platform: courses, cohorts, enrollment, grading and certificates.

| Folder | Port | What it does |
|---|---|---|
| `lms-service` | 8080 | All business features |
| `assistant-service` | 8081 | AI assistant (only the empty project so far) |

The root `pom.xml` only builds both services together.

## Run it locally

You need JDK 21 and Oracle Database Free with an empty schema user.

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

The `lms-service` tests use the Oracle database from `.env` and roll back what they insert.

## Database

![ERD](docs/erd.png)

## Endpoints

| Method | Path | Role | Description |
|---|---|---|---|
| POST | `/api/v1/auth/register` | public | Create a student account |
| POST | `/api/v1/auth/login` | public | Get an access token (15 minutes) and a refresh token (7 days) |
| POST | `/api/v1/auth/refresh` | public | Get a new access token |
| POST | `/api/v1/auth/logout` | any user | Revoke the user's refresh tokens |
| GET | `/api/v1/users/me` | any user | The logged-in user's details |
| POST | `/api/v1/admin/users` | ADMIN | Create an instructor |
