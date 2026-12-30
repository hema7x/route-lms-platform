import { Component, computed, inject, input, output, signal } from '@angular/core';
import { Api, load } from '../core/api';
import { plural } from '../core/format';
import { StudentEntry, StudentPage as Student } from '../core/models';
import { Form, Ui } from '../core/ui';
import { UI } from '../shared/ui';

@Component({
  selector: 'app-access',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    @let e = entry();
    @if (e.status === 'ACTIVE') {
      <button type="button" class="sw" role="switch" [disabled]="busy()" [attr.aria-checked]="e.accessActive" [attr.aria-label]="e.student.name + ' is active'" (click)="flip()">
        <i></i>{{ e.accessActive ? 'Active' : 'Inactive' }}
      </button>
    } @else {
      <span [chip]="e.status"></span>
    }
  `,
})
export class Access {
  readonly entry = input.required<StudentEntry>();
  readonly changed = output<StudentEntry>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly busy = signal(false);

  protected async flip(): Promise<void> {
    const { enrollmentId, accessActive, student } = this.entry();
    this.busy.set(true);
    const flipped = this.api
      .patch<StudentEntry>(`/enrollments/${enrollmentId}/access`, { active: !accessActive })
      .then((entry) => this.changed.emit(entry));
    await this.ui.run(
      flipped,
      accessActive ? `${student.name} is inactive. They cannot open the lessons or the group.` : `${student.name} is active again.`,
    );
    this.busy.set(false);
  }
}

@Component({
  imports: [UI, Access],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (list.data(); as all) {
        <app-head title="My students" text="Everyone in the courses you teach." />
        @if (all.length) {
          <div class="r sp" style="align-items: flex-end">
            <app-pills [options]="courses()" [(value)]="course" />
            <div style="flex: 1 1 220px; max-width: 320px"><app-field [f]="f" k="q" label="Search" placeholder="Name or email" /></div>
          </div>
          @if (shown().length) {
            <div>
              <p class="m" style="margin-bottom: 12px">{{ count() }}</p>
              <div class="sc">
                <table style="min-width: 820px">
                  <thead>
                    <tr>
                      <th>Student</th>
                      <th>Course</th>
                      <th>Group</th>
                      <th style="width: 17%">Progress</th>
                      <th>Submitted</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (e of shown(); track e.enrollmentId) {
                      <tr>
                        <th>
                          <div class="r" style="flex-wrap: nowrap">
                            <span [avatar]="e.student" [size]="36"></span>
                            <span
                              ><a [routerLink]="'/students/' + e.student.id">{{ e.student.name }}</a
                              ><br /><span class="m sm" style="font-weight: 400">{{ e.email }}</span></span
                            >
                          </div>
                        </th>
                        <td>{{ e.courseTitle }}</td>
                        <td>
                          <a [routerLink]="'/groups/' + e.cohortId">{{ e.cohortName }}</a>
                        </td>
                        <td><app-bar [value]="e.progressPercent" /></td>
                        <td>{{ e.assignments ? e.submitted + ' of ' + e.assignments : 'None yet' }}</td>
                        <td><app-access [entry]="e" (changed)="change($event)" /></td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            </div>
          } @else {
            <app-empty title="No students here" text="Try another course or name." />
          }
        } @else {
          <app-empty title="No students yet" text="They appear here when they join one of your groups.">
            <a class="b" routerLink="/groups">Open a group</a>
          </app-empty>
        }
      } @else {
        <app-state [of]="list" />
      }
    </div>
  `,
})
export class StudentsPage {
  protected readonly list = load<StudentEntry[]>(() => '/students');
  protected readonly course = signal<number>(0);
  protected readonly f = new Form({ q: '' });
  protected readonly courses = computed(() => {
    const titles = new Map((this.list.data() ?? []).map((entry) => [entry.courseId, entry.courseTitle]));
    return [[0, 'All courses'] as const, ...[...titles].map(([id, title]) => [id, title] as const)];
  });
  protected readonly shown = computed(() => {
    const words = this.f.value().q.trim().toLowerCase();
    return (this.list.data() ?? []).filter(
      (entry) =>
        (!this.course() || entry.courseId === this.course()) && (entry.student.name + ' ' + entry.email).toLowerCase().includes(words),
    );
  });
  protected readonly count = computed(() => plural(new Set(this.shown().map((entry) => entry.student.id)).size, 'student'));

  protected change(entry: StudentEntry): void {
    this.list.set(this.list.data()!.map((old) => (old.enrollmentId === entry.enrollmentId ? entry : old)));
  }
}

@Component({
  imports: [UI, Access],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (page.data(); as s) {
        <p><a routerLink="/students">My students</a></p>
        <div class="box r" style="display: flex; gap: 24px">
          <span [avatar]="s.student" [size]="84"></span>
          <div class="c g" style="gap: 4px">
            <h1 tabindex="-1">{{ s.student.name }}</h1>
            <p>
              <a [href]="'mailto:' + s.email">{{ s.email }}</a
              >{{ s.phone ? ', ' + s.phone : '' }}
            </p>
            @if (s.bio) {
              <p class="m" dir="auto">{{ s.bio }}</p>
            }
          </div>
        </div>
        <div class="two" style="grid-template-columns: repeat(auto-fit, minmax(min(100%, 360px), 1fr))">
          <div class="c">
            <h2>Courses with you</h2>
            @for (e of s.enrollments; track e.enrollmentId) {
              <div class="box">
                <div class="r sp">
                  <h3>
                    <a [routerLink]="'/groups/' + e.cohortId">{{ e.courseTitle }}, {{ e.cohortName }}</a>
                  </h3>
                  <app-access [entry]="e" (changed)="page.reload()" />
                </div>
                <app-bar [value]="e.progressPercent" />
                <p class="m">
                  {{ e.completed }} of {{ e.lessons | plural: 'lesson'
                  }}@if (e.finalGrade !== null) {. Final grade <strong>{{ e.finalGrade.toFixed(2) }}</strong>}
                </p>
              </div>
            }
          </div>
          <div class="c">
            <h2>Submitted work</h2>
            @if (s.work.length) {
              <ul class="panel todo">
                @for (work of s.work; track work.submissionId) {
                  <li>
                    <a [routerLink]="'/assignments/' + work.assignmentId" [queryParams]="{ submission: work.submissionId }">{{ work.title }}</a>
                    <span class="m sm">{{ work.submittedAt | moment }}</span>
                    @if (work.finalScore !== null) {
                      <strong>{{ work.finalScore | num }} of {{ work.maxScore }}</strong>
                    } @else {
                      <span chip="SUBMITTED"></span>
                    }
                  </li>
                }
              </ul>
            } @else {
              <p class="m">Nothing submitted yet.</p>
            }
          </div>
        </div>
      } @else {
        <app-state [of]="page" />
      }
    </div>
  `,
})
export class StudentPage {
  readonly id = input.required<string>();
  protected readonly page = load<Student>(() => '/students/' + this.id());
}
