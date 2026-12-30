# Route LMS API Contract: Frontend Handoff

This describes the API that is **implemented today** in `lms-service`. The website in `route-lms-frontend` uses exactly these requests. How the backend works is in `BACKEND_SUMMARY`.

## 1. Connection and conventions

| Setting | Value |
|---|---|
| Local base URL | `http://localhost:8080` (the gateway) |
| Through the website | `http://localhost:4200`, which passes `/api` on to the gateway |
| API prefix | `/api/v1`. The paths below leave it out |
| Body | JSON, `Content-Type: application/json`, except the two uploads |
| Authentication | JWT in the header `Authorization: Bearer <accessToken>` |
| Interactive docs | `http://localhost:8080/swagger-ui.html` |
| Dates | `2027-01-12` for a day, `2027-01-12T19:00:00` for a time, in the server's time zone (Africa/Cairo) |
| Money | Egyptian pounds, at most 2 decimals |

Fields are in camelCase. Enum values are the exact uppercase names. A field without a value is `null`.

### Public endpoints

Everything else needs a token.

- `POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/forgot-password`, `/auth/reset-password`
- `GET /certificates/verify/{code}`
- `GET /files/{id}` with a signed link, and `GET /photos/{key}`

### Tokens

1. `POST /auth/login` returns `accessToken` (15 minutes), `refreshToken` (7 days) and `expiresIn` in seconds.
2. When a request returns `401`, call `POST /auth/refresh` once and repeat the request.
3. When the refresh also returns `401`, send the user to the login page.

Changing or resetting a password, logging out, or a suspended account cancels the refresh tokens.

### Roles

| Role | What it opens |
|---|---|
| `STUDENT` | Learning, enrolling, paying, submitting, asking the AI |
| `INSTRUCTOR` | Their own courses, groups, students, assignments and grades |
| `ADMIN` | Accounts, payments, the group report, and every course and group |

An instructor who registers starts with `status: PENDING` and can only use their own profile until an admin approves them. A resource that belongs to someone else returns `403` or `404`.

## 2. Common response shapes

### Page

`GET /courses`, `/admin/users` and `/admin/cohorts/{id}/enrollments` return pages. `page` starts at 0 and `size` is at most 50. Every other list is a plain array.

```json
{ "items": [], "page": 0, "size": 10, "totalItems": 0, "totalPages": 0 }
```

### Error

```json
{
  "timestamp": "2027-01-12T17:00:00Z",
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "The request is not valid",
  "path": "/api/v1/auth/register",
  "fieldErrors": [{ "field": "email", "message": "must be a well-formed email address" }]
}
```

`fieldErrors` is there only for `VALIDATION_FAILED`. Decide by `code`, and show `message` to the user. All codes are in section 6.

## 3. Enum values

| Enum | Values |
|---|---|
| `Role` | `STUDENT`, `INSTRUCTOR`, `ADMIN` |
| `AccountStatus` | `PENDING`, `ACTIVE`, `SUSPENDED` |
| `CourseLevel` | `BEGINNER`, `INTERMEDIATE`, `ADVANCED` |
| `CourseStatus` | `DRAFT`, `PUBLISHED`, `ARCHIVED` |
| `CohortStatus` | `OPEN`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED` |
| `EnrollmentStatus` | `ACTIVE`, `WITHDRAWN`, `PASSED`, `FAILED` |
| `LatePolicy` | `REJECT_LATE`, `FIXED_PENALTY` |
| `SubmissionStatus` | `SUBMITTED`, `GRADED` |
| `PaymentStatus` | `PENDING`, `APPROVED`, `REJECTED` |
| `SupportType` | `LESSON`, `GRADE`, `GROUP`, `TECH`, `OTHER` |
| Report `status` | `WAITING`, `ANSWERED`, `SOLVED` |
| Schedule `kind` | `LIVE`, `DUE`, `GROUP` |

A *cohort* in the API is a *group* on the website.

## 4. Endpoint catalog

"Instructor" means the instructor of that course. An admin can do the same unless the table says otherwise.

### Accounts

| Method and path | Access | Success |
|---|---|---|
| `POST /auth/register` | Public | `201 UserResponse` |
| `POST /auth/login` | Public | `200 LoginResponse` |
| `POST /auth/refresh` | Public | `200 AccessTokenResponse` |
| `POST /auth/logout` | Signed in | `204` |
| `POST /auth/forgot-password` | Public | `204`, also when nobody has this email |
| `POST /auth/reset-password` | Public | `204`. The link works once, for 30 minutes |
| `GET /users/me` | Signed in | `200 UserResponse` |
| `PUT /users/me` | Signed in | `200 UserResponse` |
| `PUT /users/me/photo` | Signed in | `200 UserResponse`. Multipart field `file`, JPG or PNG |
| `PUT /users/me/password` | Signed in | `204` |
| `PUT /users/me/emails` | Signed in | `200 UserResponse` |

Register a student:

```json
{ "fullName": "Example Student", "email": "student@example.com", "password": "Example2027", "phone": "01012345678" }
```

A password has at least 8 characters, with a letter and a digit. `phone` is optional and Egyptian; `+20` and `0020` are accepted and saved as `01…`. For an instructor, add `"teacher": true` and a `bio` of 20 to 300 characters. Nobody can register as an admin.

Login response:

```json
{ "accessToken": "<JWT>", "refreshToken": "<token>", "expiresIn": 900 }
```

### Courses

| Method and path | Access | Success |
|---|---|---|
| `GET /courses` | Signed in | `200` page of `CourseSummaryResponse`, published courses only |
| `GET /courses/{id}` | Signed in | `200 CourseDetailsResponse` |
| `GET /courses/{id}/overview` | Signed in | `200 CourseOverviewResponse`: groups, reviews and instructor |
| `POST /courses` | Instructor | `201 CourseDetailsResponse`, a draft |
| `PUT /courses/{id}` | Instructor | `200 CourseDetailsResponse` |
| `PATCH /courses/{id}/publish` | Instructor | `200`. The draft needs a lesson |
| `PATCH /courses/{id}/archive` | Instructor | `200` |
| `POST /courses/{id}/reviews` | `STUDENT` who finished the course | `201 ReviewResponse` |
| `PUT /courses/{id}/saved` | `STUDENT` | `204` |
| `DELETE /courses/{id}/saved` | `STUDENT` | `204` |
| `GET /instructors/{id}` | Signed in | `200 InstructorResponse` |
| `GET /teaching/courses` | `INSTRUCTOR` | `200`, array of their courses |
| `GET /teaching/home` | `INSTRUCTOR` | `200 TeachingHomeResponse` |
| `GET /admin/courses` | `ADMIN` | `200`, array of every course |

Filters of `GET /courses`: `q` (title or description), `level`, `tag`, `saved=true`, `sort` (`newest`, `rating` or `title`), `page` and `size` (10 by default).

`PUT /courses/{id}` replaces everything, so send all fields. A `price` of 0 is a free course. Lesson text is `null` in `GET /courses/{id}` for a reader who is not in the course.

### Lessons

| Method and path | Access | Success |
|---|---|---|
| `GET /lessons/{id}` | Students of the course, instructor | `200 LessonPageResponse` |
| `POST /courses/{id}/lessons` | Instructor | `201 LessonResponse` |
| `PUT /lessons/{id}` | Instructor | `204` |
| `DELETE /lessons/{id}` | Instructor | `204` |
| `PUT /courses/{id}/lesson-order` | Instructor | `204`. Send every lesson id once |
| `PUT /lessons/{id}/video` | Instructor | `204` |
| `POST /lessons/{id}/files` | Instructor | `204` |
| `DELETE /lessons/{id}/files/{fileId}` | Instructor | `204` |
| `POST /lessons/{id}/quiz-questions` | Instructor | `204`. Clears earlier answers |
| `DELETE /quiz-questions/{id}` | Instructor | `204`. Clears earlier answers |
| `POST /lessons/{id}/quiz-attempts` | `STUDENT` of the course | `200 QuizResult` |
| `PUT /lessons/{id}/note` | Who can read the lesson | `204`. The note is private |
| `GET /lessons/{id}/posts` | Who can read the lesson | `200`, array of `PostResponse` |
| `POST /lessons/{id}/posts` | Who can read the lesson | `201 PostResponse` |
| `POST /posts/{id}/replies` | Who can read the lesson | `201 PostResponse` |
| `POST /enrollments/{id}/lessons/{lessonId}/complete` | The enrolled student | `200 LessonProgressResponse`. Safe to repeat |

A video is one of three, and an empty body removes it:

```json
{ "fileId": 12 }
```

```json
{ "link": "https://drive.google.com/file/d/<id>/view" }
```

`link` takes one YouTube or Google Drive video. The lesson then returns `youtubeId` or `driveId`; an uploaded video is in `video.url`. A Drive file must be shared with anyone who has the link.

### Groups and enrollment

| Method and path | Access | Success |
|---|---|---|
| `GET /cohorts` | Signed in | `200`, array of `GroupResponse`: the groups this user is part of |
| `GET /cohorts/{id}` | Members, instructor | `200 GroupResponse` |
| `POST /cohorts` | Instructor | `201 CohortResponse`. The course must be published |
| `PATCH /cohorts/{id}/status` | Instructor | `200`. `IN_PROGRESS` starts it, `CANCELLED` cancels it |
| `POST /cohorts/{id}/close` | Instructor | `200 CloseCohortResponse`: final grades and certificates |
| `POST /admin/cohorts` | `ADMIN` | `201 CohortResponse` |
| `PATCH /admin/cohorts/{id}/status` | `ADMIN` | `200 CohortResponse` |
| `POST /admin/cohorts/{id}/close` | `ADMIN` | `200 CloseCohortResponse` |
| `GET /admin/cohorts/{id}/enrollments` | Instructor | `200` page of `RosterEntryResponse` |
| `POST /cohorts/{id}/enrollments` | `STUDENT` | `201 EnrollmentResponse`. Free courses only |
| `DELETE /enrollments/{id}` | The enrolled student | `204`, withdraws |
| `GET /enrollments/me` | `STUDENT` | `200`, array of `MyEnrollmentResponse` |
| `GET /learning` | `STUDENT` | `200`, array of `LearningItem`: progress and next lesson |
| `GET /learning/videos` | `STUDENT` | `200`, array of `LearningVideo` |
| `GET /students` | `INSTRUCTOR` | `200`, array of `StudentEntry` |
| `GET /students/{id}` | `INSTRUCTOR` of the student | `200 StudentPageResponse` |
| `GET /cohorts/{id}/students` | Instructor | `200`, array of `StudentEntry` |
| `POST /cohorts/{id}/students` | Instructor | `201 StudentEntry`. Adds a registered student by email |
| `POST /enrollments/{id}/remove` | Instructor | `204` |
| `PATCH /enrollments/{id}/access` | Instructor | `200 StudentEntry`. `active: false` pauses the student |
| `GET /cohorts/{id}/leaderboard` | Members, instructor | `200`, top 10. Empty until the group is closed |

### Payments

| Method and path | Access | Success |
|---|---|---|
| `GET /cohorts/{id}/checkout` | `STUDENT` | `200 CheckoutResponse` |
| `POST /cohorts/{id}/payments` | `STUDENT` | `201 PaymentResponse` |
| `GET /payments` | `STUDENT`, `ADMIN` | `200`, array of `PaymentResponse`: their own, or for an admin all waiting ones and the last 100 checked |
| `POST /payments/{id}/approve` | `ADMIN` | `200 PaymentResponse`. Enrolls the student |
| `POST /payments/{id}/reject` | `ADMIN` | `200 PaymentResponse` |
| `GET /admin/payment-settings` | `ADMIN` | `200 PaymentSettingsResponse` |
| `PUT /admin/payment-settings` | `ADMIN` | `200 PaymentSettingsResponse` |

The order for a paid course:

1. Read `checkout`. If `blocked` has a text, show it and do not ask for money.
2. Show `amount` and `instructions`. The student transfers the money outside the website.
3. Upload the picture of the receipt with `POST /files`, then send its id: `{ "fileId": 12 }`. JPG, PNG or WebP.
4. An admin approves it, or rejects it with `{ "reason": "Wrong amount" }`. A rejected student can send another one.

An instructor never sees payments.

### Assignments and grades

| Method and path | Access | Success |
|---|---|---|
| `GET /assignments/mine` | `STUDENT` | `200`, array of `StudentAssignment` |
| `GET /teaching/assignments` | `INSTRUCTOR` | `200`, array of `TeachingAssignment` |
| `GET /assignments/{id}` | Members, instructor | `200 AssignmentPageResponse` |
| `POST /cohorts/{id}/assignments` | `INSTRUCTOR` of the course | `201 AssignmentResponse` |
| `POST /assignments/{id}/submissions` | `STUDENT`, active in the group | `201 SubmissionResponse`. Once only |
| `GET /submissions/{id}` | Its student, instructor | `200 SubmissionResponse` |
| `PUT /submissions/{id}/grade` | `INSTRUCTOR` of the course | `200 SubmissionResponse` |

With `FIXED_PENALTY`, late work loses `penaltyPercent` of its score. `score` is what the instructor gave, and `finalScore` is after the penalty. In `AssignmentPageResponse`, a student gets `mySubmission`; an instructor gets `stats`, `missing` and `submissions`. `aiFeedbackDraft` is `null` for students.

### Certificates and the report

| Method and path | Access | Success |
|---|---|---|
| `GET /certificates/mine` | `STUDENT` | `200`, array of `MyCertificateResponse` |
| `GET /certificates/verify/{code}` | Public | `200 CertificateResponse` |
| `GET /admin/reports/cohorts` | `ADMIN` | `200`, array of `CohortReportRow`. Filter: `minEnrollments` |

### AI assistant

| Method and path | Access | Success |
|---|---|---|
| `POST /lessons/{id}/ask` | `STUDENT` of the course | `200 AskResponse` |
| `POST /courses/{id}/ask` | `STUDENT` of the course | `200 CourseAnswerResponse`, with the lessons it used |
| `POST /assignments/{id}/ai-feedback` | `INSTRUCTOR` of the course | `200 DraftSummaryResponse` |

A student has 10 questions an hour for both together, then `429 RATE_LIMIT_EXCEEDED`. An answer can take 20 seconds. When the AI is down the answer is `503 ASSISTANT_UNAVAILABLE`, and the rest of the website keeps working.

### Group chat

| Method and path | Access | Success |
|---|---|---|
| `GET /cohorts/{id}/messages` | Members, instructor | `200 ChatResponse`, the last 200 messages |
| `POST /cohorts/{id}/messages` | Members, instructor | `201 Message` |
| `POST /cohorts/{id}/messages/seen` | Members, instructor | `204` |
| `GET /cohorts/{id}/files` | Members, instructor | `200`, array of `SharedFileResponse` |
| `DELETE /messages/{id}` | Its author, instructor | `204` |
| `POST /messages/{id}/reactions/{emoji}` | Members, instructor | `204`. `emoji` is 0 to 3. Sending it again removes it |

There is no WebSocket: the website asks for new messages every few seconds.

### Schedule and announcements

| Method and path | Access | Success |
|---|---|---|
| `GET /schedule` | Signed in | `200`, array of `ScheduleEvent` |
| `GET /announcements` | Signed in | `200`, array of `AnnouncementResponse` |
| `GET /cohorts/{id}/announcements` | Members, instructor | `200`, array of `AnnouncementResponse` |
| `POST /cohorts/{id}/announcements` | Instructor | `201 AnnouncementResponse` |
| `GET /cohorts/{id}/live-classes` | Members, instructor | `200`, array of `LiveClassResponse` |
| `POST /cohorts/{id}/live-classes` | Instructor | `201 LiveClassResponse` |
| `DELETE /live-classes/{id}` | Instructor | `204` |

### Reports to the instructor or the administration

| Method and path | Access | Success |
|---|---|---|
| `GET /reports` | Signed in | `200`, array of `SupportResponse`: sent by a student, or received |
| `GET /reports/{id}` | Its two sides | `200 SupportResponse` |
| `POST /reports` | `STUDENT` | `201 SupportResponse` |
| `POST /reports/{id}/replies` | Its two sides | `201 SupportResponse` |
| `POST /reports/{id}/solve` | Its two sides | `200 SupportResponse` |

With a `cohortId` the report goes to the instructor of that group. Without it, it goes to the administration.

### Notifications

| Method and path | Access | Success |
|---|---|---|
| `GET /notifications` | Signed in | `200`, the last 50. `link` is a path on the website |
| `POST /notifications/{id}/read` | Its owner | `204` |
| `POST /notifications/read-all` | Signed in | `204` |
| `GET /badges` | Signed in | `200 BadgesResponse`, the numbers in the menu |

### Files

| Method and path | Access | Success |
|---|---|---|
| `POST /files` | Signed in | `201 FileResponse`. Multipart field `file` |
| `GET /files/{id}` | Anyone with the signed link | The file. Add `&download=true` to download it |
| `GET /photos/{key}` | Public | A profile photo |

Files are up to 20 MB, and videos from staff up to 500 MB. Upload first, then send the returned `id` where it belongs. `FileResponse.url` is signed and expires after 6 to 12 hours, so do not store it.

### Accounts, for admins

| Method and path | Access | Success |
|---|---|---|
| `GET /admin/users` | `ADMIN` | `200` page of `UserResponse`. Filters: `q`, `role`, `status`, `page`, `size` (20 by default) |
| `POST /admin/users` | `ADMIN` | `201 UserResponse`, an instructor |
| `PATCH /admin/users/{id}/status` | `ADMIN` | `200 UserResponse`. Approve, suspend or restore |
| `DELETE /admin/users/{id}/application` | `ADMIN` | `204`. Declines an instructor who is waiting |

Without `status`, `GET /admin/users` leaves out accounts that wait for approval.

## 5. Request bodies and response types

### Request bodies

#### AccessRequest

| Field | Type | Rules |
|---|---|---|
| `active` | boolean | required |

#### AccountStatusRequest

| Field | Type | Rules |
|---|---|---|
| `status` | `AccountStatus` | required |

#### AddFilesRequest

| Field | Type | Rules |
|---|---|---|
| `fileIds` | array of number | required, up to 20 items |

#### AddStudentRequest

| Field | Type | Rules |
|---|---|---|
| `email` | string | required, an email |

#### AskRequest

| Field | Type | Rules |
|---|---|---|
| `question` | string | required, up to 1000 characters |

#### ChangeCohortStatusRequest

| Field | Type | Rules |
|---|---|---|
| `status` | `CohortStatus` | required |

#### ChangePasswordRequest

| Field | Type | Rules |
|---|---|---|
| `currentPassword` | string | required |
| `newPassword` | string | required, 8 or more characters with a letter and a digit |

#### CourseRequest

| Field | Type | Rules |
|---|---|---|
| `title` | string | required, 3 to 150 characters |
| `description` | string | required |
| `level` | `CourseLevel` | required |
| `prerequisiteId` | number | optional |
| `tags` | array of string | up to 20 items, each up to 50 characters |
| `learn` | array of string | up to 8 items, each up to 200 characters |
| `cover` | string | a cover name from the course form |
| `price` | number | 0 to 100000, up to 2 decimals |
| `about` | string | up to 5000 characters |
| `audience` | array of string | up to 8 items, each up to 200 characters |
| `requirements` | array of string | up to 8 items, each up to 200 characters |

#### CreateAssignmentRequest

| Field | Type | Rules |
|---|---|---|
| `title` | string | required, up to 200 characters |
| `description` | string | required |
| `maxScore` | number | required, 1 to 999 |
| `dueAt` | date and time | required |
| `latePolicy` | `LatePolicy` | required |
| `penaltyPercent` | number | 0 to 50 |
| `fileId` | number | optional |

`penaltyPercent` is required with `FIXED_PENALTY`.

#### CreateCohortRequest

| Field | Type | Rules |
|---|---|---|
| `courseId` | number | required |
| `name` | string | required, up to 150 characters |
| `startDate` | date | required |
| `endDate` | date | required |
| `capacity` | number | required, 1 to 200 |
| `meets` | string | up to 150 characters |

`endDate` must be after `startDate`.

#### CreateUserRequest

| Field | Type | Rules |
|---|---|---|
| `fullName` | string | required, 3 to 100 characters |
| `email` | string | required, up to 255 characters, an email |
| `password` | string | required, 8 or more characters with a letter and a digit |
| `phone` | string | an Egyptian mobile number |

#### ForgotPasswordRequest

| Field | Type | Rules |
|---|---|---|
| `email` | string | required, an email |

#### GradeRequest

| Field | Type | Rules |
|---|---|---|
| `score` | number | required, 0 or more, up to 2 decimals |
| `feedback` | string | required |

#### LessonOrderRequest

| Field | Type | Rules |
|---|---|---|
| `lessonIds` | array of number | required |

#### LessonRequest

| Field | Type | Rules |
|---|---|---|
| `title` | string | required, up to 200 characters |
| `content` | string | required |
| `orderIndex` | number | required, at least 1 |
| `durationMinutes` | number | required, at least 1 |

#### LiveClassRequest

| Field | Type | Rules |
|---|---|---|
| `title` | string | required, up to 200 characters |
| `startsAt` | date and time | required, in the future |
| `url` | string | required, up to 500 characters, starts with `https://` |

#### LoginRequest

| Field | Type | Rules |
|---|---|---|
| `email` | string | required |
| `password` | string | required |

#### NoteRequest

| Field | Type | Rules |
|---|---|---|
| `content` | string | up to 20000 characters |

#### PaymentRequest

| Field | Type | Rules |
|---|---|---|
| `fileId` | number | required |

#### PaymentSettingsRequest

| Field | Type | Rules |
|---|---|---|
| `instructions` | string | required, up to 1000 characters |

#### ProfileRequest

| Field | Type | Rules |
|---|---|---|
| `fullName` | string | required, 3 to 100 characters |
| `email` | string | required, up to 255 characters, an email |
| `phone` | string | an Egyptian mobile number |
| `bio` | string | up to 300 characters |

#### QuizAnswersRequest

| Field | Type | Rules |
|---|---|---|
| `answers` | array of number | required, up to 100 items |

One option index for each question, in order.

#### QuizQuestionRequest

| Field | Type | Rules |
|---|---|---|
| `question` | string | required, up to 500 characters |
| `options` | array of string | required, 2 to 4 items, each up to 300 characters |
| `answerIndex` | number | required, at least 0 |

`answerIndex` starts at 0 and points to one of the options.

#### RefreshRequest

| Field | Type | Rules |
|---|---|---|
| `refreshToken` | string | required |

#### RegisterRequest

| Field | Type | Rules |
|---|---|---|
| `fullName` | string | required, 3 to 100 characters |
| `email` | string | required, up to 255 characters, an email |
| `password` | string | required, 8 or more characters with a letter and a digit |
| `phone` | string | an Egyptian mobile number |
| `teacher` | boolean | optional |
| `bio` | string | up to 300 characters |

#### RejectRequest

| Field | Type | Rules |
|---|---|---|
| `reason` | string | required, up to 300 characters |

#### ReplyRequest

| Field | Type | Rules |
|---|---|---|
| `content` | string | required, up to 2000 characters |

#### ResetPasswordRequest

| Field | Type | Rules |
|---|---|---|
| `token` | string | required |
| `password` | string | required, 8 or more characters with a letter and a digit |

#### ReviewRequest

| Field | Type | Rules |
|---|---|---|
| `rating` | number | required, 1 to 5 |
| `content` | string | required, up to 500 characters |

#### SendMessageRequest

| Field | Type | Rules |
|---|---|---|
| `content` | string | up to 2000 characters |
| `fileId` | number | optional |
| `replyToId` | number | optional |

Send `content`, `fileId` or both.

#### SubmitRequest

| Field | Type | Rules |
|---|---|---|
| `content` | string | optional |
| `fileId` | number | optional |

Send `content`, `fileId` or both.

#### SupportRequest

| Field | Type | Rules |
|---|---|---|
| `cohortId` | number | optional |
| `type` | `SupportType` | required |
| `subject` | string | required, up to 120 characters |
| `content` | string | required, 10 to 2000 characters |
| `fileId` | number | optional |

#### TextRequest

| Field | Type | Rules |
|---|---|---|
| `content` | string | required, up to 1000 characters |

#### UpdateLessonRequest

| Field | Type | Rules |
|---|---|---|
| `title` | string | required, up to 200 characters |
| `content` | string | required |
| `durationMinutes` | number | required, at least 1 |

#### VideoRequest

| Field | Type | Rules |
|---|---|---|
| `fileId` | number | optional |
| `link` | string | up to 300 characters |

Send one of them, or neither to remove the video.

#### EmailPreferences

| Field | Type | Rules |
|---|---|---|
| `grades` | boolean | required |
| `news` | boolean | required |
| `posts` | boolean | required |
| `due` | boolean | required |

### Response types

| Type | Fields |
|---|---|
| `AccessTokenResponse` | `accessToken` string, `expiresIn` number |
| `AnnouncementResponse` | `id` number, `cohortId` number, `courseTitle` string, `author` `PersonResponse`, `content` string, `createdAt` date and time |
| `AskResponse` | `answer` string |
| `AssignmentPageResponse` | `id` number, `cohortId` number, `cohortName` string, `cohortStatus` `CohortStatus`, `courseId` number, `courseTitle` string, `instructorName` string, `title` string, `description` string, `maxScore` number, `dueAt` date and time, `latePolicy` `LatePolicy`, `penaltyPercent` number, `file` `FileResponse`, `canSubmit` boolean, `mySubmission` `SubmissionResponse`, `stats` `AssignmentStats`, `missing` array of string, `submissions` array of `SubmissionRow` |
| `AssignmentResponse` | `id` number, `cohortId` number, `title` string, `description` string, `maxScore` number, `dueAt` date and time, `latePolicy` `LatePolicy`, `penaltyPercent` number |
| `AssignmentStats` | `members` number, `submitted` number, `waiting` number, `average` number, `median` number, `highest` number, `highestName` string, `lowest` number, `lowestName` string |
| `BadgesResponse` | `notifications` number, `assignments` number, `groups` number, `reports` number, `payments` number |
| `CertificateResponse` | `studentName` string, `courseTitle` string, `finalGrade` number, `issuedAt` date and time |
| `ChatResponse` | `lastReadId` number, `messages` array of `Message` |
| `CheckoutResponse` | `cohortId` number, `cohortName` string, `meets` string, `startDate` date, `courseId` number, `courseTitle` string, `amount` number, `instructions` string, `blocked` string, `payment` `PaymentResponse` |
| `CloseCohortResponse` | `cohortId` number, `status` `CohortStatus`, `passed` number, `failed` number |
| `CohortReportRow` | `cohortId` number, `courseTitle` string, `cohortName` string, `enrolledCount` number, `passedCount` number, `averageFinalGrade` number |
| `CohortResponse` | `id` number, `courseId` number, `courseTitle` string, `name` string, `startDate` date, `endDate` date, `capacity` number, `status` `CohortStatus`, `meets` string |
| `CourseAnswerResponse` | `answer` string, `sources` array of `Source` |
| `CourseDetailsResponse` | `id` number, `title` string, `description` string, `level` `CourseLevel`, `status` `CourseStatus`, `instructorId` number, `instructorName` string, `prerequisiteId` number, `tags` array of string, `lessons` array of `LessonResponse`, `createdAt` date and time, `updatedAt` date and time, `learn` array of string, `cover` string, `price` number, `about` string, `audience` array of string, `requirements` array of string |
| `CourseLink` | `id` number, `title` string |
| `CourseOverviewResponse` | `id` number, `art` string, `rating` number, `students` number, `saved` boolean, `instructor` `PersonResponse`, `instructorBio` string, `prerequisite` `CourseLink`, `prerequisiteGrade` number, `next` array of `CourseLink`, `lessons` array of `LessonOutline`, `groups` array of `GroupOffer`, `reviews` array of `ReviewResponse`, `enrolled` boolean, `canReview` boolean |
| `CourseSummaryResponse` | `id` number, `title` string, `level` `CourseLevel`, `instructorName` string, `createdAt` date and time, `instructorId` number, `description` string, `status` `CourseStatus`, `art` string, `tags` array of string, `lessons` number, `minutes` number, `rating` number, `reviews` number, `students` number, `saved` boolean, `prerequisiteId` number, `open` boolean, `price` number |
| `DraftSummaryResponse` | `total` number, `succeeded` number, `failed` number |
| `EnrollmentResponse` | `id` number, `cohortId` number, `cohortName` string, `courseTitle` string, `status` `EnrollmentStatus`, `enrolledAt` date and time |
| `FileResponse` | `id` number, `name` string, `contentType` string, `size` number, `url` string |
| `GroupOffer` | `id` number, `name` string, `meets` string, `startDate` date, `endDate` date, `status` `CohortStatus`, `taken` number, `capacity` number, `myStatus` `EnrollmentStatus` |
| `GroupResponse` | `id` number, `courseId` number, `courseTitle` string, `art` string, `name` string, `meets` string, `startDate` date, `endDate` date, `capacity` number, `status` `CohortStatus`, `instructor` `PersonResponse`, `instructorEmail` string, `students` number, `taken` number, `enrollmentId` number, `enrollmentStatus` `EnrollmentStatus`, `accessActive` boolean, `unread` number, `lastMessage` `LastMessage`, `people` array of `PersonResponse` |
| `InstructorResponse` | `id` number, `name` string, `photoUrl` string, `bio` string, `rating` number, `students` number, `courses` array of `CourseSummaryResponse` |
| `LastMessage` | `authorId` number, `authorName` string, `text` string, `createdAt` date and time |
| `LeaderboardEntry` | `rank` number, `studentName` string, `finalGrade` number, `me` boolean |
| `LearningItem` | `enrollmentId` number, `cohortId` number, `cohortName` string, `cohortStatus` `CohortStatus`, `startDate` date, `courseId` number, `courseTitle` string, `art` string, `instructor` `PersonResponse`, `status` `EnrollmentStatus`, `accessActive` boolean, `completed` number, `lessons` number, `progressPercent` number, `nextLessonId` number, `nextLessonTitle` string, `finalGrade` number, `certificateCode` string |
| `LearningVideo` | `lessonId` number, `title` string, `minutes` number, `courseId` number, `courseTitle` string, `art` string, `youtubeId` string, `driveId` string, `done` boolean |
| `LessonOutline` | `id` number, `title` string, `minutes` number, `video` boolean, `files` number, `questions` number, `done` boolean |
| `LessonPageResponse` | `id` number, `courseId` number, `courseTitle` string, `art` string, `title` string, `content` string, `durationMinutes` number, `video` `FileResponse`, `youtubeId` string, `driveId` string, `files` array of `FileResponse`, `quiz` array of `Question`, `attempt` `QuizResult`, `note` string, `posts` number, `enrollmentId` number, `manager` boolean, `canComplete` boolean, `outline` array of `LessonOutline` |
| `LessonProgressResponse` | `id` number, `enrollmentId` number, `lessonId` number, `completedAt` date and time, `progressPercent` number |
| `LessonResponse` | `id` number, `title` string, `content` string, `orderIndex` number, `durationMinutes` number |
| `LiveClassResponse` | `id` number, `cohortId` number, `courseTitle` string, `title` string, `startsAt` date and time, `url` string |
| `LoginResponse` | `accessToken` string, `refreshToken` string, `expiresIn` number |
| `Message` | `id` number, `author` `PersonResponse`, `content` string, `file` `FileResponse`, `replyTo` `Quote`, `reactions` array of `Reaction`, `createdAt` date and time |
| `MyCertificateResponse` | `code` string, `courseTitle` string, `art` string, `finalGrade` number, `issuedAt` date and time |
| `MyEnrollmentResponse` | `id` number, `cohortId` number, `cohortName` string, `courseId` number, `courseTitle` string, `status` `EnrollmentStatus`, `progressPercent` number, `finalGrade` number, `enrolledAt` date and time |
| `NotificationResponse` | `id` number, `text` string, `link` string, `read` boolean, `createdAt` date and time |
| `PaymentResponse` | `id` number, `student` `PersonResponse`, `email` string, `phone` string, `cohortId` number, `cohortName` string, `courseId` number, `courseTitle` string, `amount` number, `receipt` `FileResponse`, `status` `PaymentStatus`, `reason` string, `reviewedBy` string, `createdAt` date and time, `reviewedAt` date and time |
| `PaymentSettingsResponse` | `instructions` string |
| `PersonResponse` | `id` number, `name` string, `photoUrl` string |
| `PostResponse` | `id` number, `author` `PersonResponse`, `instructor` boolean, `content` string, `createdAt` date and time, `replies` array of `PostResponse` |
| `Question` | `id` number, `question` string, `options` array of string, `answerIndex` number |
| `QuizResult` | `answers` array of number, `right` array of boolean, `correct` number |
| `Quote` | `id` number, `authorId` number, `authorName` string, `text` string |
| `Reaction` | `emoji` number, `mine` boolean, `names` array of string |
| `Reply` | `id` number, `author` `PersonResponse`, `content` string, `createdAt` date and time |
| `ReviewResponse` | `id` number, `student` `PersonResponse`, `rating` number, `content` string, `createdAt` date and time |
| `RosterEntryResponse` | `enrollmentId` number, `studentId` number, `studentName` string, `studentEmail` string, `status` `EnrollmentStatus`, `finalGrade` number, `enrolledAt` date and time |
| `ScheduleEvent` | `at` date and time, `kind` `Kind`, `title` string, `subtitle` string, `allDay` boolean, `url` string, `link` string |
| `SharedFileResponse` | `file` `FileResponse`, `authorName` string, `createdAt` date and time |
| `Source` | `lessonId` number, `title` string |
| `StudentAssignment` | `id` number, `title` string, `cohortId` number, `cohortName` string, `courseTitle` string, `art` string, `maxScore` number, `dueAt` date and time, `accessActive` boolean, `submissionId` number, `submissionStatus` `SubmissionStatus`, `finalScore` number |
| `StudentEntry` | `enrollmentId` number, `student` `PersonResponse`, `email` string, `cohortId` number, `cohortName` string, `cohortStatus` `CohortStatus`, `courseId` number, `courseTitle` string, `status` `EnrollmentStatus`, `accessActive` boolean, `completed` number, `lessons` number, `progressPercent` number, `submitted` number, `assignments` number, `finalGrade` number |
| `StudentPageResponse` | `student` `PersonResponse`, `email` string, `phone` string, `bio` string, `enrollments` array of `StudentEntry`, `work` array of `Work` |
| `SubmissionResponse` | `id` number, `assignmentId` number, `studentId` number, `studentName` string, `content` string, `submittedAt` date and time, `late` boolean, `status` `SubmissionStatus`, `score` number, `finalScore` number, `feedback` string, `aiFeedbackDraft` string, `file` `FileResponse` |
| `SubmissionRow` | `id` number, `student` `PersonResponse`, `submittedAt` date and time, `late` boolean, `status` `SubmissionStatus`, `finalScore` number, `draftReady` boolean |
| `SupportResponse` | `id` number, `author` `PersonResponse`, `recipient` `PersonResponse`, `courseTitle` string, `type` `SupportType`, `subject` string, `content` string, `file` `FileResponse`, `status` `Status`, `waitingForMe` boolean, `createdAt` date and time, `replies` array of `Reply` |
| `TeachingAssignment` | `id` number, `title` string, `cohortId` number, `cohortName` string, `courseTitle` string, `art` string, `maxScore` number, `dueAt` date and time, `stats` `AssignmentStats` |
| `TeachingHomeResponse` | `students` number, `rating` number, `toGrade` array of `ToGrade`, `toAnswer` array of `ToAnswer` |
| `ToAnswer` | `lessonId` number, `content` string, `studentName` string, `createdAt` date and time |
| `ToGrade` | `submissionId` number, `assignmentId` number, `studentName` string, `title` string, `late` boolean |
| `UserResponse` | `id` number, `fullName` string, `email` string, `phone` string, `role` `Role`, `createdAt` date and time, `status` `AccountStatus`, `bio` string, `photoUrl` string, `emails` `EmailPreferences` |
| `Work` | `submissionId` number, `assignmentId` number, `title` string, `submittedAt` date and time, `finalScore` number, `maxScore` number |

## 6. Error codes

| Status | Meaning | `code` |
|---|---|---|
| `400` | The request is wrong | `MALFORMED_REQUEST`, `SCORE_TOO_HIGH`, `VALIDATION_FAILED` |
| `401` | Not signed in, or a wrong login | `INVALID_CREDENTIALS`, `INVALID_REFRESH_TOKEN`, `UNAUTHORIZED` |
| `402` | The course must be paid first | `PAYMENT_REQUIRED` |
| `403` | Not allowed | `ACCESS_PAUSED`, `ACCOUNT_SUSPENDED`, `FORBIDDEN`, `LINK_EXPIRED`, `NOT_ENROLLED` |
| `404` | Not found, or hidden from this user | `ASSIGNMENT_NOT_FOUND`, `CERTIFICATE_NOT_FOUND`, `COHORT_NOT_FOUND`, `COURSE_NOT_FOUND`, `ENROLLMENT_NOT_FOUND`, `FILE_NOT_FOUND`, `INSTRUCTOR_NOT_FOUND`, `LESSON_NOT_FOUND`, `LIVE_CLASS_NOT_FOUND`, `MESSAGE_NOT_FOUND`, `NOTIFICATION_NOT_FOUND`, `PAYMENT_NOT_FOUND`, `POST_NOT_FOUND`, `PREREQUISITE_NOT_FOUND`, `QUESTION_NOT_FOUND`, `REPORT_NOT_FOUND`, `STUDENT_NOT_FOUND`, `SUBMISSION_NOT_FOUND`, `USER_NOT_FOUND` |
| `409` | Conflicts with the current state | `ALREADY_ENROLLED`, `ALREADY_SUBMITTED`, `CANNOT_REVIEW`, `COHORT_COMPLETED`, `COHORT_ENDED`, `COHORT_FULL`, `COHORT_NOT_IN_PROGRESS`, `COHORT_NOT_OPEN`, `CONCURRENT_CHANGE`, `CONFLICT`, `COURSE_ARCHIVED`, `COURSE_IS_FREE`, `COURSE_NOT_DRAFT`, `COURSE_NOT_PUBLISHED`, `COURSE_TITLE_EXISTS`, `EMAIL_ALREADY_EXISTS`, `ENROLLMENT_NOT_ACTIVE`, `INVALID_STATUS_CHANGE`, `LAST_LESSON`, `LESSON_ORDER_EXISTS`, `NOT_PENDING`, `OWN_ACCOUNT`, `PAYMENT_NOT_READY`, `PAYMENT_PENDING`, `PAYMENT_REVIEWED` |
| `413` | The file is too big | `FILE_TOO_LARGE` |
| `422` | Understood, but a rule refuses it | `COURSE_HAS_NO_LESSONS`, `DEADLINE_PASSED`, `FILE_EMPTY`, `INVALID_LESSON_ORDER`, `INVALID_PHOTO`, `INVALID_RESET_LINK`, `INVALID_VIDEO_LINK`, `NOT_A_VIDEO`, `PREREQUISITE_CYCLE`, `PREREQUISITE_NOT_MET`, `QUIZ_CHANGED`, `RECEIPT_NOT_IMAGE`, `WRONG_PASSWORD` |
| `429` | Too many AI questions | `RATE_LIMIT_EXCEEDED` |
| `500` | A bug in the backend | `INTERNAL_ERROR` |
| `503` | The AI or the backend is not running | `ASSISTANT_UNAVAILABLE`, `LMS_UNAVAILABLE` |
