import { Component, OnDestroy, computed, inject } from '@angular/core';
import { Router } from '@angular/router';
import { Api, load } from '../core/api';
import { Notification as Note, User } from '../core/models';
import { Session } from '../core/session';
import { Form, Ui, badEmail, badName, badPassword, badPhone, mobile, tooBig } from '../core/ui';
import { UI } from '../shared/ui';

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    @let u = session.user()!;
    <div class="in pg">
      <app-head title="Your profile" text="Change anything you told us about yourself." />
      <div class="two" style="grid-template-columns: repeat(auto-fit, minmax(min(100%, 340px), 1fr))">
        <form class="box" novalidate (submit)="save($event)">
          <h2>Your details</h2>
          <div class="r">
            <span [avatar]="{ id: u.id, name: u.fullName, photoUrl: u.photoUrl }" [size]="80"></span>
            <div class="g"><app-file [f]="f" k="photo" label="Photo" accept="image/png,image/jpeg" hint="JPG or PNG" /></div>
          </div>
          <app-field [f]="f" k="fullName" label="Full name" autocomplete="name" />
          <app-field [f]="f" k="email" label="Email" type="email" hint="You log in with this email." autocomplete="email" />
          <app-field [f]="f" k="phone" label="Mobile (optional)" type="tel" placeholder="01012345678" autocomplete="tel" />
          <app-field [f]="f" k="bio" [label]="u.role === 'INSTRUCTOR' ? 'About you, shown on your courses' : 'About you'" [rows]="3" [max]="300" />
          <div><button class="b" [disabled]="f.busy()">Save changes</button></div>
        </form>
        <div class="c" style="gap: 24px">
          <form class="box" novalidate (submit)="change($event)">
            <h2>Password</h2>
            <app-password [f]="p" k="currentPassword" label="Current password" autocomplete="current-password" />
            <app-password [f]="p" k="newPassword" label="New password" hint="At least 8 characters, with a letter and a digit." />
            <div><button class="b s" [disabled]="p.busy()">Change password</button></div>
          </form>
          <form class="box" novalidate (submit)="choose($event)">
            <h2>Email me about</h2>
            @for (choice of choices; track choice[0]) {
              <label class="op">
                <input type="checkbox" [checked]="e.value()[choice[0]]" (change)="e.set(choice[0], !e.value()[choice[0]])" /><span>{{ choice[1] }}</span>
              </label>
            }
            <div><button class="b s" [disabled]="e.busy()">Save choices</button></div>
          </form>
        </div>
      </div>
    </div>
  `,
})
export class ProfilePage {
  protected readonly session = inject(Session);
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly start = this.session.user()!;
  protected readonly choices = [
    ['grades', 'Grades and feedback'],
    ['news', 'Announcements and live classes'],
    ['posts', 'Replies to my questions'],
    ['due', 'Deadlines, one day before'],
  ] as const;
  protected readonly f = new Form({
    fullName: this.start.fullName,
    email: this.start.email,
    phone: this.start.phone ?? '',
    bio: this.start.bio ?? '',
    photo: [] as File[],
  });
  protected readonly p = new Form({ currentPassword: '', newPassword: '' });
  protected readonly e = new Form({ ...this.start.emails });

  protected save(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ photo: tooBig(v.photo), fullName: badName(v.fullName), email: badEmail(v.email), phone: badPhone(v.phone) }),
      async (v) => {
        if (v.photo[0]) {
          const body = new FormData();
          body.append('file', v.photo[0]);
          this.session.user.set(await this.api.put<User>('/users/me/photo', body));
          this.f.set('photo', []);
        }
        this.session.user.set(
          await this.api.put<User>('/users/me', { fullName: v.fullName.trim(), email: v.email.trim(), phone: mobile(v.phone) || null, bio: v.bio.trim() || null }),
        );
        this.ui.say('Profile saved.');
      },
      (problem) =>
        problem.status === 409
          ? { email: 'Another account uses this email' }
          : problem.status === 422
            ? { photo: 'Choose a JPG or PNG image' }
            : undefined,
    );
  }

  protected change(event: Event): void {
    this.p.submit(
      event,
      (v) => ({ currentPassword: !v.currentPassword && 'Enter your current password', newPassword: badPassword(v.newPassword) }),
      async (v) => {
        await this.api.put('/users/me/password', v);
        const { email } = this.session.user()!;
        await this.session.login(email, v.newPassword, true);
        this.p.reset();
        this.ui.say('Password changed.');
      },
      (problem) => (problem.status === 422 ? { currentPassword: 'This is not your current password' } : undefined),
    );
  }

  protected choose(event: Event): void {
    this.e.submit(
      event,
      () => ({}),
      async (v) => {
        this.session.user.set(await this.api.put<User>('/users/me/emails', v));
        this.ui.say('Choices saved.');
      },
    );
  }
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      <app-head title="Notifications">
        @if (unread()) {
          <button class="b s" type="button" (click)="all()">Mark all as read</button>
        }
      </app-head>
      @if (list.data(); as notes) {
        @if (notes.length) {
          <ul class="panel todo al2">
            @for (note of notes; track note.id) {
              <li [class.new]="!note.read">
                <button type="button" (click)="open(note)">
                  <span>{{ note.text }}</span
                  ><small class="m">{{ note.createdAt | ago }}</small>
                </button>
              </li>
            }
          </ul>
        } @else {
          <app-empty title="Nothing new" text="We will tell you here about grades, replies and announcements." />
        }
      } @else {
        <app-state [of]="list" />
      }
    </div>
  `,
})
export class NotificationsPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly session = inject(Session);
  private readonly router = inject(Router);
  protected readonly list = load<Note[]>(() => '/notifications');
  protected readonly unread = computed(() => this.list.data()?.some((note) => !note.read));

  protected async open(note: Note): Promise<void> {
    if (!note.read) {
      await this.ui.run(this.api.post(`/notifications/${note.id}/read`));
    }
    this.router.navigateByUrl(note.link);
  }

  protected async all(): Promise<void> {
    if (await this.ui.run(this.api.post('/notifications/read-all'))) {
      this.list.reload();
      this.session.reloadBadges();
    }
  }
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    @if (session.user(); as u) {
      <div class="in pg">
        <app-head title="Your application is with us" [text]="'Thanks, ' + (u.fullName | first) + '. An administrator reviews every instructor. You can create courses as soon as yours is approved.'" />
        <div class="box" style="max-width: 640px">
          <div class="r sp">
            <h2>What you sent</h2>
            <span chip="PENDING"></span>
          </div>
          <p dir="auto">{{ u.bio }}</p>
          <div><a class="b s" routerLink="/profile">Edit your profile</a></div>
        </div>
      </div>
    }
  `,
})
export class ApplicationPage implements OnDestroy {
  protected readonly session = inject(Session);
  private readonly router = inject(Router);
  private readonly ui = inject(Ui);
  private readonly timer = setInterval(() => document.hidden || this.check(), 15_000);

  ngOnDestroy(): void {
    clearInterval(this.timer);
  }

  private async check(): Promise<void> {
    await this.session.reloadUser().catch(() => undefined);
    if (this.session.user() && !this.session.pending()) {
      await this.session.refresh();
      this.session.reloadBadges();
      await this.router.navigateByUrl('/home');
      this.ui.say('You are approved. Create your first course.');
    }
  }
}
