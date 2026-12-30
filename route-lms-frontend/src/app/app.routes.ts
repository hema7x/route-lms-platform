import { Routes } from '@angular/router';
import { guest, only, signedIn, waiting } from './core/session';
import { NotFound } from './shared/blocks';

const gate = () => import('./pages/gate');
const courses = () => import('./pages/courses');
const teaching = () => import('./pages/teaching');
const account = () => import('./pages/account');
const admin = () => import('./pages/admin');
const reports = () => import('./pages/reports');
const payments = () => import('./pages/payments');
const certificates = () => import('./pages/certificates');
const students = () => import('./pages/students');
const groups = () => import('./pages/groups');
const tasks = () => import('./pages/student-assignments');
const grading = () => import('./pages/teaching-assignments');

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'home' },
  { path: 'login', title: 'Log in | Route LMS', canActivate: [guest], loadComponent: () => gate().then((m) => m.LoginPage) },
  { path: 'register', title: 'Register | Route LMS', canActivate: [guest], loadComponent: () => gate().then((m) => m.RegisterPage) },
  { path: 'forgot-password', title: 'Reset your password | Route LMS', canActivate: [guest], loadComponent: () => gate().then((m) => m.ForgotPasswordPage) },
  { path: 'reset-password', title: 'New password | Route LMS', loadComponent: () => gate().then((m) => m.ResetPasswordPage) },
  { path: 'application', title: 'Your application | Route LMS', canActivate: [signedIn, waiting], loadComponent: () => account().then((m) => m.ApplicationPage) },
  { path: 'profile', title: 'Profile | Route LMS', canActivate: [signedIn], loadComponent: () => account().then((m) => m.ProfilePage) },

  { path: 'home', title: 'Home | Route LMS', canMatch: [only('STUDENT')], loadComponent: () => import('./pages/student-home').then((m) => m.StudentHomePage) },
  { path: 'home', title: 'Home | Route LMS', canMatch: [only('INSTRUCTOR')], loadComponent: () => teaching().then((m) => m.TeachingHomePage) },
  { path: 'home', title: 'Overview | Route LMS', canMatch: [only('ADMIN')], loadComponent: () => admin().then((m) => m.OverviewPage) },

  { path: 'courses', title: 'Courses | Route LMS', canMatch: [only('ADMIN')], loadComponent: () => admin().then((m) => m.AllCoursesPage) },
  { path: 'courses', title: 'Courses | Route LMS', canMatch: [only()], loadComponent: () => courses().then((m) => m.CoursesPage) },
  { path: 'courses/new', title: 'New course | Route LMS', canMatch: [only('INSTRUCTOR')], loadComponent: () => teaching().then((m) => m.NewCoursePage) },
  { path: 'courses/:id/edit', title: 'Edit course | Route LMS', canMatch: [only('INSTRUCTOR', 'ADMIN')], loadComponent: () => teaching().then((m) => m.CourseEditPage) },
  { path: 'courses/:courseId/lessons/new', title: 'New lesson | Route LMS', canMatch: [only('INSTRUCTOR', 'ADMIN')], loadComponent: () => teaching().then((m) => m.LessonEditPage) },
  { path: 'courses/:id', title: 'Course | Route LMS', canMatch: [only()], loadComponent: () => courses().then((m) => m.CoursePage) },
  { path: 'instructors/:id', title: 'Instructor | Route LMS', canMatch: [only()], loadComponent: () => courses().then((m) => m.InstructorPage) },
  { path: 'lessons/:id/edit', title: 'Edit lesson | Route LMS', canMatch: [only('INSTRUCTOR', 'ADMIN')], loadComponent: () => teaching().then((m) => m.LessonEditPage) },
  { path: 'lessons/:id', title: 'Lesson | Route LMS', canMatch: [only()], loadComponent: () => import('./pages/lesson').then((m) => m.LessonPage) },

  { path: 'videos', title: 'Videos | Route LMS', canMatch: [only('STUDENT')], loadComponent: () => import('./pages/videos').then((m) => m.VideosPage) },

  { path: 'assignments', title: 'Assignments | Route LMS', canMatch: [only('STUDENT')], loadComponent: () => tasks().then((m) => m.StudentAssignmentsPage) },
  { path: 'assignments', title: 'Assignments | Route LMS', canMatch: [only('INSTRUCTOR')], loadComponent: () => grading().then((m) => m.TeachingAssignmentsPage) },
  { path: 'assignments/new', title: 'New assignment | Route LMS', canMatch: [only('INSTRUCTOR')], loadComponent: () => grading().then((m) => m.NewAssignmentPage) },
  { path: 'assignments/:id', title: 'Assignment | Route LMS', canMatch: [only('STUDENT')], loadComponent: () => tasks().then((m) => m.StudentAssignmentPage) },
  { path: 'assignments/:id', title: 'Assignment | Route LMS', canMatch: [only('INSTRUCTOR')], loadComponent: () => grading().then((m) => m.GradingPage) },

  { path: 'groups', title: 'Groups | Route LMS', canMatch: [only()], loadComponent: () => groups().then((m) => m.GroupsPage) },
  { path: 'groups/:id', title: 'Group | Route LMS', canMatch: [only()], loadComponent: () => groups().then((m) => m.GroupPage) },
  { path: 'leaderboard/:id', title: 'Leaderboard | Route LMS', canMatch: [only()], loadComponent: () => certificates().then((m) => m.LeaderboardPage) },
  { path: 'schedule', title: 'Schedule | Route LMS', canMatch: [only('STUDENT', 'INSTRUCTOR')], loadComponent: () => import('./pages/schedule').then((m) => m.SchedulePage) },
  { path: 'pay/:id', title: 'Pay for a course | Route LMS', canMatch: [only('STUDENT')], loadComponent: () => payments().then((m) => m.CheckoutPage) },
  { path: 'payments', title: 'Payments | Route LMS', canMatch: [only('ADMIN')], loadComponent: () => payments().then((m) => m.PaymentsPage) },
  { path: 'reports', title: 'Reports | Route LMS', canMatch: [only()], loadComponent: () => reports().then((m) => m.ReportsPage) },
  { path: 'reports/:id', title: 'Report | Route LMS', canMatch: [only()], loadComponent: () => reports().then((m) => m.ReportPage) },
  { path: 'notifications', title: 'Notifications | Route LMS', canMatch: [only()], loadComponent: () => account().then((m) => m.NotificationsPage) },
  { path: 'students', title: 'Students | Route LMS', canMatch: [only('INSTRUCTOR')], loadComponent: () => students().then((m) => m.StudentsPage) },
  { path: 'students/:id', title: 'Student | Route LMS', canMatch: [only('INSTRUCTOR')], loadComponent: () => students().then((m) => m.StudentPage) },
  { path: 'materials', title: 'Videos and files | Route LMS', canMatch: [only('INSTRUCTOR')], loadComponent: () => teaching().then((m) => m.MaterialsPage) },
  { path: 'people', title: 'People | Route LMS', canMatch: [only('ADMIN')], loadComponent: () => admin().then((m) => m.PeoplePage) },

  { path: 'certificates', title: 'Certificates | Route LMS', loadComponent: () => certificates().then((m) => m.CertificatesPage) },
  { path: 'certificates/:code', title: 'Certificate | Route LMS', loadComponent: () => certificates().then((m) => m.CertificatesPage) },
  { path: '**', title: 'Not found | Route LMS', component: NotFound },
];
