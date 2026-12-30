import { Component, computed, inject, signal } from '@angular/core';
import { Api, load } from '../core/api';
import { CohortReportRow, CourseSummary, Group, Page, User } from '../core/models';
import { Session } from '../core/session';
import { Form, Ui, badEmail, badName, badPassword, badPhone, mobile } from '../core/ui';
import { UI } from '../shared/ui';

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (report.data(); as rows) {
        <app-head [title]="totals().enrolled ? totals().passed + ' of ' + totals().enrolled + ' students passed' : 'Group report'" [text]="'Across ' + (totals().groups | plural: 'closed group') + '. Running groups get their grades when you close them.'" />
        <div class="nums">
          <div><strong>{{ totals().enrolled ? percent(totals().passed, totals().enrolled) + '%' : 'None yet' }}</strong>pass rate</div>
          <div><strong>{{ count('IN_PROGRESS') }}</strong>groups running</div>
          <div><strong>{{ count('OPEN') }}</strong>open to join</div>
          <div><strong>{{ students.data()?.totalItems ?? 0 }}</strong>students</div>
        </div>
        <form class="r" style="align-items: flex-end" novalidate (submit)="apply($event)">
          <div style="flex: 0 1 220px"><app-field [f]="f" k="min" label="Minimum enrollments" type="number" /></div>
          <button class="b s" style="min-height: 48px">Apply</button>
        </form>
        @if (rows.length) {
          <div class="sc">
            <table style="min-width: 760px">
              <thead>
                <tr>
                  <th>Course</th>
                  <th>Group</th>
                  <th class="n">Enrolled</th>
                  <th class="n">Passed</th>
                  <th style="width: 24%">Pass rate</th>
                  <th class="n">Average grade</th>
                </tr>
              </thead>
              <tbody>
                @for (row of rows; track row.cohortId) {
                  @let rate = percent(row.passedCount, row.enrolledCount);
                  <tr>
                    <th>
                      <a [routerLink]="'/groups/' + row.cohortId">{{ row.courseTitle }}</a>
                    </th>
                    <td>{{ row.cohortName }}</td>
                    <td class="n">{{ row.enrolledCount }}</td>
                    <td class="n">{{ row.passedCount }}</td>
                    <td>
                      @if (row.averageFinalGrade !== null) {
                        <div class="r" style="flex-wrap: nowrap">
                          <div class="bar"><i [style.width.%]="rate" [style.background]="rate >= 60 ? 'var(--ok)' : 'var(--bad)'"></i></div>
                          <strong>{{ rate }}%</strong>
                        </div>
                      } @else {
                        <span class="m">Not closed</span>
                      }
                    </td>
                    <td class="n">{{ row.averageFinalGrade === null ? 'Not closed' : row.averageFinalGrade.toFixed(2) }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty title="No group is that big" text="Lower the minimum to see more groups." />
        }
      } @else {
        <app-state [of]="report" />
      }
    </div>
  `,
})
export class OverviewPage {
  protected readonly min = signal(1);
  protected readonly f = new Form({ min: '1' });
  protected readonly report = load<CohortReportRow[]>(() => '/admin/reports/cohorts?minEnrollments=' + this.min());
  protected readonly students = load<Page<User>>(() => '/admin/users?role=STUDENT&size=1');
  private readonly groups = load<Group[]>(() => '/cohorts');
  protected readonly totals = computed(() => {
    const closed = (this.report.data() ?? []).filter((row) => row.averageFinalGrade !== null);
    return {
      groups: closed.length,
      enrolled: closed.reduce((sum, row) => sum + row.enrolledCount, 0),
      passed: closed.reduce((sum, row) => sum + row.passedCount, 0),
    };
  });

  protected percent(part: number, whole: number): number {
    return whole ? Math.round((part / whole) * 100) : 0;
  }

  protected count(status: string): number {
    return (this.groups.data() ?? []).filter((group) => group.status === status).length;
  }

  protected apply(event: Event): void {
    event.preventDefault();
    this.min.set(Math.max(0, Math.floor(Number(this.f.value().min) || 0)));
  }
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      <app-head title="People" text="Approve instructors, add new ones and manage every account." />
      @if (applications.data()?.items; as waiting) {
        @if (waiting.length) {
          <div class="c">
            <h2>{{ applications.data()!.totalItems | plural: 'instructor' }} waiting</h2>
            @for (user of waiting; track user.id) {
              <div class="box">
                <div class="r">
                  <span [avatar]="{ id: user.id, name: user.fullName, photoUrl: user.photoUrl }" [size]="48"></span>
                  <div class="g">
                    <h3>{{ user.fullName }}</h3>
                    <span class="m sm">{{ user.email }}, applied {{ user.createdAt | ago }}</span>
                  </div>
                  <button class="b" type="button" (click)="approve(user)">Approve</button>
                  <button class="b d" type="button" (click)="decline(user)">Decline</button>
                </div>
                <p dir="auto">{{ user.bio }}</p>
              </div>
            }
          </div>
        }
      }
      <div class="two">
        <div class="c">
          <div class="r sp" style="align-items: flex-end">
            <app-pills [options]="roles" [value]="role()" (valueChange)="role.set($event); number.set(0)" />
            <div style="flex: 1 1 200px; max-width: 280px" (input)="typed()"><app-field [f]="s" k="q" label="Search" placeholder="Name or email" /></div>
          </div>
          @if (people.data(); as page) {
            @if (page.items.length) {
              <div class="sc">
                <table>
                  <thead>
                    <tr>
                      <th>Name</th>
                      <th>Role</th>
                      <th>Status</th>
                      <th>Joined</th>
                      <th></th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (user of page.items; track user.id) {
                      <tr>
                        <th>
                          <div class="r" style="flex-wrap: nowrap">
                            <span [avatar]="{ id: user.id, name: user.fullName, photoUrl: user.photoUrl }" [size]="36"></span>
                            <span
                              >{{ user.fullName }}<br /><span class="m sm" style="font-weight: 400">{{ user.email }}</span></span
                            >
                          </div>
                        </th>
                        <td>{{ names[user.role] }}</td>
                        <td><span [chip]="user.status"></span></td>
                        <td>{{ user.createdAt | day }}</td>
                        <td class="n">
                          @if (user.id === session.user()?.id) {
                            <span class="m sm">You</span>
                          } @else if (user.status === 'SUSPENDED') {
                            <button type="button" class="lk" (click)="restore(user)">Restore</button>
                          } @else if (user.status === 'ACTIVE') {
                            <button type="button" class="lk" style="color: var(--bad)" (click)="suspend(user)">Suspend</button>
                          }
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
              @if (page.totalPages > 1) {
                <div class="r">
                  <button class="b s" type="button" [disabled]="!page.page" (click)="number.set(page.page - 1)">Previous</button>
                  <span class="m">Page {{ page.page + 1 }} of {{ page.totalPages }}</span>
                  <button class="b s" type="button" [disabled]="page.page + 1 >= page.totalPages" (click)="number.set(page.page + 1)">Next</button>
                </div>
              }
            } @else {
              <p class="m">Nobody matches. Try another name or role.</p>
            }
          } @else {
            <app-state [of]="people" />
          }
        </div>
        <form class="box" novalidate (submit)="add($event)">
          <h2>Add an instructor</h2>
          <app-field [f]="f" k="fullName" label="Full name" />
          <app-field [f]="f" k="email" label="Email" type="email" />
          <app-field [f]="f" k="phone" label="Mobile (optional)" type="tel" placeholder="01012345678" />
          <app-password [f]="f" label="Temporary password" hint="At least 8 characters, with a letter and a digit." />
          <button class="b" [disabled]="f.busy()">Create instructor</button>
        </form>
      </div>
    </div>
  `,
})
export class PeoplePage {
  protected readonly session = inject(Session);
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly names = { STUDENT: 'Student', INSTRUCTOR: 'Instructor', ADMIN: 'Administrator' };
  protected readonly roles = [
    ['', 'Everyone'],
    ['STUDENT', 'Students'],
    ['INSTRUCTOR', 'Instructors'],
    ['ADMIN', 'Admins'],
  ] as const;
  protected readonly role = signal('');
  protected readonly number = signal(0);
  private readonly query = signal('');
  protected readonly s = new Form({ q: '' });
  protected readonly f = new Form({ fullName: '', email: '', phone: '', password: '' });
  private timer = 0;
  protected readonly applications = load<Page<User>>(() => '/admin/users?status=PENDING&size=50');
  protected readonly people = load<Page<User>>(() => {
    const params = new URLSearchParams({ size: '20', page: String(this.number()) });
    if (this.role()) params.set('role', this.role());
    if (this.query()) params.set('q', this.query());
    return '/admin/users?' + params;
  });

  protected typed(): void {
    clearTimeout(this.timer);
    this.timer = window.setTimeout(() => {
      this.number.set(0);
      this.query.set(this.s.value().q.trim());
    }, 300);
  }

  protected async approve(user: User): Promise<void> {
    await this.change(user, 'ACTIVE', `${user.fullName} can teach now.`);
  }

  protected async restore(user: User): Promise<void> {
    await this.change(user, 'ACTIVE', `${user.fullName} can log in again.`);
  }

  protected async suspend(user: User): Promise<void> {
    if (
      await this.ui.ask(`Suspend ${user.fullName}?`, 'They cannot log in until you restore the account. Their courses and grades stay.', 'Suspend', 'Cancel')
    ) {
      await this.change(user, 'SUSPENDED', `${user.fullName} is suspended.`);
    }
  }

  protected async decline(user: User): Promise<void> {
    if (
      (await this.ui.ask(`Decline ${user.fullName}?`, 'The application is deleted. They can apply again with the same email.', 'Decline', 'Keep it')) &&
      (await this.ui.run(this.api.delete(`/admin/users/${user.id}/application`), 'Application declined.'))
    ) {
      this.refresh();
    }
  }

  protected add(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ fullName: badName(v.fullName), email: badEmail(v.email), phone: badPhone(v.phone), password: badPassword(v.password) }),
      async (v) => {
        await this.api.post('/admin/users', { fullName: v.fullName.trim(), email: v.email.trim(), password: v.password, phone: mobile(v.phone) || null });
        this.f.reset();
        this.refresh();
        this.ui.say(`${v.fullName.trim()} can log in now.`);
      },
      (problem) => (problem.status === 409 ? { email: 'This email is already registered' } : undefined),
    );
  }

  private async change(user: User, status: string, done: string): Promise<void> {
    if (await this.ui.run(this.api.patch(`/admin/users/${user.id}/status`, { status }), done)) {
      this.refresh();
    }
  }

  private refresh(): void {
    this.applications.reload();
    this.people.reload();
  }
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      <app-head title="All courses" text="Every course on the site, drafts and archived ones included." />
      @if (courses.data(); as list) {
        <div class="sc">
          <table>
            <thead>
              <tr>
                <th>Course</th>
                <th>Instructor</th>
                <th>Level</th>
                <th>Status</th>
                <th class="n">Lessons</th>
                <th class="n">Students</th>
                <th class="n">Rating</th>
              </tr>
            </thead>
            <tbody>
              @for (course of list; track course.id) {
                <tr>
                  <th>
                    <a [routerLink]="'/courses/' + course.id">{{ course.title }}</a>
                  </th>
                  <td>{{ course.instructorName }}</td>
                  <td>{{ course.level.charAt(0) + course.level.slice(1).toLowerCase() }}</td>
                  <td><span [chip]="course.status"></span></td>
                  <td class="n">{{ course.lessons }}</td>
                  <td class="n">{{ course.students }}</td>
                  <td class="n">{{ course.rating === null ? 'None' : course.rating.toFixed(1) }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      } @else {
        <app-state [of]="courses" />
      }
    </div>
  `,
})
export class AllCoursesPage {
  protected readonly courses = load<CourseSummary[]>(() => '/admin/courses');
}
