import { Component, computed, inject, input, signal } from '@angular/core';
import { Api, load } from '../core/api';
import { past, plural } from '../core/format';
import { AssignmentPage, StudentAssignment } from '../core/models';
import { Session } from '../core/session';
import { Form, Ui, tooBig } from '../core/ui';
import { back } from '../shared/graphics';
import { UI } from '../shared/ui';

const KINDS = ['todo', 'sent', 'graded'];
const kind = (task: StudentAssignment) => (task.finalScore !== null ? 'graded' : task.submissionId ? 'sent' : 'todo');

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (work.data()) {
        <app-head title="Assignments" [text]="count('todo') ? (count('todo') | plural: 'assignment') + ' left to submit.' : 'You have submitted everything.'" />
        <app-pills [options]="filters()" [(value)]="filter" />
        @if (shown().length) {
          <div class="c">
            @for (task of shown(); track task.id) {
              @let k = kind(task);
              <div class="box as">
                <span class="cv2" [style.background]="back(task.art)"><svg preserveAspectRatio="xMidYMid slice" [cover]="task.art"></svg></span>
                <div class="g c" style="gap: 4px">
                  <h3>
                    <a [routerLink]="'/assignments/' + task.id" dir="auto">{{ task.title }}</a>
                  </h3>
                  <span class="m sm">{{ task.courseTitle }}, {{ task.maxScore | plural: 'point' }}</span>
                  <span class="sm">
                    Due {{ task.dueAt | moment }}
                    @if (k === 'todo' && !past(task.dueAt)) {
                      <strong>({{ left(task.dueAt) }})</strong>
                    }
                  </span>
                </div>
                @if (k === 'graded') {
                  <div style="text-align: right">
                    <strong style="font-size: 28px; line-height: 1.1">{{ task.finalScore! | num }}</strong> of {{ task.maxScore }}<br /><span chip="GRADED"></span>
                  </div>
                } @else {
                  <span [chip]="k === 'sent' ? 'SUBMITTED' : past(task.dueAt) ? 'OVERDUE' : 'TODO'"></span>
                }
                <a class="b" [class.s]="k !== 'todo'" [routerLink]="'/assignments/' + task.id">{{ k === 'todo' ? (task.accessActive ? 'Submit' : 'Open') : 'View' }}</a>
              </div>
            }
          </div>
        } @else {
          <app-empty title="Nothing here" [text]="filter() ? 'Choose another filter to see the rest.' : 'Assignments from your groups appear here.'" />
        }
      } @else {
        <app-state [of]="work" />
      }
    </div>
  `,
})
export class StudentAssignmentsPage {
  protected readonly back = back;
  protected readonly past = past;
  protected readonly kind = kind;
  protected readonly work = load<StudentAssignment[]>(() => '/assignments/mine');
  protected readonly filter = signal('');
  protected readonly filters = computed(() => [
    ['', 'All'] as const,
    ['todo', `To do (${this.count('todo')})`] as const,
    ['sent', `Waiting for a grade (${this.count('sent')})`] as const,
    ['graded', `Graded (${this.count('graded')})`] as const,
  ]);
  protected readonly shown = computed(() =>
    (this.work.data() ?? [])
      .filter((task) => !this.filter() || kind(task) === this.filter())
      .sort((a, b) => KINDS.indexOf(kind(a)) - KINDS.indexOf(kind(b)) || a.dueAt.localeCompare(b.dueAt)),
  );

  protected count(wanted: string): number {
    return (this.work.data() ?? []).filter((task) => kind(task) === wanted).length;
  }

  protected left(due: string): string {
    const days = Math.round((new Date(due).setHours(0, 0, 0, 0) - new Date().setHours(0, 0, 0, 0)) / 86_400_000);
    return days < 1 ? 'today' : plural(days, 'day') + ' left';
  }
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (page.data(); as a) {
        <p>
          <a routerLink="/assignments">Assignments</a>, <a [routerLink]="'/groups/' + a.cohortId">{{ a.courseTitle }}</a>
        </p>
        <app-head [title]="a.title" [text]="a.description" />
        <div class="gr box" style="display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 180px), 1fr))">
          @for (fact of facts(); track fact[0]) {
            <div>
              <div class="m sm">{{ fact[0] }}</div>
              <strong style="font-size: 18px">{{ fact[1] }}</strong>
            </div>
          }
        </div>
        @if (a.file) {
          <app-file-row [file]="a.file" />
        }
        @if (a.mySubmission; as s) {
          <div class="two">
            <div class="c">
              <div class="r">
                <h2>Your answer</h2>
                @if (s.late) {
                  <span chip="LATE"></span>
                }
              </div>
              <pre dir="auto">{{ s.content }}</pre>
              @if (s.file) {
                <app-file-row [file]="s.file" />
              }
              <p class="m">Submitted {{ s.submittedAt | moment }}</p>
            </div>
            @if (s.finalScore !== null) {
              <div class="box q">
                <div class="r sp">
                  <h2>Your result</h2>
                  <span chip="GRADED"></span>
                </div>
                <p><strong style="font-size: 56px; line-height: 1">{{ s.finalScore | num }}</strong> of {{ a.maxScore }}</p>
                @if (s.finalScore !== s.score) {
                  <p>Scored {{ s.score! | num }}. Submitted late, so {{ a.penaltyPercent }}% was taken off.</p>
                }
                <p>
                  <strong>Feedback from {{ a.instructorName }}</strong
                  ><br /><span dir="auto" style="white-space: pre-line">{{ s.feedback }}</span>
                </p>
              </div>
            } @else {
              <div class="box q">
                <h2>Waiting for a grade</h2>
                <p>{{ a.instructorName }} will grade your answer. The result appears here.</p>
              </div>
            }
          </div>
        } @else if (late() && a.latePolicy === 'REJECT_LATE') {
          <p class="al">The deadline has passed and this assignment does not accept late submissions.</p>
        } @else if (!a.canSubmit) {
          <p class="al">This group has ended, or you are no longer active in it, so you cannot submit.</p>
        } @else {
          <form class="c" novalidate (submit)="send($event)">
            @if (late()) {
              <p class="al y">The deadline has passed. {{ a.penaltyPercent }}% will be taken off your score.</p>
            }
            <app-field [f]="f" k="content" label="Your answer" [rows]="9" />
            <app-file [f]="f" k="files" label="Attach a file (optional)" hint="PDF, ZIP or code, up to 20 MB" />
            <div class="r">
              <button class="b" [disabled]="f.busy()">{{ f.busy() ? 'Submitting…' : 'Submit answer' }}</button><span class="m">You can submit once.</span>
            </div>
          </form>
        }
      } @else {
        <app-state [of]="page" />
      }
    </div>
  `,
})
export class StudentAssignmentPage {
  readonly id = input.required<string>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly session = inject(Session);
  protected readonly page = load<AssignmentPage>(() => '/assignments/' + this.id());
  protected readonly late = computed(() => past(this.page.data()?.dueAt ?? 0));
  protected readonly facts = computed(() => {
    const a = this.page.data()!;
    return [
      ['Due', new Date(a.dueAt).toLocaleString('en-GB', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' })],
      ['Points', a.maxScore],
      ['Late work', a.latePolicy === 'REJECT_LATE' ? 'Not accepted' : `Accepted, minus ${a.penaltyPercent}%`],
      ['Attempts', 'One, no edits after'],
    ];
  });
  protected readonly f = new Form({ content: '', files: [] as File[] });

  protected send(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ content: !v.content.trim() && !v.files.length && 'Write your answer or add a file', files: tooBig(v.files) }),
      async (v) => {
        if (!(await this.ui.ask('Submit your answer?', 'You can submit once, and you cannot edit it after.', 'Submit', 'Keep writing'))) {
          return;
        }
        const file = v.files[0] ? await this.api.upload(v.files[0]) : null;
        await this.api.post(`/assignments/${this.id()}/submissions`, { content: v.content, fileId: file?.id ?? null });
        this.page.reload();
        this.session.reloadBadges();
        this.ui.say('Your answer is in.');
      },
    );
  }
}
