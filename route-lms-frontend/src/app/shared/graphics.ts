import { Component, ElementRef, computed, effect, inject, input } from '@angular/core';
import { Person } from '../core/models';
import { ART, ICONS, IconName } from './art';

const HUES = ['#0a4fd0', '#0a7a4b', '#8e3350', '#7a4b00', '#5b3fb0', '#1d6680', '#a03a12'];

export const hue = (id: number) => HUES[id % HUES.length];
export const back = (art: string) => (ART[art] ?? ART['book']).back;

@Component({
  selector: 'svg[icon]',
  host: {
    class: 'i',
    viewBox: '0 0 26 26',
    fill: 'none',
    stroke: 'currentColor',
    'stroke-width': '2.2',
    'stroke-linejoin': 'round',
    'stroke-linecap': 'round',
    'aria-hidden': 'true',
    '[attr.width]': 'size()',
    '[attr.height]': 'size()',
  },
  template: '<svg:path [attr.d]="path()" />',
})
export class Icon {
  readonly icon = input.required<IconName>();
  readonly size = input(24);
  protected readonly path = computed(() => ICONS[this.icon()]);
}

@Component({
  selector: 'svg[logo]',
  host: { viewBox: '0 0 68 50', 'aria-hidden': 'true' },
  template: `
    <svg:path class="ln" pathLength="1" d="M9 40H24L44 11H59" fill="none" stroke="#3ddc97" stroke-width="10" stroke-linejoin="round" stroke-linecap="round" />
    <svg:circle class="s1" cx="9" cy="40" r="7" fill="#fff" stroke="#12161f" stroke-width="3.5" />
    <svg:circle class="s2" cx="59" cy="11" r="7" fill="#ffb400" stroke="#12161f" stroke-width="3.5" />
  `,
})
export class Logo {}

@Component({
  selector: 'svg[cover]',
  host: { viewBox: '0 0 440 240', 'aria-hidden': 'true', '[style.background]': 'color()' },
  template: '',
})
export class Cover {
  readonly cover = input.required<string>();
  protected readonly color = computed(() => back(this.cover()));

  constructor() {
    const host = inject<ElementRef<SVGElement>>(ElementRef).nativeElement;
    effect(() => {
      const { light, shape } = ART[this.cover()] ?? ART['book'];
      host.innerHTML = `<circle cx="225" cy="120" r="150" fill="${light}"/><path d="M-60 196H60L130 126" fill="none" stroke="#ffffff30" stroke-width="16"/><path d="M330 90l50-50h120" fill="none" stroke="#ffffff30" stroke-width="16"/>${shape}`;
    });
  }
}

@Component({
  selector: 'span[avatar]',
  host: {
    class: 'av',
    'aria-hidden': 'true',
    '[style.width.px]': 'size()',
    '[style.height.px]': 'size()',
    '[style.font-size.px]': 'letters()',
    '[style.background]': 'tinted() ? hue(avatar().id) : null',
    '[style.color]': "tinted() ? '#fff' : null",
  },
  template: '@if (avatar().photoUrl; as photo) {<img [src]="photo" alt="" />} @else {{{ initials() }}}',
})
export class Avatar {
  readonly avatar = input.required<Person>();
  readonly size = input(42);
  readonly tinted = input(false);
  protected readonly hue = hue;
  protected readonly letters = computed(() => Math.round(this.size() * 0.38));
  protected readonly initials = computed(() =>
    this.avatar()
      .name.split(' ')
      .map((word) => word[0])
      .slice(0, 2)
      .join(''),
  );
}

const CHIPS: Record<string, [string, string]> = {
  BEGINNER: ['Beginner', 'ok'],
  INTERMEDIATE: ['Intermediate', 'act'],
  ADVANCED: ['Advanced', 'bad'],
  OPEN: ['Open', 'ok'],
  IN_PROGRESS: ['In progress', 'act'],
  COMPLETED: ['Completed', 'mut'],
  CANCELLED: ['Cancelled', 'bad'],
  ACTIVE: ['Active', 'act'],
  INACTIVE: ['Inactive', 'mut'],
  WITHDRAWN: ['Withdrawn', 'mut'],
  PASSED: ['Passed', 'ok'],
  FAILED: ['Failed', 'bad'],
  DRAFT: ['Draft', 'ink'],
  PUBLISHED: ['Published', 'ok'],
  ARCHIVED: ['Archived', 'mut'],
  SUBMITTED: ['Submitted', 'act'],
  GRADED: ['Graded', 'ok'],
  PENDING: ['Waiting for approval', 'act'],
  SUSPENDED: ['Suspended', 'bad'],
  LATE: ['Late', 'bad'],
  OVERDUE: ['Overdue', 'bad'],
  TODO: ['To do', 'act'],
  COMPLETE: ['Lesson complete', 'ok'],
  VIEW: ['Student view', 'act'],
  NO_DRAFT: ['No draft', 'mut'],
  DRAFT_READY: ['Draft ready', 'act'],
  WAITING: ['Waiting for a reply', 'bad'],
  NEW: ['New', 'bad'],
  ANSWERED: ['Answered', 'act'],
  SOLVED: ['Solved', 'ok'],
  APPROVED: ['Approved', 'ok'],
  REJECTED: ['Not accepted', 'bad'],
};

@Component({
  selector: 'span[chip]',
  host: { class: 'chip', '[style.--k]': 'tone()' },
  template: '{{ text() || chips[chip()][0] }}',
})
export class Chip {
  readonly chip = input.required<string>();
  readonly text = input('');
  protected readonly chips = CHIPS;
  protected readonly tone = computed(() => `var(--${CHIPS[this.chip()][1]})`);
}

@Component({
  selector: 'app-stars',
  host: { class: 'ct' },
  template: `
    <span class="stars" role="img" [attr.aria-label]="value().toFixed(1) + ' of 5'"><b [style.width.%]="value() * 20">★★★★★</b>★★★★★</span>
    <strong>&nbsp;{{ value().toFixed(1) }}</strong>
    @if (count(); as n) {
      <span class="m">&nbsp;({{ n }})</span>
    }
  `,
})
export class Stars {
  readonly value = input.required<number>();
  readonly count = input(0);
}

@Component({
  selector: 'app-bar',
  host: { class: 'ct' },
  template: `
    <div class="r" style="flex-wrap: nowrap">
      <div class="pb" style="flex: 1; min-width: 70px" role="img" [attr.aria-label]="value() + '% complete'">
        <i [style.width.%]="value()"></i>
      </div>
      <strong>{{ value() }}%</strong>
    </div>
  `,
})
export class Bar {
  readonly value = input.required<number>();
}
