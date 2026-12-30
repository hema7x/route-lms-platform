import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { CanActivateFn, CanMatchFn, Router } from '@angular/router';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { API, Api } from './api';
import { AccessToken, Badges, Login, Role, User } from './models';

const KEY = 'route-lms-session';

interface Tokens {
  access: string;
  refresh: string;
}

const NO_BADGES: Badges = { notifications: 0, assignments: 0, groups: 0, reports: 0, payments: 0 };

@Injectable({ providedIn: 'root' })
export class Session {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private tokens: Tokens | null = read();
  private refreshing: Promise<boolean> | null = null;

  readonly user = signal<User | null>(null);
  readonly badges = signal<Badges>(NO_BADGES);
  readonly role = computed(() => this.user()?.role);
  readonly pending = computed(() => this.user()?.status === 'PENDING');

  get token(): string | undefined {
    return this.tokens?.access;
  }

  async start(): Promise<void> {
    if (this.tokens) {
      await this.reloadUser().catch(() => undefined);
    }
    setInterval(() => document.hidden || this.reloadBadges(), 30_000);
  }

  async login(email: string, password: string, remember: boolean): Promise<void> {
    const login = await this.api.post<Login>('/auth/login', { email, password });
    this.keep({ access: login.accessToken, refresh: login.refreshToken }, remember);
    await this.reloadUser();
  }

  async logout(): Promise<void> {
    await this.api.post('/auth/logout').catch(() => undefined);
    this.end();
  }

  async reloadUser(): Promise<void> {
    this.user.set(await this.api.get<User>('/users/me'));
    this.reloadBadges();
  }

  reloadBadges(): void {
    if (this.user() && !this.pending()) {
      this.api.get<Badges>('/badges').then(
        (badges) => this.badges.set(badges),
        () => undefined,
      );
    }
  }

  refresh(): Promise<boolean> {
    return (this.refreshing ??= this.renew().finally(() => (this.refreshing = null)));
  }

  end(): void {
    this.tokens = null;
    localStorage.removeItem(KEY);
    sessionStorage.removeItem(KEY);
    this.badges.set(NO_BADGES);
    const wasIn = this.user() !== null;
    this.user.set(null);
    if (wasIn) {
      this.router.navigateByUrl('/login');
    }
  }

  private async renew(): Promise<boolean> {
    if (!this.tokens) {
      return false;
    }
    try {
      const next = await this.api.post<AccessToken>('/auth/refresh', { refreshToken: this.tokens.refresh });
      this.keep({ ...this.tokens, access: next.accessToken }, localStorage.getItem(KEY) !== null);
      return true;
    } catch (error) {
      const status = (error as { status?: number }).status;
      if (status === 401 || status === 403) {
        this.end();
      }
      return false;
    }
  }

  private keep(tokens: Tokens, remember: boolean): void {
    this.tokens = tokens;
    (remember ? sessionStorage : localStorage).removeItem(KEY);
    (remember ? localStorage : sessionStorage).setItem(KEY, JSON.stringify(tokens));
  }
}

function read(): Tokens | null {
  try {
    return JSON.parse(localStorage.getItem(KEY) ?? sessionStorage.getItem(KEY) ?? 'null');
  } catch {
    return null;
  }
}

const OPEN = /\/auth\/(login|register|refresh|forgot-password|reset-password)$/;

export const bearer: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith(API) || OPEN.test(request.url)) {
    return next(request);
  }
  const session = inject(Session);
  const send = () =>
    next(session.token ? request.clone({ setHeaders: { Authorization: `Bearer ${session.token}` } }) : request);
  return send().pipe(
    catchError((error) =>
      error.status === 401 && session.token
        ? from(session.refresh()).pipe(switchMap((renewed) => (renewed ? send() : throwError(() => error))))
        : throwError(() => error),
    ),
  );
};

const query = () => inject(Router).currentNavigation()?.extractedUrl.toString().split('?')[1];

export const only =
  (...roles: Role[]): CanMatchFn =>
  (_, segments) => {
    const session = inject(Session);
    const router = inject(Router);
    const user = session.user();
    if (!user) {
      const next = '/' + segments.map((segment) => segment.path).join('/') + (query() ? '?' + query() : '');
      return router.createUrlTree(['/login'], next === '/' ? {} : { queryParams: { next } });
    }
    if (session.pending()) {
      return router.createUrlTree(['/application']);
    }
    return !roles.length || roles.includes(user.role);
  };

export const signedIn: CanActivateFn = () =>
  inject(Session).user() ? true : inject(Router).createUrlTree(['/login']);

export const waiting: CanActivateFn = () =>
  inject(Session).pending() ? true : inject(Router).createUrlTree(['/home']);

export const guest: CanActivateFn = () =>
  inject(Session).user() ? inject(Router).createUrlTree(['/home']) : true;
