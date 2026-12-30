# Route LMS: Backend Summary

This describes the backend as it is **implemented today**. Every request and response is in `FRONTEND_API_CONTRACT`. The reasons behind the main decisions are in `DESIGN_NOTES`.

## 1. Basics

| Item | Value |
|---|---|
| Language and framework | Java 21 with Spring Boot 4 |
| Database | Oracle 23ai through Spring Data JPA / Hibernate |
| Cache | Redis, for course details |
| Local address | `http://localhost:8080` |
| Path prefix | `/api/v1` |
| Authentication | JWT: an access token for 15 minutes and a refresh token for 7 days |
| AI | A separate service that calls Google Gemini or a local Ollama model |

### How a request travels

```text
Angular  -->  gateway-service  -->  lms-service  -->  Oracle
                                        |
                                        +-->  Redis (course details)
                                        |
                                        +-->  assistant-service  -->  Gemini
                                        |
                                        +-->  mail server
```

| Service | Responsibility |
|---|---|
| `gateway-service` | The only entry point. Passes `/api` and Swagger on |
| `lms-service` | Every business feature, the database and the files |
| `assistant-service` | Builds the prompts and calls the AI model. It has no database |

`lms-service` has one package for each feature in `com.route.lms`, and each package has the same layers: `controller`, `service`, `repository`, `entity` and `dto`.

| Package | What it does |
|---|---|
| `auth`, `user` | Login, tokens, password reset, profiles, approving instructors |
| `course`, `lesson` | Courses, lessons, videos, files, quizzes, notes, questions, reviews |
| `cohort`, `enrollment` | Groups, seats, progress, the leaderboard |
| `payment` | Transfer receipts and their approval |
| `assignment`, `certificate` | Submissions, grades, closing a group, certificates |
| `assistant` | Questions to the AI, course search, feedback drafts |
| `chat`, `schedule`, `support`, `notification` | Group chat, live classes, announcements, reports, notifications |
| `file` | Uploads and signed links |
| `report` | The admin's group report, in plain SQL |
| `common` | Security, errors, settings and sample data |

## 2. Roles

| Role | What they can do |
|---|---|
| `STUDENT` | Join groups, pay, study, submit assignments, ask the AI, chat, send reports, get certificates |
| `INSTRUCTOR` | Write courses, upload videos and PDFs, open groups, manage their students, grade, reply to reports |
| `ADMIN` | Approve instructors, suspend accounts, check payments, answer reports, manage every course and group |

An instructor registers with a short bio and waits for an admin. Instructors only reach their own courses and students. The first admin of a real server comes from `LMS_ADMIN_EMAIL` and `LMS_ADMIN_PASSWORD`.

## 3. From enrolling to the certificate

| Step | Who | Result |
|---|---|---|
| Write a course with lessons and publish it | Instructor | Course `PUBLISHED` |
| Open a group with dates and a number of places | Instructor or admin | Group `OPEN` |
| Enroll in a free course, or pay for a paid one | Student | Enrollment `ACTIVE` |
| Start the group | Instructor or admin | Group `IN_PROGRESS`, enrollment closes |
| Study, submit assignments | Student | Progress and submissions |
| Grade | Instructor | Submission `GRADED` |
| Close the group | Instructor or admin | Group `COMPLETED`, enrollments `PASSED` or `FAILED` |

- A student needs a free place and must have passed the prerequisite course.
- The final grade comes from the assignments of the group. From 60 the student passes and gets a certificate with a code that anyone can check.
- Late work is refused or loses a percentage, as the assignment says.
- An instructor can pause a student. The student keeps the enrollment but cannot open the lessons until it is active again.

## 4. Payments

1. The admin writes where to transfer the money. Until then nobody can pay.
2. The student transfers the price outside the website and uploads a picture of the receipt.
3. The admin compares it with the account and approves or rejects it. Instructors do not see receipts.
4. Approving enrolls the student at once. Rejecting needs a reason, and the student can send another receipt.

A waiting receipt holds its place in the group. The backend does not check that the money arrived: the admin does. The amount is saved with the payment, so a later price change does not alter it.

## 5. Artificial intelligence

| Feature | Who | How it works |
|---|---|---|
| Ask about a lesson | Student | The lesson text and the question go to the model |
| Ask about the course | Student | Oracle finds the 5 closest lesson parts, and only those go to the model |
| Feedback drafts | Instructor | A draft for each ungraded submission. The instructor writes the final feedback and the grade |

The details are in `AI_SUMMARY`.

## 6. Security

- Passwords are stored with BCrypt. Refresh and reset tokens are stored as hashes.
- Rules are checked twice: the role in the controller, and the owner in the service.
- A reset link works once, for 30 minutes. A new password signs out the other devices.
- Files open only with a signed link that expires. Uploads other than images, PDFs and videos are always downloaded, never shown.
- `assistant-service` and Oracle have no open port, and the services share a secret key.
- Every error has the same shape, and unexpected ones hide their details.
- Secrets come from environment variables. None is in the code.

## 7. Database

The tables are created from `lms-service/src/main/resources/schema.sql` when the service starts. `SchemaUpgrade` adds columns that an older database does not have.

![Route LMS database diagram](erd.png)

| Tables | Contents |
|---|---|
| `users`, `refresh_tokens`, `password_resets` | Accounts and sign-in |
| `courses`, `tags`, `course_tags`, `course_reviews`, `saved_courses` | The catalog |
| `lessons`, `lesson_files`, `lesson_notes`, `lesson_posts` | Lessons, their files, private notes and questions |
| `quiz_questions`, `quiz_attempts` | Lesson quizzes |
| `lesson_chunks` | Parts of the lessons with their vectors, for the AI search |
| `cohorts`, `enrollments`, `lesson_progress` | Groups, their students and progress |
| `payments`, `payment_settings` | Receipts and the transfer details |
| `assignments`, `submissions`, `certificates` | Work, grades and certificates |
| `announcements`, `live_classes` | News and live classes of a group |
| `chat_messages`, `chat_reactions`, `chat_reads` | Group chat |
| `support_reports`, `support_replies` | Reports and their replies |
| `notifications` | Notifications |
| `stored_files` | The name, type and owner of each upload |

## 8. Files and videos

- Uploads are saved on disk under random names: the `lms-files` volume in Docker, or `LMS_FILES_PATH`. The database holds only their details.
- Files are up to 20 MB, and videos from instructors and admins up to 500 MB.
- A lesson video can also be a YouTube or Google Drive link. The website plays it in the lesson and links to the original.

## 9. Notifications and email

- Every important event creates a notification on the website, and some also send an email. Each user chooses which emails to get.
- A reminder goes out every day at 9:00 to students who did not submit work that is due the next day.
- Docker Compose uses MailHog, which catches the emails and shows them at `http://localhost:8025`. No real email leaves the computer.

## 10. Tests

`./mvnw test` runs the backend tests. Those of `lms-service` run against real Oracle and Redis containers, so Docker must be running. No test calls the AI model.

## 11. Limits

- Payment is by transfer and a manual check. There is no online payment.
- The chat asks for new messages every few seconds; it does not use WebSocket.
- Docker Compose sends email only to MailHog.
- A course has one instructor.
