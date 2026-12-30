export interface AssignmentPage {
  id: number;
  cohortId: number;
  cohortName: string;
  cohortStatus: CohortStatus;
  courseId: number;
  courseTitle: string;
  instructorName: string;
  title: string;
  description: string;
  maxScore: number;
  dueAt: string;
  latePolicy: LatePolicy;
  penaltyPercent: number | null;
  file: StoredFile | null;
  canSubmit: boolean;
  mySubmission: Submission | null;
  stats: AssignmentStats | null;
  missing: string[] | null;
  submissions: SubmissionRow[] | null;
}

export interface SubmissionRow {
  id: number;
  student: Person;
  submittedAt: string;
  late: boolean;
  status: SubmissionStatus;
  finalScore: number | null;
  draftReady: boolean;
}

export interface Assignment {
  id: number;
  cohortId: number;
  title: string;
  description: string;
  maxScore: number;
  dueAt: string;
  latePolicy: LatePolicy;
  penaltyPercent: number | null;
}

export interface AssignmentStats {
  members: number;
  submitted: number;
  waiting: number;
  average: number | null;
  median: number | null;
  highest: number | null;
  highestName: string | null;
  lowest: number | null;
  lowestName: string | null;
}

export interface StudentAssignment {
  id: number;
  title: string;
  cohortId: number;
  cohortName: string;
  courseTitle: string;
  art: string;
  maxScore: number;
  dueAt: string;
  accessActive: boolean;
  submissionId: number | null;
  submissionStatus: SubmissionStatus | null;
  finalScore: number | null;
}

export interface Submission {
  id: number;
  assignmentId: number;
  studentId: number;
  studentName: string;
  content: string;
  submittedAt: string;
  late: boolean;
  status: SubmissionStatus;
  score: number | null;
  finalScore: number | null;
  feedback: string | null;
  aiFeedbackDraft: string | null;
  file: StoredFile | null;
}

export interface TeachingAssignment {
  id: number;
  title: string;
  cohortId: number;
  cohortName: string;
  courseTitle: string;
  art: string;
  maxScore: number;
  dueAt: string;
  stats: AssignmentStats;
}

export type LatePolicy = 'REJECT_LATE' | 'FIXED_PENALTY';

export type SubmissionStatus = 'SUBMITTED' | 'GRADED';

export interface Ask {
  answer: string;
}

export interface CourseAnswer {
  answer: string;
  sources: AnswerSource[];
}

export interface AnswerSource {
  lessonId: number;
  title: string;
}

export interface DraftSummary {
  total: number;
  succeeded: number;
  failed: number;
}

export interface AccessToken {
  accessToken: string;
  expiresIn: number;
}

export interface Login {
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
}

export interface Certificate {
  studentName: string;
  courseTitle: string;
  finalGrade: number;
  issuedAt: string;
}

export interface CloseCohort {
  cohortId: number;
  status: CohortStatus;
  passed: number;
  failed: number;
}

export interface MyCertificate {
  code: string;
  courseTitle: string;
  art: string;
  finalGrade: number;
  issuedAt: string;
}

export interface Chat {
  lastReadId: number;
  messages: ChatMessage[];
}

export interface ChatMessage {
  id: number;
  author: Person;
  content: string | null;
  file: StoredFile | null;
  replyTo: ChatQuote | null;
  reactions: ChatReaction[];
  createdAt: string;
}

export interface ChatQuote {
  id: number;
  authorId: number;
  authorName: string;
  text: string;
}

export interface ChatReaction {
  emoji: number;
  mine: boolean;
  names: string[];
}

export interface SharedFile {
  file: StoredFile;
  authorName: string;
  createdAt: string;
}

export interface Cohort {
  id: number;
  courseId: number;
  courseTitle: string;
  name: string;
  startDate: string;
  endDate: string;
  capacity: number;
  status: CohortStatus;
  meets: string | null;
}

export interface Group {
  id: number;
  courseId: number;
  courseTitle: string;
  art: string;
  name: string;
  meets: string | null;
  startDate: string;
  endDate: string;
  capacity: number;
  status: CohortStatus;
  instructor: Person;
  instructorEmail: string;
  students: number;
  taken: number;
  enrollmentId: number | null;
  enrollmentStatus: EnrollmentStatus | null;
  accessActive: boolean;
  unread: number;
  lastMessage: LastMessage | null;
  people: Person[] | null;
}

export interface LastMessage {
  authorId: number;
  authorName: string;
  text: string;
  createdAt: string;
}

export type CohortStatus = 'OPEN' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface Error {
  timestamp: string;
  status: number;
  code: string;
  message: string;
  path: string;
  fieldErrors: FieldError[];
}

export interface FieldError {
  field: string;
  message: string;
}

export interface CourseDetails {
  id: number;
  title: string;
  description: string;
  level: CourseLevel;
  status: CourseStatus;
  instructorId: number;
  instructorName: string;
  prerequisiteId: number | null;
  tags: string[];
  lessons: Lesson[];
  createdAt: string;
  updatedAt: string;
  learn: string[];
  cover: string | null;
  price: number;
  about: string | null;
  audience: string[];
  requirements: string[];
}

export interface CourseOverview {
  id: number;
  art: string;
  rating: number | null;
  students: number;
  saved: boolean;
  instructor: Person;
  instructorBio: string | null;
  prerequisite: CourseLink | null;
  prerequisiteGrade: number | null;
  next: CourseLink[];
  lessons: LessonOutline[];
  groups: GroupOffer[];
  reviews: Review[];
  enrolled: boolean;
  canReview: boolean;
}

export interface CourseLink {
  id: number;
  title: string;
}

export interface GroupOffer {
  id: number;
  name: string;
  meets: string | null;
  startDate: string;
  endDate: string;
  status: CohortStatus;
  taken: number;
  capacity: number;
  myStatus: EnrollmentStatus | null;
}

export interface CourseSummary {
  id: number;
  title: string;
  level: CourseLevel;
  instructorName: string;
  createdAt: string;
  instructorId: number;
  description: string;
  status: CourseStatus;
  art: string;
  tags: string[];
  lessons: number;
  minutes: number;
  rating: number | null;
  reviews: number;
  students: number;
  saved: boolean;
  prerequisiteId: number | null;
  open: boolean;
  price: number;
}

export interface Instructor {
  id: number;
  name: string;
  photoUrl: string | null;
  bio: string | null;
  rating: number | null;
  students: number;
  courses: CourseSummary[];
}

export interface Lesson {
  id: number;
  title: string;
  content: string;
  orderIndex: number;
  durationMinutes: number;
}

export interface Review {
  id: number;
  student: Person;
  rating: number;
  content: string;
  createdAt: string;
}

export interface TeachingHome {
  students: number;
  rating: number | null;
  toGrade: ToGrade[];
  toAnswer: ToAnswer[];
}

export interface ToGrade {
  submissionId: number;
  assignmentId: number;
  studentName: string;
  title: string;
  late: boolean;
}

export interface ToAnswer {
  lessonId: number;
  content: string;
  studentName: string;
  createdAt: string;
}

export type CourseLevel = 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';

export type CourseStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';

export interface Enrollment {
  id: number;
  cohortId: number;
  cohortName: string;
  courseTitle: string;
  status: EnrollmentStatus;
  enrolledAt: string;
}

export interface LeaderboardEntry {
  rank: number;
  studentName: string;
  finalGrade: number;
  me: boolean;
}

export interface LearningVideo {
  lessonId: number;
  title: string;
  minutes: number;
  courseId: number;
  courseTitle: string;
  art: string;
  youtubeId: string | null;
  driveId: string | null;
  done: boolean;
}

export interface LearningItem {
  enrollmentId: number;
  cohortId: number;
  cohortName: string;
  cohortStatus: CohortStatus;
  startDate: string;
  courseId: number;
  courseTitle: string;
  art: string;
  instructor: Person;
  status: EnrollmentStatus;
  accessActive: boolean;
  completed: number;
  lessons: number;
  progressPercent: number;
  nextLessonId: number | null;
  nextLessonTitle: string | null;
  finalGrade: number | null;
  certificateCode: string | null;
}

export interface LessonProgress {
  id: number;
  enrollmentId: number;
  lessonId: number;
  completedAt: string;
  progressPercent: number;
}

export interface MyEnrollment {
  id: number;
  cohortId: number;
  cohortName: string;
  courseId: number;
  courseTitle: string;
  status: EnrollmentStatus;
  progressPercent: number;
  finalGrade: number | null;
  enrolledAt: string;
}

export interface RosterEntry {
  enrollmentId: number;
  studentId: number;
  studentName: string;
  studentEmail: string;
  status: EnrollmentStatus;
  finalGrade: number | null;
  enrolledAt: string;
}

export interface StudentEntry {
  enrollmentId: number;
  student: Person;
  email: string;
  cohortId: number;
  cohortName: string;
  cohortStatus: CohortStatus;
  courseId: number;
  courseTitle: string;
  status: EnrollmentStatus;
  accessActive: boolean;
  completed: number;
  lessons: number;
  progressPercent: number;
  submitted: number;
  assignments: number;
  finalGrade: number | null;
}

export interface StudentPage {
  student: Person;
  email: string;
  phone: string | null;
  bio: string | null;
  enrollments: StudentEntry[];
  work: StudentWork[];
}

export interface StudentWork {
  submissionId: number;
  assignmentId: number;
  title: string;
  submittedAt: string;
  finalScore: number | null;
  maxScore: number;
}

export type EnrollmentStatus = 'ACTIVE' | 'WITHDRAWN' | 'PASSED' | 'FAILED';

export interface StoredFile {
  id: number;
  name: string;
  contentType: string;
  size: number;
  url: string;
}

export interface LessonOutline {
  id: number;
  title: string;
  minutes: number;
  video: boolean;
  files: number;
  questions: number;
  done: boolean;
}

export interface LessonPage {
  id: number;
  courseId: number;
  courseTitle: string;
  art: string;
  title: string;
  content: string;
  durationMinutes: number;
  video: StoredFile | null;
  youtubeId: string | null;
  driveId: string | null;
  files: StoredFile[];
  quiz: QuizQuestion[];
  attempt: QuizResult | null;
  note: string | null;
  posts: number;
  enrollmentId: number | null;
  manager: boolean;
  canComplete: boolean;
  outline: LessonOutline[];
}

export interface QuizQuestion {
  id: number;
  question: string;
  options: string[];
  answerIndex: number | null;
}

export interface QuizResult {
  answers: number[];
  right: boolean[];
  correct: number;
}

export interface Post {
  id: number;
  author: Person;
  instructor: boolean;
  content: string;
  createdAt: string;
  replies: Post[];
}

export interface Badges {
  notifications: number;
  assignments: number;
  groups: number;
  reports: number;
  payments: number;
}

export interface Notification {
  id: number;
  text: string;
  link: string;
  read: boolean;
  createdAt: string;
}

export type NotificationType = 'GRADE' | 'NEWS' | 'POST' | 'DUE' | 'CHAT' | 'OTHER';

export interface CohortReportRow {
  cohortId: number;
  courseTitle: string;
  cohortName: string;
  enrolledCount: number;
  passedCount: number;
  averageFinalGrade: number | null;
}

export interface Announcement {
  id: number;
  cohortId: number;
  courseTitle: string;
  author: Person;
  content: string;
  createdAt: string;
}

export interface LiveClass {
  id: number;
  cohortId: number;
  courseTitle: string;
  title: string;
  startsAt: string;
  url: string;
}

export type EventKind = 'LIVE' | 'DUE' | 'GROUP';

export interface ScheduleEvent {
  at: string;
  kind: EventKind;
  title: string;
  subtitle: string;
  allDay: boolean;
  url: string | null;
  link: string | null;
}

export type SupportStatus = 'WAITING' | 'ANSWERED' | 'SOLVED';

export interface Support {
  id: number;
  author: Person;
  recipient: Person | null;
  courseTitle: string | null;
  type: SupportType;
  subject: string;
  content: string;
  file: StoredFile | null;
  status: SupportStatus;
  waitingForMe: boolean;
  createdAt: string;
  replies: SupportReply[];
}

export interface SupportReply {
  id: number;
  author: Person;
  content: string;
  createdAt: string;
}

export interface Payment {
  id: number;
  student: Person;
  email: string;
  phone: string | null;
  cohortId: number;
  cohortName: string;
  courseId: number;
  courseTitle: string;
  amount: number;
  receipt: StoredFile;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
  reason: string | null;
  reviewedBy: string | null;
  createdAt: string;
  reviewedAt: string | null;
}

export interface Checkout {
  cohortId: number;
  cohortName: string;
  meets: string | null;
  startDate: string;
  courseId: number;
  courseTitle: string;
  amount: number;
  instructions: string | null;
  blocked: string | null;
  payment: Payment | null;
}

export type SupportType = 'LESSON' | 'GRADE' | 'GROUP' | 'TECH' | 'OTHER';

export interface EmailPreferences {
  grades: boolean;
  news: boolean;
  posts: boolean;
  due: boolean;
}

export interface Person {
  id: number;
  name: string;
  photoUrl: string | null;
}

export interface User {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
  role: Role;
  createdAt: string;
  status: AccountStatus;
  bio: string | null;
  photoUrl: string | null;
  emails: EmailPreferences;
}

export type AccountStatus = 'PENDING' | 'ACTIVE' | 'SUSPENDED';

export type Role = 'STUDENT' | 'INSTRUCTOR' | 'ADMIN';
