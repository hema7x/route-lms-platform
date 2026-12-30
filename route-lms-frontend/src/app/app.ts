import { Component, ElementRef, computed, effect, inject, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map, tap } from 'rxjs';
import { Badges, Role } from './core/models';
import { Session } from './core/session';
import { Theme } from './core/theme';
import { Ui } from './core/ui';
import { IconName } from './shared/art';
import { Avatar, Icon, Logo } from './shared/graphics';

interface NavItem {
  path: string;
  text: string;
  icon: IconName;
  count?: keyof Badges;
}

const item = (path: string, text: string, icon = path as IconName, count?: keyof Badges): NavItem => ({ path, text, icon, count });

const NAV: Record<Role, NavItem[]> = {
  STUDENT: [
    item('home', 'Home'),
    item('courses', 'Courses'),
    item('videos', 'Videos', 'play'),
    item('assignments', 'Assignments', 'assignments', 'assignments'),
    item('groups', 'Groups', 'groups', 'groups'),
    item('schedule', 'Schedule'),
    item('reports', 'Reports'),
    item('certificates', 'Certificates'),
    item('profile', 'Profile'),
  ],
  INSTRUCTOR: [
    item('home', 'Home'),
    item('students', 'Students'),
    item('groups', 'Groups', 'groups', 'groups'),
    item('assignments', 'Assignments', 'assignments', 'assignments'),
    item('materials', 'Materials'),
    item('reports', 'Reports', 'reports', 'reports'),
    item('schedule', 'Schedule'),
    item('courses', 'Catalog', 'catalog'),
    item('profile', 'Profile'),
  ],
  ADMIN: [
    item('home', 'Overview', 'overview'),
    item('groups', 'Groups'),
    item('people', 'People'),
    item('courses', 'Courses', 'catalog'),
    item('payments', 'Payments', 'payments', 'payments'),
    item('reports', 'Reports', 'reports', 'reports'),
    item('profile', 'Profile'),
  ],
};

const WAITING = [item('application', 'Application'), item('profile', 'Profile')];

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Avatar, Icon, Logo],
  template: `
    @if (session.user(); as user) {
      <header class="top" id="top">
        <div class="side">
          <a class="logo" routerLink="/home"><svg logo width="38"></svg>Route LMS</a>
          <nav aria-label="Main" #nav>
            @for (link of links(); track link.path) {
              <a [routerLink]="'/' + link.path" routerLinkActive ariaCurrentWhenActive="page">
                <svg [icon]="link.icon"></svg>{{ link.text }}
                @if (link.count && session.badges()[link.count]; as count) {
                  <b [attr.aria-label]="count + ' waiting'">{{ count }}</b>
                }
              </a>
            }
          </nav>
          <button type="button" class="out thm" (click)="theme.toggle()" aria-label="Switch between light and dark">
            <svg icon="moon" class="dk"></svg><svg icon="sun" class="lt"></svg>
          </button>
          <a class="out nb" routerLink="/notifications" aria-label="Notifications">
            <svg icon="notifications"></svg>
            @if (session.badges().notifications; as count) {
              <b>{{ count }}</b>
            }
          </a>
          <div class="who">
            <a routerLink="/profile" aria-label="Your profile">
              <span [avatar]="{ id: user.id, name: user.fullName, photoUrl: user.photoUrl }"></span>
              <div>
                <strong>{{ user.fullName }}</strong><small>{{ roles[user.role] }}</small>
              </div>
            </a>
          </div>
          <button class="out" type="button" (click)="session.logout()" aria-label="Log out">
            <svg icon="logout"></svg><span>Log out</span>
          </button>
        </div>
      </header>
      <div id="bar">
        <button type="button" class="out thm" (click)="theme.toggle()" aria-label="Switch between light and dark">
          <svg icon="moon" class="dk"></svg><svg icon="sun" class="lt"></svg>
          <span class="dk">Dark mode</span><span class="lt">Light mode</span>
        </button>
        <a class="out nb" routerLink="/notifications" routerLinkActive ariaCurrentWhenActive="page" [attr.aria-label]="'Notifications, ' + session.badges().notifications + ' unread'">
          <svg icon="notifications"></svg><span>Notifications</span>
          @if (session.badges().notifications; as count) {
            <b>{{ count }}</b>
          }
        </a>
      </div>
    } @else if (open()) {
      <header class="top" id="top">
        <div class="in">
          <a class="logo" routerLink="/login"><svg logo width="38"></svg>Route LMS</a>
          <span class="g"></span>
          <button type="button" class="bt2 thm" (click)="theme.toggle()" aria-label="Switch between light and dark">
            <svg icon="moon" class="dk"></svg><svg icon="sun" class="lt"></svg>
          </button>
          <a class="b s" routerLink="/login">Log in</a>
          <a class="b" routerLink="/register">Register</a>
        </div>
      </header>
    }
    <main id="app"><router-outlet /></main>
    <div id="to" role="status" aria-live="polite" [class.e]="ui.toast()?.bad">{{ ui.toast()?.text }}</div>
    <dialog #dialog aria-labelledby="dt" (close)="ui.question() && ui.reply(false)">
      @if (ui.question(); as question) {
        <div class="c">
          <h2 id="dt">{{ question.title }}</h2>
          <p>{{ question.text }}</p>
          <div class="r">
            <button class="b" type="button" (click)="ui.reply(true)">{{ question.yes }}</button>
            <button class="b s" type="button" (click)="ui.reply(false)">{{ question.no }}</button>
          </div>
        </div>
      }
    </dialog>
  `,
})
export class App {
  protected readonly session = inject(Session);
  protected readonly theme = inject(Theme);
  protected readonly ui = inject(Ui);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private readonly nav = viewChild<ElementRef<HTMLElement>>('nav');

  protected readonly roles = { STUDENT: 'Student', INSTRUCTOR: 'Instructor', ADMIN: 'Administrator' };
  protected readonly links = computed(() => (this.session.pending() ? WAITING : NAV[this.session.role() ?? 'STUDENT']));

  private readonly url = toSignal(
    inject(Router).events.pipe(
      filter((event) => event instanceof NavigationEnd),
      tap(() => this.arrived()),
      map((event) => event.urlAfterRedirects),
    ),
    { initialValue: '' },
  );
  protected readonly open = computed(() => this.url().startsWith('/certificates'));

  constructor() {
    effect(() => document.body.classList.toggle('app', this.session.user() !== null));
    effect(() => {
      const element = this.dialog().nativeElement;
      if (this.ui.question()) {
        element.showModal();
      } else {
        element.close();
      }
    });
  }

  private arrived(): void {
    this.session.reloadBadges();
    setTimeout(() => {
      const bar = this.nav()?.nativeElement;
      const active = bar?.querySelector<HTMLElement>('[aria-current]');
      if (bar && active && bar.scrollWidth > bar.clientWidth) {
        bar.scrollLeft = active.offsetLeft - bar.clientWidth / 2 + active.offsetWidth / 2;
      }
    });
  }
}
