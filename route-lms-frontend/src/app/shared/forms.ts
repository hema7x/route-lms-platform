import { Component, ElementRef, computed, effect, input, model, signal, viewChild } from '@angular/core';
import { Form } from '../core/ui';
import { Icon } from './graphics';

@Component({
  selector: 'app-field',
  host: { class: 'ct' },
  template: `
    <div class="fd">
      <label [for]="k()">{{ label() }}</label>
      @if (rows()) {
        <textarea [id]="k()" [name]="k()" [rows]="rows()" [attr.maxlength]="max()" [value]="text()" (input)="change($event)" dir="auto"></textarea>
      } @else {
        <input [id]="k()" [name]="k()" [type]="type()" [value]="text()" [placeholder]="placeholder()" [attr.maxlength]="max()" [attr.step]="step()" [attr.min]="type() === 'number' ? 0 : null" [attr.autocomplete]="autocomplete()" (input)="change($event)" [attr.dir]="type() === 'text' ? 'auto' : null" />
      }
      @if (f().errors()[k()]; as error) {
        <small class="er" role="alert">{{ error }}</small>
      } @else if (hint()) {
        <small>{{ hint() }}</small>
      }
    </div>
  `,
})
export class Field {
  readonly f = input.required<Form<any>>();
  readonly k = input.required<string>();
  readonly label = input.required<string>();
  readonly type = input('text');
  readonly rows = input(0);
  readonly max = input<number>();
  readonly step = input<string>();
  readonly hint = input('');
  readonly placeholder = input('');
  readonly autocomplete = input('off');
  protected readonly text = computed(() => this.f().value()[this.k()] ?? '');

  protected change(event: Event): void {
    this.f().set(this.k(), (event.target as HTMLInputElement).value);
  }
}

@Component({
  selector: 'app-password',
  host: { class: 'ct' },
  template: `
    <div class="fd">
      <label [for]="k()">{{ label() }}</label>
      <div class="pwr">
        <input [id]="k()" [name]="k()" [type]="shown() ? 'text' : 'password'" [value]="f().value()[k()]" (input)="change($event)" [attr.autocomplete]="autocomplete()" />
        <button type="button" (click)="shown.set(!shown())" [attr.aria-label]="(shown() ? 'Hide' : 'Show') + ' password'">
          {{ shown() ? 'Hide' : 'Show' }}
        </button>
      </div>
      @if (f().errors()[k()]; as error) {
        <small class="er" role="alert">{{ error }}</small>
      } @else if (hint()) {
        <small>{{ hint() }}</small>
      }
    </div>
  `,
})
export class Password {
  readonly f = input.required<Form<any>>();
  readonly k = input('password');
  readonly label = input('Password');
  readonly hint = input('');
  readonly autocomplete = input('new-password');
  protected readonly shown = signal(false);

  protected change(event: Event): void {
    this.f().set(this.k(), (event.target as HTMLInputElement).value);
  }
}

export type Option = readonly [value: string | number, label: string];

@Component({
  selector: 'app-select',
  host: { class: 'ct' },
  template: `
    <div class="fd">
      <label [for]="k()">{{ label() }}</label>
      <select [id]="k()" [name]="k()" (change)="change($event)">
        @for (option of options(); track option[0]) {
          <option [value]="option[0]" [selected]="same(option[0])">{{ option[1] }}</option>
        }
      </select>
      @if (f().errors()[k()]; as error) {
        <small class="er" role="alert">{{ error }}</small>
      }
    </div>
  `,
})
export class Select {
  readonly f = input.required<Form<any>>();
  readonly k = input.required<string>();
  readonly label = input.required<string>();
  readonly options = input.required<readonly Option[]>();

  protected same(value: string | number): boolean {
    return String(this.f().value()[this.k()] ?? '') === String(value);
  }

  protected change(event: Event): void {
    this.f().set(this.k(), (event.target as HTMLSelectElement).value);
  }
}

@Component({
  selector: 'app-file',
  host: { class: 'ct' },
  template: `
    <div class="fd">
      <label [for]="k()">{{ label() }}</label>
      <input type="file" [id]="k()" [accept]="accept()" [multiple]="multiple()" #picker (change)="change($event)" />
      @if (f().errors()[k()]; as error) {
        <small class="er" role="alert">{{ error }}</small>
      } @else {
        <small>{{ hint() }}</small>
      }
    </div>
  `,
})
export class FileField {
  readonly f = input.required<Form<any>>();
  readonly k = input.required<string>();
  readonly label = input.required<string>();
  readonly hint = input('');
  readonly accept = input('');
  readonly multiple = input(false);
  private readonly picker = viewChild.required<ElementRef<HTMLInputElement>>('picker');

  constructor() {
    effect(() => {
      if (!this.f().value()[this.k()].length) {
        this.picker().nativeElement.value = '';
      }
    });
  }

  protected change(event: Event): void {
    this.f().set(this.k(), [...((event.target as HTMLInputElement).files ?? [])]);
    this.f().errors.update((errors) => ({ ...errors, [this.k()]: '' }));
  }
}

@Component({
  selector: 'app-pills',
  host: { class: 'ct' },
  template: `
    <div class="pills" role="group">
      @for (option of options(); track option[0]) {
        <button type="button" [attr.aria-pressed]="option[0] === value()" (click)="value.set(option[0])">{{ option[1] }}</button>
      }
    </div>
  `,
})
export class Pills {
  readonly options = input.required<readonly Option[]>();
  readonly value = model.required<any>();
}

@Component({
  selector: 'app-kind',
  imports: [Icon],
  host: { class: 'ct' },
  template: `
    <fieldset class="kd">
      <legend>{{ label() }}</legend>
      @for (option of options(); track option[0]) {
        <label>
          <input type="radio" [name]="k()" [value]="option[0]" [checked]="f().value()[k()] === option[0]" (change)="f().set(k(), option[0])" />
          <span><svg [icon]="option[2]"></svg>{{ option[1] }}</span>
        </label>
      }
    </fieldset>
  `,
})
export class Kind {
  readonly f = input.required<Form<any>>();
  readonly k = input.required<string>();
  readonly label = input.required<string>();
  readonly options = input.required<readonly (readonly [string, string, any])[]>();
}
