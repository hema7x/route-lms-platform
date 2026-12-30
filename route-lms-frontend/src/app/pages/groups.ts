import { Component, computed, inject, input, linkedSignal, output } from '@angular/core';
import { Router } from '@angular/router';
import { Api, load } from '../core/api';
import { inputDay, past } from '../core/format';
import {
  Announcement,
  CloseCohort,
  Cohort,
  CourseSummary,
  Group,
  LearningItem,
  LiveClass,
  SharedFile,
  StudentAssignment,
  StudentEntry,
  TeachingAssignment,
} from '../core/models';
import { Session } from '../core/session';
import { Form, Ui, tooBig } from '../core/ui';
import { Option } from '../shared/forms';
import { UI } from '../shared/ui';
import { GroupChat } from './chat';
import { Access } from './students';
import { AssignmentForm } from './teaching-assignments';

const ORDER = ['IN_PROGRESS', 'OPEN', 'COMPLETED', 'CANCELLED'];

@Component({
  selector: 'app-group-form',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    @if (options().length) {
      <form class="box" novalidate (submit)="save($event)">
        <h2>New group</h2>
        <app-select [f]="f" k="courseId" label="Course" [options]="options()" />
        <app-field [f]="f" k="name" label="Group name" placeholder="Saturday evening" [max]="150" />
        <app-field [f]="f" k="meets" label="When it meets (optional)" placeholder="Sat and Tue, 7 to 9 PM" [max]="150" />
        <div class="gr" style="grid-template-columns: repeat(auto-fit, minmax(min(100%, 130px), 1fr))">
          <app-field [f]="f" k="startDate" label="Starts" type="date" />
          <app-field [f]="f" k="endDate" label="Ends" type="date" />
        </div>
        <app-field [f]="f" k="capacity" label="Places" type="number" hint="1 to 200" />
        <button class="b" [disabled]="f.busy()">Create group</button>
      </form>
    } @else if (courses.data()) {
      <app-empty title="Publish a course first" text="You can open groups for published courses.">
        <a class="b" routerLink="/home">{{ admin() ? 'Overview' : 'My courses' }}</a>
      </app-empty>
    }
  `,
})
export class GroupForm {
  readonly created = output<Cohort>();
  private readonly api = inject(Api);
  private readonly session = inject(Session);
  protected readonly admin = computed(() => this.session.role() === 'ADMIN');
  protected readonly courses = load<CourseSummary[]>(() => (this.admin() ? '/admin/courses' : '/teaching/courses'));
  protected readonly options = computed(() =>
    (this.courses.data() ?? []).filter((course) => course.status === 'PUBLISHED').map((course): Option => [course.id, course.title]),
  );
  protected readonly f = new Form({ courseId: '', name: '', meets: '', startDate: inputDay(7), endDate: inputDay(52), capacity: '25' });

  protected save(event: Event): void {
    this.f.submit(
      event,
      (v) => ({
        name: !v.name.trim() && 'Name the group',
        startDate: !v.startDate && 'Choose a date',
        endDate: !(v.endDate > v.startDate) && 'Choose a date after the start',
        capacity: !(Number.isInteger(Number(v.capacity)) && Number(v.capacity) >= 1 && Number(v.capacity) <= 200) && 'Enter 1 to 200',
      }),
      async (v) => {
        const cohort = await this.api.post<Cohort>('/cohorts', {
          courseId: Number(v.courseId || this.options()[0][0]),
          name: v.name.trim(),
          meets: v.meets.trim() || null,
          startDate: v.startDate,
          endDate: v.endDate,
          capacity: Number(v.capacity),
        });
        this.f.reset();
        this.created.emit(cohort);
      },
    );
  }
}

@Component({
  selector: 'app-group-actions',
  host: { class: 'ct' },
  template: `
    @switch (group().status) {
      @case ('OPEN') {
        <button class="b" type="button" (click)="start()">Start group</button>
      }
      @case ('IN_PROGRESS') {
        <button class="b s" type="button" (click)="close()">Close and grade</button>
      }
    }
    @if (group().status === 'OPEN' || group().status === 'IN_PROGRESS') {
      <button class="b d" type="button" (click)="cancel()">Cancel group</button>
    }
  `,
})
export class GroupActions {
  readonly group = input.required<Group>();
  readonly changed = output();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);

  protected async start(): Promise<void> {
    if (await this.ui.ask('Start this group?', 'Enrollment closes, and students can open and complete the lessons.', 'Start group', 'Not yet')) {
      await this.move('IN_PROGRESS', 'The group is running.');
    }
  }

  protected async cancel(): Promise<void> {
    if (await this.ui.ask('Cancel this group?', 'Students lose the group and get a notification. You cannot undo this.', 'Cancel group', 'Keep it')) {
      await this.move('CANCELLED', 'The group is cancelled.');
    }
  }

  protected async close(): Promise<void> {
    if (
      !(await this.ui.ask(
        'Close this group?',
        'Everyone gets a final grade, and students who pass get a certificate. You cannot undo this.',
        'Close group',
        'Keep it running',
      ))
    ) {
      return;
    }
    const closing = this.api.post<CloseCohort>(`/cohorts/${this.group().id}/close`).then((result) => {
      this.changed.emit();
      this.ui.say(`Closed. ${result.passed} passed and ${result.failed} did not.`);
    });
    await this.ui.run(closing);
  }

  private async move(status: string, done: string): Promise<void> {
    if (await this.ui.run(this.api.patch(`/cohorts/${this.group().id}/status`, { status }), done)) {
      this.changed.emit();
    }
  }
}

@Component({
  imports: [UI, GroupForm, GroupActions],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (groups.data()) {
        @switch (session.role()) {
          @case ('ADMIN') {
            <app-head title="Groups" text="Open a group for a published course, start it, then close it to grade everyone." />
            <div class="two">
              <div class="c">
                @for (group of sorted(); track group.id) {
                  <div class="box">
                    <div class="r sp">
                      <h3>
                        <a [routerLink]="'/groups/' + group.id">{{ group.courseTitle }}, {{ group.name }}</a>
                      </h3>
                      <span [chip]="group.status"></span>
                    </div>
                    <p class="m">
                      {{ group.instructor.name }}. {{ group.startDate | day }} to {{ group.endDate | day }}.
                      {{ group.status === 'COMPLETED' ? (group.students | plural: 'student') + ' graded.' : group.taken + ' of ' + group.capacity + ' places taken.' }}
                    </p>
                    <div class="r">
                      <app-group-actions [group]="group" (changed)="groups.reload()" />
                      @if (group.status === 'COMPLETED') {
                        <a class="b s" [routerLink]="'/leaderboard/' + group.id">Leaderboard</a>
                      }
                    </div>
                  </div>
                } @empty {
                  <app-empty title="No groups yet" text="Create the first one for a published course." />
                }
              </div>
              <app-group-form (created)="opened($event)" />
            </div>
          }
          @case ('INSTRUCTOR') {
            <app-head title="My groups" text="A group is a set of students taking your course together, with its own chat, files and dates." />
            <div class="two">
              <div>
                @if (sorted().length) {
                  <div class="cards">
                    @for (group of sorted(); track group.id) {
                      <app-card [art]="group.art" [title]="group.courseTitle + ', ' + group.name" [link]="'/groups/' + group.id">
                        <p class="m sm">
                          @if (group.meets) {
                            {{ group.meets }}<br />
                          }
                          {{ group.startDate | day }} to {{ group.endDate | day }}
                        </p>
                        <div foot class="r sp sm">
                          <span [chip]="group.status"></span><span>{{ group.students | plural: 'student' }}</span>
                        </div>
                      </app-card>
                    }
                  </div>
                } @else {
                  <app-empty title="No groups yet" text="Create the first one for a published course." />
                }
              </div>
              <app-group-form (created)="opened($event)" />
            </div>
          }
          @default {
            <app-head title="My groups" text="Chat with your group, open its files and see what is due." />
            @if (sorted().length) {
              <div class="cards">
                @for (group of sorted(); track group.id) {
                  <app-card [art]="group.art" [title]="group.courseTitle + ', ' + group.name" [link]="'/groups/' + group.id">
                    <p class="m sm">{{ group.meets || (group.startDate | day) + ' to ' + (group.endDate | day) }}</p>
                    @if (group.lastMessage; as last) {
                      <p class="sm ell" dir="auto"><strong>{{ last.authorName | first }}:</strong> {{ last.text }}</p>
                    }
                    <div foot class="r sp sm">
                      <span [chip]="group.accessActive ? group.status : 'INACTIVE'"></span><span>{{ group.students | plural: 'student' }}</span>
                    </div>
                  </app-card>
                }
              </div>
            } @else {
              <app-empty title="No groups yet" text="Join a course and its group appears here.">
                <a class="b" routerLink="/courses">Browse courses</a>
              </app-empty>
            }
          }
        }
      } @else {
        <app-state [of]="groups" />
      }
    </div>
  `,
})
export class GroupsPage {
  protected readonly session = inject(Session);
  private readonly router = inject(Router);
  private readonly ui = inject(Ui);
  protected readonly groups = load<Group[]>(() => '/cohorts');
  protected readonly sorted = computed(() =>
    [...(this.groups.data() ?? [])].sort((a, b) => ORDER.indexOf(a.status) - ORDER.indexOf(b.status) || a.startDate.localeCompare(b.startDate)),
  );

  protected async opened(cohort: Cohort): Promise<void> {
    await this.router.navigateByUrl('/groups/' + cohort.id);
    this.ui.say('Group created. Students can join it now, or you can add them.');
  }
}

@Component({
  selector: 'app-group-files',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    @if (files.data(); as list) {
      @for (item of list; track item.file.id) {
        <app-file-row [file]="item.file"
          ><span class="m sm">{{ item.authorName }}, {{ item.createdAt | ago }}</span></app-file-row
        >
      } @empty {
        <p class="m">No files yet. Files sent in the chat appear here too.</p>
      }
    } @else {
      <app-state [of]="files" />
    }
    @if (share()) {
      <form class="box" style="max-width: 560px" novalidate (submit)="send($event)">
        <h2>Share a file</h2>
        <app-file [f]="f" k="files" label="File" hint="PDF, slides or code, up to 20 MB" />
        <div><button class="b" [disabled]="f.busy()">{{ f.busy() ? 'Sharing…' : 'Share with the group' }}</button></div>
      </form>
    }
  `,
})
export class GroupFiles {
  readonly group = input.required<Group>();
  readonly share = input(false);
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly files = load<SharedFile[]>(() => `/cohorts/${this.group().id}/files`);
  protected readonly f = new Form({ files: [] as File[] });

  protected send(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ files: v.files.length ? tooBig(v.files) : 'Choose a file' }),
      async (v) => {
        const file = await this.api.upload(v.files[0]);
        await this.api.post(`/cohorts/${this.group().id}/messages`, { fileId: file.id });
        this.f.reset();
        this.files.reload();
        this.ui.say('Shared with the group.');
      },
    );
  }
}

@Component({
  selector: 'app-group-students',
  imports: [UI, Access],
  host: { class: 'ct' },
  template: `
    @if (run()) {
      <form class="r" style="align-items: flex-start" novalidate (submit)="add($event)">
        <div style="flex: 0 1 380px"><app-field [f]="f" k="email" label="Add a student by email" type="email" hint="They need a Route LMS account." /></div>
        <button class="b" style="margin-top: 29px; min-height: 48px" [disabled]="f.busy()">Add to group</button>
      </form>
    }
    @if (students.data(); as list) {
      @if (list.length) {
        <div class="sc">
          <table>
            <thead>
              <tr>
                <th>Student</th>
                <th>Progress</th>
                <th>Status</th>
                <th class="n">Final grade</th>
                @if (run()) {
                  <th></th>
                }
              </tr>
            </thead>
            <tbody>
              @for (e of list; track e.enrollmentId) {
                <tr>
                  <th>
                    <div class="r" style="flex-wrap: nowrap">
                      <span [avatar]="e.student" [size]="36"></span>
                      <span>
                        @if (session.role() === 'INSTRUCTOR' && e.status !== 'WITHDRAWN') {
                          <a [routerLink]="'/students/' + e.student.id">{{ e.student.name }}</a>
                        } @else {
                          {{ e.student.name }}
                        }
                        <br /><span class="m sm" style="font-weight: 400">{{ e.email }}</span>
                      </span>
                    </div>
                  </th>
                  <td><app-bar [value]="e.progressPercent" /></td>
                  <td><app-access [entry]="e" (changed)="students.reload()" /></td>
                  <td class="n">{{ e.finalGrade === null ? 'Not yet' : e.finalGrade.toFixed(2) }}</td>
                  @if (run()) {
                    <td class="n">
                      @if (e.status === 'ACTIVE') {
                        <button type="button" class="lk" style="color: var(--bad)" [attr.aria-label]="'Remove ' + e.student.name" (click)="remove(e)">Remove</button>
                      }
                    </td>
                  }
                </tr>
              }
            </tbody>
          </table>
        </div>
      } @else {
        <p class="m">Nobody has joined yet.</p>
      }
    } @else {
      <app-state [of]="students" />
    }
  `,
})
export class GroupStudents {
  readonly group = input.required<Group>();
  readonly run = input.required<boolean>();
  readonly changed = output();
  protected readonly session = inject(Session);
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly groupId = computed(() => this.group().id);
  protected readonly students = load<StudentEntry[]>(() => `/cohorts/${this.groupId()}/students`);
  protected readonly f = new Form({ email: '' });

  protected add(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ email: !v.email.trim() && 'Enter the email they registered with' }),
      async (v) => {
        const entry = await this.api.post<StudentEntry>(`/cohorts/${this.groupId()}/students`, { email: v.email.trim() });
        this.f.reset();
        this.refresh();
        this.ui.say(`${entry.student.name} is in the group.`);
      },
      (problem) => ([404, 409, 422].includes(problem.status) ? { email: problem.message } : undefined),
    );
  }

  protected async remove(entry: StudentEntry): Promise<void> {
    if (
      (await this.ui.ask(`Remove ${entry.student.name}?`, 'They lose access to this group and its lessons. You can add them again.', 'Remove', 'Keep')) &&
      (await this.ui.run(this.api.post(`/enrollments/${entry.enrollmentId}/remove`), `${entry.student.name} was removed.`))
    ) {
      this.refresh();
    }
  }

  private refresh(): void {
    this.students.reload();
    this.changed.emit();
  }
}

@Component({
  selector: 'app-group-work',
  imports: [UI, AssignmentForm],
  host: { class: 'ct' },
  template: `
    <div [class]="run() ? 'two' : 'c'">
      <div class="c">
        @if (work.data()) {
          @if (rows().length) {
            <div class="sc">
              <table style="min-width: 640px">
                <thead>
                  <tr>
                    <th>Title</th>
                    <th>Due</th>
                    <th class="n">Average</th>
                    <th class="n">Highest</th>
                    <th class="n">Lowest</th>
                    <th class="n">Submitted</th>
                    <th class="n">To grade</th>
                  </tr>
                </thead>
                <tbody>
                  @for (a of rows(); track a.id) {
                    <tr>
                      <th>
                        <a [routerLink]="'/assignments/' + a.id">{{ a.title }}</a>
                      </th>
                      <td>{{ a.dueAt | moment }}</td>
                      @for (value of [a.stats.average, a.stats.highest, a.stats.lowest]; track $index) {
                        <td class="n">{{ value === null ? 'None yet' : (value | num) }}</td>
                      }
                      <td class="n">{{ a.stats.submitted }} of {{ a.stats.members }}</td>
                      <td class="n">{{ a.stats.waiting || 'None' }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else {
            <p class="m">No assignments yet.</p>
          }
        } @else {
          <app-state [of]="work" />
        }
      </div>
      @if (run()) {
        <app-assignment-form [groups]="[group()]" (created)="work.reload()" />
      }
    </div>
  `,
})
export class GroupWork {
  readonly group = input.required<Group>();
  readonly run = input.required<boolean>();
  protected readonly work = load<TeachingAssignment[]>(() => '/teaching/assignments');
  protected readonly rows = computed(() => (this.work.data() ?? []).filter((a) => a.cohortId === this.group().id));
}

@Component({
  selector: 'app-group-news',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div [class]="run() ? 'two' : 'c'">
      <div class="c">
        @if (news.data(); as list) {
          @for (item of list; track item.id) {
            <div class="box">
              <p class="m sm">{{ item.createdAt | moment }}</p>
              <p dir="auto" style="white-space: pre-line">{{ item.content }}</p>
            </div>
          } @empty {
            <p class="m">No announcements yet.</p>
          }
        } @else {
          <app-state [of]="news" />
        }
      </div>
      @if (run()) {
        <form class="box" novalidate (submit)="send($event)">
          <h2>Tell the class</h2>
          <app-field [f]="f" k="content" label="Announcement" [rows]="4" [max]="1000" />
          <button class="b" [disabled]="f.busy()">Send announcement</button>
        </form>
      }
    </div>
  `,
})
export class GroupNews {
  readonly group = input.required<Group>();
  readonly run = input.required<boolean>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly news = load<Announcement[]>(() => `/cohorts/${this.group().id}/announcements`);
  protected readonly f = new Form({ content: '' });

  protected send(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ content: !v.content.trim() && 'Write the announcement first' }),
      async (v) => {
        await this.api.post(`/cohorts/${this.group().id}/announcements`, { content: v.content.trim() });
        this.f.reset();
        this.news.reload();
        this.ui.say('Sent to everyone in the group.');
      },
    );
  }
}

@Component({
  selector: 'app-group-live',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div [class]="run() ? 'two' : 'c'">
      <div class="c">
        @if (classes.data(); as list) {
          @for (item of list; track item.id) {
            <div class="box">
              <div class="r sp">
                <h3 dir="auto">{{ item.title }}</h3>
                <button type="button" class="lk" style="color: var(--bad)" (click)="cancel(item)">Cancel class</button>
              </div>
              <p class="m">{{ item.startsAt | moment }}</p>
              <div><a class="b s" [href]="item.url" target="_blank" rel="noopener">Start class</a></div>
            </div>
          } @empty {
            <p class="m">No live classes planned.</p>
          }
        } @else {
          <app-state [of]="classes" />
        }
      </div>
      @if (run()) {
        <form class="box" novalidate (submit)="plan($event)">
          <h2>Plan a live class</h2>
          <app-field [f]="f" k="title" label="Topic" [max]="200" />
          <app-field [f]="f" k="startsAt" label="Starts" type="datetime-local" />
          <app-field [f]="f" k="url" label="Meeting link" type="url" placeholder="https://meet.google.com/..." />
          <button class="b" [disabled]="f.busy()">Add to schedule</button>
        </form>
      }
    </div>
  `,
})
export class GroupLive {
  readonly group = input.required<Group>();
  readonly run = input.required<boolean>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly classes = load<LiveClass[]>(() => `/cohorts/${this.group().id}/live-classes`);
  protected readonly f = new Form({ title: '', startsAt: inputDay(2) + 'T19:00', url: '' });

  protected plan(event: Event): void {
    this.f.submit(
      event,
      (v) => ({
        title: !v.title.trim() && 'Name the topic',
        startsAt: (!v.startsAt || past(v.startsAt)) && 'Choose a time in the future',
        url: !/^https:\/\/\S+\.\S+$/.test(v.url.trim()) && 'Paste a link that starts with https://',
      }),
      async (v) => {
        await this.api.post(`/cohorts/${this.group().id}/live-classes`, { title: v.title.trim(), startsAt: v.startsAt, url: v.url.trim() });
        this.f.reset();
        this.classes.reload();
        this.ui.say('Added to everyone’s schedule.');
      },
    );
  }

  protected async cancel(item: LiveClass): Promise<void> {
    if (
      (await this.ui.ask('Cancel this live class?', `${item.title}. Students get a notification.`, 'Cancel class', 'Keep it')) &&
      (await this.ui.run(this.api.delete('/live-classes/' + item.id), 'The class is cancelled.'))
    ) {
      this.classes.reload();
    }
  }
}

@Component({
  selector: 'app-group-tasks',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    @if (work.data()) {
      @if (rows().length) {
        <ul class="panel todo">
          @for (a of rows(); track a.id) {
            <li>
              <a [routerLink]="'/assignments/' + a.id">{{ a.title }}</a>
              <span class="m sm">Due {{ a.dueAt | moment }}</span>
              @if (a.finalScore !== null) {
                <strong>{{ a.finalScore | num }} of {{ a.maxScore }}</strong>
              } @else {
                <span [chip]="a.submissionId ? 'SUBMITTED' : past(a.dueAt) ? 'OVERDUE' : 'TODO'"></span>
              }
            </li>
          }
        </ul>
      } @else {
        <p class="m">No assignments yet.</p>
      }
    } @else {
      <app-state [of]="work" />
    }
  `,
})
export class GroupTasks {
  readonly group = input.required<Group>();
  protected readonly past = past;
  protected readonly work = load<StudentAssignment[]>(() => '/assignments/mine');
  protected readonly rows = computed(() => (this.work.data() ?? []).filter((a) => a.cohortId === this.group().id));
}

@Component({
  imports: [UI, GroupChat, GroupActions, GroupFiles, GroupStudents, GroupWork, GroupNews, GroupLive, GroupTasks],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (group.data(); as g) {
        <p>
          <a routerLink="/groups">{{ session.role() === 'ADMIN' ? 'Groups' : 'My groups' }}</a>
        </p>
        <app-head [title]="g.courseTitle + ', ' + g.name" [text]="(g.startDate | day) + ' to ' + (g.endDate | day) + '.' + (g.meets ? ' ' + g.meets + '.' : '') + (manager() ? ' ' + g.taken + ' of ' + g.capacity + ' places taken.' : '')">
          <span [chip]="g.status"></span>
          @if (manager()) {
            <app-group-actions [group]="g" (changed)="group.reload()" />
          } @else {
            @if (next(); as lesson) {
              <a class="b" [routerLink]="'/lessons/' + lesson">Open lessons</a>
            }
            @if (g.status === 'OPEN' && g.enrollmentStatus === 'ACTIVE') {
              <button class="b d" type="button" (click)="leave(g)">Leave group</button>
            }
          }
        </app-head>
        <app-pills [options]="tabs()" [value]="shown()" (valueChange)="open($event)" />
        <div class="c">
          @switch (shown()) {
            @case ('students') {
              <app-group-students [group]="g" [run]="run()" (changed)="group.reload()" />
            }
            @case ('chat') {
              <app-chat [group]="g" />
            }
            @case ('files') {
              <app-group-files [group]="g" [share]="manager() && run()" />
            }
            @case ('work') {
              @if (manager()) {
                <app-group-work [group]="g" [run]="run()" />
              } @else {
                <app-group-tasks [group]="g" />
              }
            }
            @case ('news') {
              <app-group-news [group]="g" [run]="run() && manager()" />
            }
            @case ('live') {
              <app-group-live [group]="g" [run]="run()" />
            }
            @case ('people') {
              <ul class="panel todo">
                @for (person of [g.instructor, ...(g.people ?? [])]; track person.id) {
                  <li>
                    <span [avatar]="person" [size]="40"></span>
                    <strong class="g">{{ person.name }}{{ person.id === session.user()?.id ? ' (you)' : '' }}</strong>
                    @if (person.id === g.instructor.id) {
                      <span class="tg">Instructor</span>
                    }
                  </li>
                }
              </ul>
            }
          }
        </div>
      } @else {
        <app-state [of]="group" />
      }
    </div>
  `,
})
export class GroupPage {
  readonly id = input.required<string>();
  readonly tab = input<string>();
  protected readonly session = inject(Session);
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  protected readonly manager = computed(() => this.session.role() !== 'STUDENT');
  protected readonly group = load<Group>(() => '/cohorts/' + this.id());
  private readonly learning = load<LearningItem[]>(() => (this.manager() ? undefined : '/learning'));
  protected readonly run = computed(() => ['OPEN', 'IN_PROGRESS'].includes(this.group.data()?.status ?? ''));
  protected readonly next = computed(() => {
    const item = this.learning.data()?.find((entry) => entry.cohortId === this.group.data()?.id);
    return item?.cohortStatus === 'IN_PROGRESS' && item.status === 'ACTIVE' ? item.nextLessonId : null;
  });

  private readonly current = linkedSignal(() => this.tab());
  protected readonly tabs = computed((): [string, string][] => {
    switch (this.session.role()) {
      case 'INSTRUCTOR':
        return [
          ['students', 'Students'],
          ['chat', 'Chat'],
          ['files', 'Files'],
          ['work', 'Assignments'],
          ['news', 'Announcements'],
          ['live', 'Live classes'],
        ];
      case 'ADMIN':
        return [
          ['students', 'Students'],
          ['files', 'Files'],
          ['news', 'Announcements'],
          ['live', 'Live classes'],
        ];
      default:
        return [
          ['chat', 'Chat'],
          ['files', 'Files'],
          ['work', 'Assignments'],
          ['news', 'Announcements'],
          ['people', `People (${(this.group.data()?.people?.length ?? 0) + 1})`],
        ];
    }
  });
  protected readonly shown = computed(() => this.tabs().find(([key]) => key === this.current())?.[0] ?? this.tabs()[0][0]);

  protected open(tab: string): void {
    this.current.set(tab);
    this.router.navigate([], { queryParams: { tab }, replaceUrl: true });
  }

  protected async leave(group: Group): Promise<void> {
    if (
      (await this.ui.ask('Leave this group?', 'You lose your place, and you cannot join this group again yourself.', 'Leave group', 'Stay')) &&
      (await this.ui.run(this.api.delete('/enrollments/' + group.enrollmentId), 'You left the group.'))
    ) {
      this.router.navigateByUrl('/groups');
    }
  }
}
