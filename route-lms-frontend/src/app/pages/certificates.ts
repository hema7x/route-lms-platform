import { Component, computed, effect, inject, input, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { load } from '../core/api';
import { Certificate, LeaderboardEntry, MyCertificate } from '../core/models';
import { Session } from '../core/session';
import { Form } from '../core/ui';
import { UI } from '../shared/ui';

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (!code() && mine.data()?.length) {
        <app-head title="Your certificates" text="Each one has its own code. Anyone can check it without an account." />
        <div class="cards">
          @for (item of mine.data(); track item.code) {
            <app-card [art]="item.art" [title]="item.courseTitle" [link]="'/certificates/' + item.code">
              <p>Final grade <strong>{{ item.finalGrade.toFixed(2) }}</strong></p>
              <p class="m">Code {{ item.code }}</p>
            </app-card>
          }
        </div>
        <h2>Verify a certificate</h2>
      } @else {
        <app-head title="Verify a certificate" text="Enter the 8-character code from the certificate email. You do not need an account." />
      }
      <form class="r" style="align-items: flex-end; max-width: 560px" novalidate (submit)="verify($event)">
        <div class="g"><app-field [f]="f" k="code" label="Certificate code" placeholder="K7M2QX9A" [max]="8" /></div>
        <button class="b" style="min-height: 48px">Verify</button>
      </form>
      @if (code()) {
        @if (found.data(); as c) {
          <section class="cert" aria-label="Result">
            <svg viewBox="0 0 1150 60" width="100%" height="60" preserveAspectRatio="none" aria-hidden="true">
              <path d="M0 40H520L550 14H1150" fill="none" stroke="#3ddc97" stroke-width="12" />
            </svg>
            <div>
              <span style="color: #8df0c4; font-weight: 700">Valid certificate</span>
              <strong class="nm">{{ c.studentName }}</strong>
              <span
                >passed <strong>{{ c.courseTitle }}</strong></span
              >
              <div class="r" style="gap: 8px 40px; margin-top: 10px">
                <span
                  >Final grade <strong>{{ c.finalGrade.toFixed(2) }}</strong></span
                >
                <span
                  >Issued <strong>{{ c.issuedAt | day }}</strong></span
                >
                <span
                  >Code <strong>{{ code()!.toUpperCase() }}</strong></span
                >
              </div>
            </div>
          </section>
          <div><button class="b s" type="button" (click)="print()">Print or save as PDF</button></div>
        } @else if (found.problem()?.status === 404) {
          <p class="al" role="alert">No certificate has this code. Check it and try again.</p>
        } @else {
          <app-state [of]="found" />
        }
      }
    </div>
  `,
})
export class CertificatesPage {
  readonly code = input<string>();
  private readonly router = inject(Router);
  private readonly session = inject(Session);
  protected readonly mine = load<MyCertificate[]>(() => (this.session.role() === 'STUDENT' && !this.session.pending() ? '/certificates/mine' : undefined));
  protected readonly found = load<Certificate>(() => (this.code() ? '/certificates/verify/' + encodeURIComponent(this.code()!.toUpperCase()) : undefined));
  protected readonly f = new Form({ code: '' });

  constructor() {
    effect(() => {
      const code = this.code() ?? '';
      untracked(() => this.f.reset({ code: code.toUpperCase() }));
    });
  }

  protected verify(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ code: !/^[A-Z0-9]{8}$/i.test(v.code.trim()) && 'Enter all 8 letters and digits' }),
      (v) => this.router.navigateByUrl('/certificates/' + v.code.trim().toUpperCase()),
    );
  }

  protected print(): void {
    window.print();
  }
}

const PLACES = ['first', 'second', 'third', 'fourth', 'fifth', 'sixth', 'seventh', 'eighth', 'ninth', 'tenth'];

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (board.data(); as rows) {
        <app-head [title]="title()" text="Top 10 by final grade; ties go by name." />
        @if (rows.length) {
          <ol class="lb box" style="gap: 0">
            @for (row of rows; track row.rank) {
              <li [class.me]="row.me">
                <b>{{ row.rank }}</b>
                <div>
                  <p [style.width.%]="Math.max(row.finalGrade, 45)">
                    <span>{{ row.studentName }}{{ row.me ? ' (you)' : '' }}</span
                    ><span>{{ row.finalGrade.toFixed(2) }}</span>
                  </p>
                </div>
              </li>
            }
          </ol>
        } @else {
          <app-empty title="No grades yet" text="Grades appear when the group closes." />
        }
      } @else {
        <app-state [of]="board" />
      }
    </div>
  `,
})
export class LeaderboardPage {
  readonly id = input.required<string>();
  protected readonly Math = Math;
  protected readonly board = load<LeaderboardEntry[]>(() => `/cohorts/${this.id()}/leaderboard`);
  protected readonly title = computed(() => {
    const mine = this.board.data()?.find((row) => row.me);
    return mine ? `You finished ${PLACES[mine.rank - 1]}` : 'Leaderboard';
  });
}
