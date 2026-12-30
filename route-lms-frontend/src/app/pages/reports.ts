import { Component, computed, inject, input } from '@angular/core';
import { Router } from '@angular/router';
import { Api, load } from '../core/api';
import { LearningItem, Support } from '../core/models';
import { Session } from '../core/session';
import { Form, Ui, tooBig } from '../core/ui';
import { Option } from '../shared/forms';
import { UI } from '../shared/ui';

const TYPES: Record<string, string> = {
  LESSON: 'Problem with a lesson',
  GRADE: 'Question about a grade',
  GROUP: 'Problem in the group',
  TECH: 'The site is not working',
  OTHER: 'Something else',
};

@Component({
  selector: 'app-report-rows',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <ul class="panel todo">
      @for (r of reports(); track r.id) {
        <li>
          <div class="g">
            <a [routerLink]="'/reports/' + r.id" dir="auto">{{ r.subject }}</a
            ><br />
            <span class="m sm">{{ student() ? 'To ' + (r.recipient?.name ?? 'Administration') : 'From ' + r.author.name }}{{ r.courseTitle ? ', ' + r.courseTitle : '' }}, {{ r.createdAt | ago }}</span>
            @if (!student()) {
              <p class="sm ell" dir="auto" style="margin-top: 4px">{{ r.content }}</p>
            }
          </div>
          <span [chip]="r.status === 'WAITING' && !student() ? 'NEW' : r.status"></span>
          @if (!student()) {
            <a class="b" [class.s]="!r.waitingForMe" [routerLink]="'/reports/' + r.id">{{ r.waitingForMe ? 'Reply' : 'Open' }}</a>
          }
        </li>
      }
    </ul>
  `,
})
export class ReportRows {
  readonly reports = input.required<Support[]>();
  readonly student = input.required<boolean>();
}

@Component({
  imports: [UI, ReportRows],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (reports.data(); as list) {
        @if (student()) {
          <app-head title="Reports" text="Tell your instructor or the administration about a problem, and follow the reply here." />
          <div class="two" style="grid-template-columns: repeat(auto-fit, minmax(min(100%, 360px), 1fr))">
            <form class="box" novalidate (submit)="send($event)">
              <h2>Send a report</h2>
              <app-select [f]="f" k="recipient" label="Send to" [options]="people()" />
              <app-select [f]="f" k="type" label="What is it about?" [options]="types" />
              <app-field [f]="f" k="subject" label="Subject" [max]="120" />
              <app-field [f]="f" k="content" label="What happened?" [rows]="5" [max]="2000" />
              <app-file [f]="f" k="files" label="Screenshot or file (optional)" hint="Up to 20 MB" />
              <button class="b" [disabled]="f.busy()">Send report</button>
            </form>
            <div class="c">
              <h2>Sent reports</h2>
              @if (list.length) {
                <app-report-rows [reports]="list" [student]="true" />
              } @else {
                <p class="m">You have not sent any reports.</p>
              }
            </div>
          </div>
        } @else {
          <app-head title="Reports" [text]="open() ? (open() | plural: 'open report') + ' from students.' : 'No open reports.'" />
          @if (list.length) {
            <app-report-rows [reports]="list" [student]="false" />
          } @else {
            <app-empty title="No reports yet" text="When a student reports a problem to you, it appears here." />
          }
        }
      } @else {
        <app-state [of]="reports" />
      }
    </div>
  `,
})
export class ReportsPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  protected readonly student = computed(() => this.session.role() === 'STUDENT');
  private readonly session = inject(Session);
  protected readonly reports = load<Support[]>(() => '/reports');
  private readonly learning = load<LearningItem[]>(() => (this.student() ? '/learning' : undefined));
  protected readonly open = computed(() => (this.reports.data() ?? []).filter((report) => report.status !== 'SOLVED').length);
  protected readonly types: Option[] = Object.entries(TYPES);
  protected readonly people = computed((): Option[] => [
    ['', 'Administration'],
    ...(this.learning.data() ?? [])
      .filter((item) => item.status !== 'WITHDRAWN')
      .map((item): Option => [item.cohortId, `${item.instructor.name}, ${item.courseTitle}`]),
  ]);
  protected readonly f = new Form({ recipient: '', type: 'LESSON', subject: '', content: '', files: [] as File[] });

  protected send(event: Event): void {
    this.f.submit(
      event,
      (v) => ({
        subject: !v.subject.trim() && 'Write a short subject',
        content: v.content.trim().length < 10 && 'Describe the problem in at least 10 characters',
        files: tooBig(v.files),
      }),
      async (v) => {
        const file = v.files[0] ? await this.api.upload(v.files[0]) : null;
        const report = await this.api.post<Support>('/reports', {
          cohortId: v.recipient || null,
          type: v.type,
          subject: v.subject,
          content: v.content,
          fileId: file?.id ?? null,
        });
        await this.router.navigateByUrl('/reports/' + report.id);
        this.ui.say('Report sent. We will notify you when there is a reply.');
      },
    );
  }
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (report.data(); as r) {
        @let own = r.author.id === me();
        <p><a routerLink="/reports">Reports</a></p>
        <app-head [title]="r.subject" [text]="types[r.type] + '. ' + (own ? 'Sent to ' + (r.recipient?.name ?? 'Administration') : 'From ' + r.author.name) + (r.courseTitle ? ', ' + r.courseTitle : '') + '.'">
          <span [chip]="r.status === 'WAITING' && !own ? 'NEW' : r.status"></span>
          @if (r.status !== 'SOLVED') {
            <button class="b s" type="button" (click)="solve()">Mark as solved</button>
          }
        </app-head>
        <div class="box" style="max-width: 860px; gap: 22px">
          @for (line of lines(); track $index) {
            @let mine = line.author.id === me();
            <div class="ms" [class.me]="mine">
              @if (!mine) {
                <span [avatar]="line.author" [size]="36"></span>
              }
              <div>
                <small
                  ><strong>{{ mine ? 'You' : line.author.name }}</strong> {{ line.createdAt | moment }}</small
                >
                <p dir="auto" style="white-space: pre-line">{{ line.content }}</p>
                @if ($first && r.file) {
                  <app-file-row [file]="r.file" />
                }
              </div>
            </div>
          }
          <form class="c" novalidate (submit)="reply($event)">
            <app-field [f]="f" k="content" [label]="r.status === 'SOLVED' ? 'Reply to open it again' : own ? 'Reply' : 'Your reply to ' + r.author.name" [rows]="3" [max]="2000" />
            <div><button class="b" [disabled]="f.busy()">Send reply</button></div>
          </form>
        </div>
      } @else {
        <app-state [of]="report" />
      }
    </div>
  `,
})
export class ReportPage {
  readonly id = input.required<string>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly session = inject(Session);
  protected readonly types = TYPES;
  protected readonly me = computed(() => this.session.user()?.id);
  protected readonly report = load<Support>(() => '/reports/' + this.id());
  protected readonly lines = computed(() => {
    const report = this.report.data()!;
    return [report, ...report.replies];
  });
  protected readonly f = new Form({ content: '' });

  protected reply(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ content: !v.content.trim() && 'Write a reply first' }),
      async (v) => {
        this.report.set(await this.api.post<Support>(`/reports/${this.id()}/replies`, v));
        this.f.reset();
        this.session.reloadBadges();
        this.ui.say('Reply sent.');
      },
    );
  }

  protected solve(): void {
    const solved = this.api.post<Support>(`/reports/${this.id()}/solve`).then((report) => {
      this.report.set(report);
      this.session.reloadBadges();
    });
    this.ui.run(solved, 'Marked as solved.');
  }
}
