import { Injectable, signal } from '@angular/core';

const KEY = 'route-lms-theme';

@Injectable({ providedIn: 'root' })
export class Theme {
  private readonly root = document.documentElement;
  readonly dark = signal(this.root.dataset['mode'] === 'dark');

  constructor() {
    addEventListener('storage', (event) => event.key === KEY && this.apply(event.newValue === 'dark'));
    addEventListener('beforeprint', () => (this.root.dataset['mode'] = 'light'));
    addEventListener('afterprint', () => this.apply(this.dark()));
  }

  toggle(): void {
    this.apply(!this.dark());
    localStorage.setItem(KEY, this.dark() ? 'dark' : 'light');
  }

  private apply(dark: boolean): void {
    this.dark.set(dark);
    this.root.dataset['mode'] = dark ? 'dark' : 'light';
  }
}
