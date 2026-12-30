import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { Api, load } from '../core/api';
import { inputDay, past, plural } from '../core/format';
import { Assignment, AssignmentPage, DraftSummary, Group, Submission, TeachingAssignment } from '../core/models';
import { Session } from '../core/session';
import { Form, Ui, tooBig } from '../core/ui';
import { back } from '../shared/graphics';
import { Option } from '../shared/forms';
import { UI } from '../shared/ui';

@Component({
  selector: 'app-assignment-form',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <form class="box" novalidate (submit)="save($event)">
      <h2>{{ groups().length > 1 ? 'Assignment details' : 'New assignment' }}</h2>
      @if (groups().length > 1) {
        <app-select [f]="f" k="group" label="Group" [options]="options()" />
      }
      <app-field [f]="f" k="title" label="Title" [max]="200" />
      <app-field [f]="f" k="description" label="Instructions" [rows]="4" />
      <app-file [f]="f" k="brief" label="Assignment file (optional)" accept=".pdf,.zip,.doc,.docx,.txt,.sql,.java,image/*" hint="PDF, Word, ZIP or image, up to 20 MB. Students can download it." />
      <div class="gr">
        <app-field [f]="f" k="dueAt" label="Due" type="datetime-local" />
        <app-field [f]="f" k="maxScore" label="Points" type="number" />
      </div>
      <div class="gr">
        <app-select [f]="f" k="latePolicy" label="Late work" [options]="policies" />
        @if (f.value().latePolicy === 'FIXED_PENALTY') {
          <app-field [f]="f" k="penaltyPercent" label="Penalty, percent" type="number" hint="0 to 50" />
        }
      </div>
      <div><button class="b" [disabled]="f.busy()">{{ f.busy() ? 'Creating…' : 'Create assignment' }}</button></div>
    </form>
  `,
})
export class AssignmentForm {
  readonly groups = input.required<Group[]>();
  readonly created = output<Assignment>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly policies: Option[] = [
    ['FIXED_PENALTY', 'Accept with a penalty'],
    ['REJECT_LATE', 'Reject'],
  ];
  protected readonly options = computed(() => this.groups().map((group): Option => [group.id, `${group.courseTitle}, ${group.name}`]));
  protected readonly f = new Form({
    group: '',
    title: '',
    description: '',
    brief: [] as File[],
    dueAt: inputDay(14) + 'T23:59',
    maxScore: '100',
    latePolicy: 'FIXED_PENALTY',
    penaltyPercent: '20',
  });

  protected save(event: Event): void {
    const whole = (text: string, low: number, high: number) => text !== '' && Number.isInteger(Number(text)) && Number(text) >= low && Number(text) <= high;
    this.f.submit(
      event,
      (v) => ({
        title: !v.title.trim() && 'Give the assignment a title',
        description: !v.description.trim() && 'Write what students should do',
        brief: tooBig(v.brief),
        dueAt: (!v.dueAt || past(v.dueAt)) && 'Choose a time in the future',
        maxScore: !whole(v.maxScore, 1, 999) && 'Enter 1 to 999',
        penaltyPercent: v.latePolicy === 'FIXED_PENALTY' && !whole(v.penaltyPercent, 0, 50) && 'Enter 0 to 50',
      }),
      async (v) => {
        const file = v.brief[0] ? await this.api.upload(v.brief[0]) : null;
        const assignment = await this.api.post<Assignment>(`/cohorts/${v.group || this.groups()[0].id}/assignments`, {
          title: v.title.trim(),
          description: v.description.trim(),
          maxScore: Number(v.maxScore),
          dueAt: v.dueAt,
          latePolicy: v.latePolicy,
          penaltyPercent: v.latePolicy === 'FIXED_PENALTY' ? Number(v.penaltyPercent) : null,
          fileId: file?.id ?? null,
        });
        this.f.reset();
        this.created.emit(assignment);
        this.ui.say('Assignment created. Students can see it now.');
      },
    );
  }
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (list.data(); as all) {
        <app-head title="Assignments" [text]="waiting() ? (waiting() | plural: 'answer') + ' waiting for a grade.' : 'Every answer is graded.'">
          <a class="b" routerLink="/assignments/new">New assignment</a>
        </app-head>
        @if (groups().length > 2) {
          <app-pills [options]="groups()" [(value)]="group" />
        }
        @if (all.length) {
          <div class="c" style="gap: 20px">
            @for (a of shown(); track a.id) {
              <article class="box">
                <div class="r" style="gap: 16px 20px">
                  <span class="cv2" [style.background]="back(a.art)"><svg preserveAspectRatio="xMidYMid slice" [cover]="a.art"></svg></span>
                  <div class="g c" style="gap: 2px">
                    <h2 style="font-size: 20px">
                      <a [routerLink]="'/assignments/' + a.id" dir="auto">{{ a.title }}</a>
                    </h2>
                    <span class="m sm">{{ a.courseTitle }}, {{ a.cohortName }}</span>
                    <span class="sm">{{ past(a.dueAt) ? 'Was due' : 'Due' }} {{ a.dueAt | moment }}, {{ a.maxScore | plural: 'point' }}</span>
                  </div>
                  <a class="b" [class.s]="!a.stats.waiting" [routerLink]="'/assignments/' + a.id">{{ a.stats.waiting ? 'Grade ' + (a.stats.waiting | plural: 'answer') : 'Open' }}</a>
                </div>
                <app-stats [stats]="a.stats" [max]="a.maxScore" />
              </article>
            }
          </div>
        } @else {
          <app-empty title="No assignments yet" text="Create the first one, and your students get a notification.">
            <a class="b" routerLink="/assignments/new">New assignment</a>
          </app-empty>
        }
      } @else {
        <app-state [of]="list" />
      }
    </div>
  `,
})
export class TeachingAssignmentsPage {
  protected readonly back = back;
  protected readonly past = past;
  protected readonly list = load<TeachingAssignment[]>(() => '/teaching/assignments');
  protected readonly group = signal(0);
  protected readonly groups = computed(() => {
    const names = new Map((this.list.data() ?? []).map((a) => [a.cohortId, `${a.courseTitle}, ${a.cohortName}`]));
    return [[0, 'All groups'] as const, ...[...names].map(([id, name]) => [id, name] as const)];
  });
  protected readonly shown = computed(() =>
    (this.list.data() ?? [])
      .filter((a) => !this.group() || a.cohortId === this.group())
      .sort((a, b) => Number(b.stats.waiting > 0) - Number(a.stats.waiting > 0) || b.dueAt.localeCompare(a.dueAt)),
  );
  protected readonly waiting = computed(() => this.shown().reduce((sum, a) => sum + a.stats.waiting, 0));
}

@Component({
  imports: [UI, AssignmentForm],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      <p><a routerLink="/assignments">Assignments</a></p>
      <app-head title="New assignment" text="Everyone in the group gets a notification as soon as you create it." />
      @if (groups.data()) {
        @if (open().length) {
          <div style="max-width: 760px"><app-assignment-form [groups]="open()" (created)="router.navigateByUrl('/assignments')" /></div>
        } @else {
          <app-empty title="No open group" text="You can add assignments to a group that is open or running.">
            <a class="b" routerLink="/groups">My groups</a>
          </app-empty>
        }
      } @else {
        <app-state [of]="groups" />
      }
    </div>
  `,
})
export class NewAssignmentPage {
  protected readonly router = inject(Router);
  protected readonly groups = load<Group[]>(() => '/cohorts');
  protected readonly open = computed(() => (this.groups.data() ?? []).filter((group) => ['OPEN', 'IN_PROGRESS'].includes(group.status)));
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (page.data(); as a) {
        <p>
          <a routerLink="/assignments">Assignments</a>, <a [routerLink]="'/groups/' + a.cohortId">{{ a.courseTitle }}, {{ a.cohortName }}</a>
        </p>
        <app-head [title]="a.title" [text]="heading()">
          @if (a.stats?.waiting) {
            <button class="b s" type="button" [disabled]="drafting()" (click)="draft()">{{ drafting() ? 'Writing drafts…' : 'Draft feedback with AI' }}</button>
          }
        </app-head>
        <section class="box" aria-label="Scores">
          @if (a.stats) {
            <app-stats [stats]="a.stats" [max]="a.maxScore" [full]="true" />
          }
          @if (a.missing?.length) {
            <p class="sm"><strong>Not submitted yet:</strong> {{ a.missing!.join(', ') }}</p>
          }
          @if (a.file) {
            <app-file-row [file]="a.file" />
          }
        </section>
        @if (rows().length) {
          <div class="two gradeview">
            <ul class="sl" style="border: 1px solid var(--line); border-bottom: 0; border-radius: 16px; overflow: hidden">
              @for (row of rows(); track row.id) {
                <li>
                  <button type="button" (click)="open(row.id)" [attr.aria-current]="row.id === current() ? 'true' : null">
                    <strong style="font-size: 17px">{{ row.student.name }}</strong>
                    <span class="sm">{{ row.submittedAt | moment }}{{ row.late ? ', late' : '' }}</span>
                    @if (row.finalScore !== null) {
                      <span chip="GRADED" [text]="'Graded ' + (row.finalScore | num)"></span>
                    } @else {
                      <span [chip]="row.draftReady ? 'DRAFT_READY' : 'NO_DRAFT'"></span>
                    }
                  </button>
                </li>
              }
            </ul>
            <div class="box" style="gap: 20px">
              @if (answer.data(); as s) {
                <div class="r">
                  <h2>{{ s.studentName }}</h2>
                  @if (s.late) {
                    <span chip="LATE"></span>
                  }
                </div>
                <pre dir="auto">{{ s.content }}</pre>
                @if (s.file) {
                  <app-file-row [file]="s.file" />
                }
                @if (s.aiFeedbackDraft) {
                  <div class="box">
                    <div class="r sp">
                      <h3>AI draft</h3>
                      <span class="m sm">Only you see this</span>
                    </div>
                    <p dir="auto" style="white-space: pre-line">{{ s.aiFeedbackDraft }}</p>
                    <div><button class="b s" type="button" (click)="f.set('feedback', s.aiFeedbackDraft)">Use this draft</button></div>
                  </div>
                }
                <form class="c" novalidate (submit)="grade($event)">
                  <div class="r" style="align-items: flex-end">
                    <div style="flex: 0 1 180px"><app-field [f]="f" k="score" [label]="'Score, out of ' + a.maxScore" type="number" step="0.01" /></div>
                    <p class="g" style="padding-bottom: 12px">
                      @if (s.late) {
                        @if (f.value().score === '') {
                          <span class="m">{{ a.penaltyPercent }}% will be taken off for being late.</span>
                        } @else {
                          Final score <strong style="font-size: 24px">{{ final() | num }}</strong> after the {{ a.penaltyPercent }}% late penalty
                        }
                      }
                    </p>
                  </div>
                  <app-field [f]="f" k="feedback" label="Feedback for the student" [rows]="4" />
                  <div><button class="b" [disabled]="f.busy()">{{ s.finalScore !== null ? 'Update grade' : 'Save grade' }}</button></div>
                </form>
              } @else {
                <app-state [of]="answer" />
              }
            </div>
          </div>
        } @else {
          <app-empty title="No submissions yet" text="Answers appear here as students submit them." />
        }
      } @else {
        <app-state [of]="page" />
      }
    </div>
  `,
})
export class GradingPage {
  readonly id = input.required<string>();
  readonly submission = input<string>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly session = inject(Session);
  private readonly router = inject(Router);
  protected readonly drafting = signal(false);
  protected readonly page = load<AssignmentPage>(() => '/assignments/' + this.id());
  protected readonly rows = computed(() =>
    [...(this.page.data()?.submissions ?? [])].sort(
      (a, b) => Number(a.finalScore !== null) - Number(b.finalScore !== null) || a.submittedAt.localeCompare(b.submittedAt),
    ),
  );
  private readonly picked = signal<number | null>(null);
  protected readonly current = computed(() => {
    const wanted = this.picked() ?? Number(this.submission());
    return this.rows().find((row) => row.id === wanted)?.id ?? this.rows()[0]?.id;
  });
  protected readonly answer = load<Submission>(() => (this.current() ? '/submissions/' + this.current() : undefined));
  protected readonly f = new Form({ score: '', feedback: '' });
  protected readonly heading = computed(() => {
    const waiting = this.rows().filter((row) => row.finalScore === null).length;
    return this.rows().length ? `${waiting} to grade, ${this.rows().length - waiting} graded.` : 'Nobody has submitted yet.';
  });
  protected readonly final = computed(
    () => Math.round(Number(this.f.value().score) * (100 - (this.page.data()?.penaltyPercent ?? 0))) / 100,
  );

  constructor() {
    const answerId = computed(() => this.answer.data()?.id);
    effect(() => {
      if (answerId()) {
        const answer = untracked(this.answer.data)!;
        untracked(() => this.f.reset({ score: answer.score === null ? '' : String(answer.score), feedback: answer.feedback ?? '' }));
      }
    });
  }

  protected open(id: number): void {
    this.picked.set(id);
    this.router.navigate([], { queryParams: { submission: id }, replaceUrl: true });
  }

  protected grade(event: Event): void {
    const max = this.page.data()!.maxScore;
    this.f.submit(
      event,
      (v) => ({
        score: (String(v.score).trim() === '' || !(Number(v.score) >= 0 && Number(v.score) <= max)) && `Enter 0 to ${max}`,
        feedback: !v.feedback.trim() && 'Write feedback for the student',
      }),
      async (v) => {
        const id = this.current()!;
        const saved = await this.api.put<Submission>(`/submissions/${id}/grade`, { score: Number(v.score), feedback: v.feedback.trim() });
        const next = this.rows().find((row) => row.finalScore === null && row.id !== id);
        this.picked.set(next?.id ?? id);
        if (!next) {
          this.answer.set(saved);
        }
        this.page.reload();
        this.session.reloadBadges();
        this.ui.say(next ? 'Grade saved. Here is the next answer.' : 'Grade saved.');
      },
    );
  }

  protected async draft(): Promise<void> {
    this.drafting.set(true);
    const drafts = this.api.post<DraftSummary>(`/assignments/${this.id()}/ai-feedback`).then((summary) => {
      this.page.reload();
      this.answer.reload();
      this.ui.say(
        summary.total
          ? `${plural(summary.succeeded, 'draft')} ready${summary.failed ? `, ${summary.failed} failed. Try again in a minute` : ''}.`
          : 'Every answer already has a draft or a grade.',
        summary.failed > 0,
      );
    });
    await this.ui.run(drafts);
    this.drafting.set(false);
  }
}
