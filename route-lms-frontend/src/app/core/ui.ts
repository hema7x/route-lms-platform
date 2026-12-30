import { Injectable, inject, signal } from '@angular/core';
import { Problem, problem } from './api';

export interface Question {
  title: string;
  text: string;
  yes: string;
  no: string;
}

@Injectable({ providedIn: 'root' })
export class Ui {
  readonly toast = signal<{ text: string; bad: boolean } | null>(null);
  readonly question = signal<Question | null>(null);
  private timer = 0;
  private answer: (yes: boolean) => void = () => undefined;

  say(text: string, bad = false, stay = false): void {
    clearTimeout(this.timer);
    this.toast.set({ text, bad });
    if (!stay) {
      this.timer = window.setTimeout(() => this.toast.set(null), 4500);
    }
  }

  ask(title: string, text: string, yes: string, no: string): Promise<boolean> {
    this.answer(false);
    this.question.set({ title, text, yes, no });
    return new Promise((resolve) => (this.answer = resolve));
  }

  reply(yes: boolean): void {
    this.question.set(null);
    this.answer(yes);
    this.answer = () => undefined;
  }

  async run(action: Promise<unknown>, done = ''): Promise<boolean> {
    try {
      await action;
      if (done) {
        this.say(done);
      }
      return true;
    } catch (error) {
      this.say(problem(error).message, true);
      return false;
    }
  }
}

type Errors = Record<string, string | false | undefined | null>;

export class Form<T extends object> {
  readonly value;
  readonly errors = signal<Record<string, string>>({});
  readonly busy = signal(false);
  private readonly ui = inject(Ui);

  constructor(private readonly start: T) {
    this.value = signal<T>(start);
  }

  set(key: string, value: unknown): void {
    this.value.update((old) => ({ ...old, [key]: value }));
  }

  reset(value: T = this.start): void {
    this.value.set(value);
    this.errors.set({});
  }

  async submit(
    event: Event,
    check: (value: T) => Errors,
    send: (value: T) => Promise<unknown>,
    fail?: (problem: Problem) => Errors | undefined,
  ): Promise<void> {
    event.preventDefault();
    if (this.busy()) {
      return;
    }
    if (this.show(check(this.value()))) {
      return;
    }
    this.busy.set(true);
    try {
      await send(this.value());
    } catch (error) {
      const found = problem(error);
      const own = fail?.(found);
      if (own) {
        this.show(own);
        return;
      }
      const known = found.fields.filter((field) => field.field in this.value());
      if (known.length) {
        this.show(Object.fromEntries(known.map((field) => [field.field, sentence(field.message)])));
      } else {
        this.ui.say(found.message, true);
      }
    } finally {
      this.busy.set(false);
    }
  }

  private show(errors: Errors): boolean {
    const shown = Object.fromEntries(Object.entries(errors).filter(([, text]) => text)) as Record<string, string>;
    this.errors.set(shown);
    const first = Object.keys(shown)[0];
    if (first) {
      setTimeout(() => document.getElementById(first)?.focus());
    }
    return first !== undefined;
  }
}

const sentence = (text: string) => text.charAt(0).toUpperCase() + text.slice(1);

export const EMAIL = /^\S+@\S+\.\S+$/;
const MB = 1048576;

export const badName = (name: string) => (name.trim().length < 3 || name.trim().length > 100) && 'Enter 3 to 100 characters';
export const badEmail = (email: string) => !EMAIL.test(email.trim()) && 'Enter a valid email';
export const mobile = (phone: string) =>
  phone
    .replace(/[\s()-]/g, '')
    .replace(/^(\+|00)?200?(?=1)/, '0');

export const badPhone = (phone: string) =>
  !!mobile(phone) && !/^01[0125]\d{8}$/.test(mobile(phone)) && 'Enter an Egyptian mobile number, such as 01012345678 or +201012345678';
export const badPassword = (password: string) =>
  !/^(?=.*[A-Za-z])(?=.*\d).{8,}$/.test(password) && 'Use at least 8 characters, with a letter and a digit';
export const tooBig = (files: File[], mb = 20) =>
  files.some((file) => file.size > mb * MB) && `Choose ${files.length > 1 ? 'files' : 'a file'} under ${mb} MB`;
