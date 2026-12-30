import { Component, inject, input, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { Api } from '../core/api';
import { Session } from '../core/session';
import { Theme } from '../core/theme';
import { Form, Ui, badEmail, badName, badPassword, badPhone, mobile } from '../core/ui';
import { UI } from '../shared/ui';
import { Icon, Logo } from '../shared/graphics';

@Component({
  selector: 'app-gate',
  imports: [RouterLink, RouterLinkActive, Icon, Logo],
  host: { class: 'ct' },
  template: `
    <div class="gate">
      <button type="button" class="gt2 thm" (click)="theme.toggle()" aria-label="Switch between light and dark">
        <svg icon="moon" class="dk"></svg><svg icon="sun" class="lt"></svg>
        <span class="dk">Dark mode</span><span class="lt">Light mode</span>
      </button>
      <svg class="bg" viewBox="0 0 1280 800" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
        <g fill="none" stroke-width="26" stroke-linejoin="round">
          <path d="M-40 720H300L560 460H820L1100 180H1320" stroke="#123a8c" />
          <path d="M-40 130H180L420 370H760L960 570H1320" stroke="#0f3380" />
          <path d="M-40 640H220L480 380V-40" stroke="#103686" />
        </g>
        <g fill="#0b2a6b" stroke="#1c4aa6" stroke-width="8">
          <circle cx="300" cy="720" r="19" />
          <circle cx="820" cy="460" r="19" />
          <circle cx="420" cy="370" r="19" />
          <circle cx="960" cy="570" r="19" />
          <circle cx="180" cy="130" r="19" />
        </g>
      </svg>
      <div class="brand">
        <svg logo class="mk" width="210"></svg>
        <h1 tabindex="-1">Route LMS</h1>
        <p>Your courses, groups and certificates, one stop after another.</p>
      </div>
      <div class="door">
        <nav class="tabs" aria-label="Account" style="flex: none">
          <a routerLink="/login" routerLinkActive ariaCurrentWhenActive="page">Log in</a>
          <a routerLink="/register" routerLinkActive ariaCurrentWhenActive="page">Register</a>
        </nav>
        <ng-content />
        <p class="sm" style="text-align: center"><a routerLink="/certificates">Verify a certificate</a> without an account</p>
      </div>
    </div>
  `,
})
export class Gate {
  protected readonly theme = inject(Theme);
}

@Component({
  imports: [Gate, UI],
  host: { class: 'ct' },
  template: `
    <app-gate>
      <form class="c" novalidate (submit)="login($event)">
        <h2>Welcome back</h2>
        @if (f.errors()['login']; as error) {
          <p class="al" role="alert">{{ error }}</p>
        }
        <app-field [f]="f" k="email" label="Email" type="email" autocomplete="username" />
        <app-password [f]="f" autocomplete="current-password" />
        <div class="r sp">
          <label class="r sm" style="gap: 8px; font-weight: 500">
            <input type="checkbox" class="cb" [checked]="f.value().remember" (change)="f.set('remember', !f.value().remember)" />
            Remember me
          </label>
          <a class="sm" routerLink="/forgot-password">Forgot password?</a>
        </div>
        <button class="b" [disabled]="f.busy()">{{ f.busy() ? 'Logging in…' : 'Log in' }}</button>
      </form>
    </app-gate>
  `,
})
export class LoginPage {
  readonly next = input('');
  private readonly session = inject(Session);
  private readonly router = inject(Router);
  protected readonly f = new Form({ email: '', password: '', remember: true });

  protected login(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ email: badEmail(v.email), password: !v.password && 'Enter your password' }),
      async (v) => {
        await this.session.login(v.email.trim(), v.password, v.remember);
        const next = this.next();
        await this.router.navigateByUrl(next?.startsWith('/') && !next.startsWith('//') ? next : '/home');
      },
      (problem) =>
        problem.status === 401
          ? { login: 'Wrong email or password' }
          : problem.code === 'ACCOUNT_SUSPENDED'
            ? { login: problem.message + '.' }
            : undefined,
    );
  }
}

@Component({
  imports: [Gate, UI],
  host: { class: 'ct' },
  template: `
    <app-gate>
      <form class="c" novalidate (submit)="register($event)">
        <h2>Create your account</h2>
        <app-kind [f]="f" k="kind" label="I want to" [options]="kinds" />
        <app-field [f]="f" k="fullName" label="Full name" autocomplete="name" />
        <app-field [f]="f" k="email" label="Email" type="email" autocomplete="email" />
        <app-field [f]="f" k="phone" label="Mobile (optional)" type="tel" placeholder="01012345678" autocomplete="tel" />
        <app-password [f]="f" hint="At least 8 characters, with a letter and a digit." />
        @if (f.value().kind === 'teach') {
          <app-field [f]="f" k="bio" label="What do you teach, and what is your experience?" [rows]="3" [max]="300" hint="An administrator reads this before approving your account." />
        }
        <button class="b" [disabled]="f.busy()">{{ f.busy() ? 'Creating…' : 'Create account' }}</button>
      </form>
    </app-gate>
  `,
})
export class RegisterPage {
  private readonly api = inject(Api);
  private readonly session = inject(Session);
  private readonly router = inject(Router);
  private readonly ui = inject(Ui);
  protected readonly kinds = [
    ['learn', 'Learn', 'courses'],
    ['teach', 'Teach', 'teach'],
  ] as const;
  protected readonly f = new Form({ kind: 'learn', fullName: '', email: '', phone: '', password: '', bio: '' });

  protected register(event: Event): void {
    this.f.submit(
      event,
      (v) => ({
        fullName: badName(v.fullName),
        email: badEmail(v.email),
        phone: badPhone(v.phone),
        password: badPassword(v.password),
        bio: v.kind === 'teach' && v.bio.trim().length < 20 && 'Write at least 20 characters',
      }),
      async (v) => {
        const teacher = v.kind === 'teach';
        await this.api.post('/auth/register', {
          fullName: v.fullName.trim(),
          email: v.email.trim(),
          password: v.password,
          phone: mobile(v.phone) || null,
          teacher,
          bio: teacher ? v.bio.trim() : null,
        });
        await this.session.login(v.email.trim(), v.password, true);
        await this.router.navigateByUrl(teacher ? '/application' : '/home');
        if (!teacher) {
          this.ui.say(`Welcome, ${v.fullName.trim()}. Pick a course to start.`);
        }
      },
      (problem) => (problem.status === 409 ? { email: 'This email is already registered' } : undefined),
    );
  }
}

@Component({
  imports: [Gate, UI],
  host: { class: 'ct' },
  template: `
    <app-gate>
      @if (sent(); as email) {
        <div class="c">
          <h2>Check your email</h2>
          <p>If {{ email }} has an account, a reset link is on its way. It works for 30 minutes.</p>
          <a routerLink="/login">Back to log in</a>
        </div>
      } @else {
        <form class="c" novalidate (submit)="send($event)">
          <h2>Reset your password</h2>
          <p class="m">Enter your email and we will send you a link.</p>
          <app-field [f]="f" k="email" label="Email" type="email" autocomplete="username" />
          <button class="b" [disabled]="f.busy()">Send the link</button>
          <a routerLink="/login">Back to log in</a>
        </form>
      }
    </app-gate>
  `,
})
export class ForgotPasswordPage {
  private readonly api = inject(Api);
  protected readonly f = new Form({ email: '' });
  protected readonly sent = signal('');

  protected send(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ email: badEmail(v.email) }),
      async (v) => {
        await this.api.post('/auth/forgot-password', { email: v.email.trim() });
        this.sent.set(v.email.trim());
      },
    );
  }
}

@Component({
  imports: [Gate, UI],
  host: { class: 'ct' },
  template: `
    <app-gate>
      <form class="c" novalidate (submit)="save($event)">
        <h2>Choose a new password</h2>
        @if (f.errors()['link']; as error) {
          <p class="al" role="alert">{{ error }} <a routerLink="/forgot-password">Send a new link</a></p>
        }
        <app-password [f]="f" label="New password" hint="At least 8 characters, with a letter and a digit." />
        <button class="b" [disabled]="f.busy()">Save password</button>
      </form>
    </app-gate>
  `,
})
export class ResetPasswordPage {
  readonly token = input('');
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly ui = inject(Ui);
  protected readonly f = new Form({ password: '' });

  protected save(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ link: !this.token() && 'This link is not complete.', password: badPassword(v.password) }),
      async (v) => {
        await this.api.post('/auth/reset-password', { token: this.token(), password: v.password });
        await this.router.navigateByUrl('/login');
        this.ui.say('Password changed. Log in with the new one.');
      },
      (problem) => (problem.status === 422 ? { link: 'This link has expired or was already used.' } : undefined),
    );
  }
}
