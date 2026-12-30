# Route LMS: Design Notes

Why some parts of the backend work the way they do.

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
