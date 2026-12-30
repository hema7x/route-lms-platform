import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Load } from '../core/api';
import { NumPipe, SizePipe } from '../core/format';
import { AssignmentStats, LessonOutline, StoredFile } from '../core/models';
import { Session } from '../core/session';
import { Cover, Icon } from './graphics';

@Component({
  selector: 'app-head',
  host: { class: 'ct' },
  template: `
    <div class="r sp" style="align-items: flex-end; gap: 20px">
      <div class="c" style="gap: 8px">
        <h1 tabindex="-1" dir="auto">{{ title() }}</h1>
        @if (text()) {
          <p class="m" style="font-size: 17px; max-width: 62ch" dir="auto">{{ text() }}</p>
        }
      </div>
      <div class="r"><ng-content /></div>
    </div>
  `,
})
export class Head {
  readonly title = input.required<string>();
  readonly text = input('');
}

@Component({
  selector: 'app-empty',
  host: { class: 'ct' },
  template: `
    <div class="box">
      <h2>{{ title() }}</h2>
      <p>{{ text() }}</p>
      <div class="r"><ng-content /></div>
    </div>
  `,
})
export class Empty {
  readonly title = input.required<string>();
  readonly text = input.required<string>();
}

@Component({
  selector: 'app-state',
  imports: [Head, RouterLink],
  host: { class: 'ct' },
  template: `
    @if (of().problem(); as problem) {
      @if (problem.code === 'ACCESS_PAUSED') {
        <app-head title="Your access is paused" [text]="problem.message + '.'" />
        <div class="r">
          <a class="b" routerLink="/reports">Send a report</a>
          <a class="b s" routerLink="/home">Back to home</a>
        </div>
      } @else if ([400, 403, 404].includes(problem.status)) {
        <app-head title="We could not find that page" text="It may have moved, or your account cannot open it." />
        <div><a class="b" routerLink="/home">Go back</a></div>
      } @else {
        <app-head title="This page did not load" [text]="problem.message" />
        <div><button class="b" type="button" (click)="of().reload()">Try again</button></div>
      }
    } @else {
      <div class="load" role="status" aria-label="Loading"></div>
    }
  `,
})
export class State {
  readonly of = input.required<Pick<Load<unknown>, 'problem' | 'reload'>>();
}

@Component({
  selector: 'app-card',
  imports: [RouterLink, Cover],
  host: { class: 'ct' },
  template: `
    <article class="card">
      <svg class="cv" preserveAspectRatio="xMidYMid slice" [cover]="art()"></svg>
      <ng-content select="[top]" />
      <div class="bd">
        <h3>
          <a [routerLink]="link()" dir="auto">{{ title() }}</a>
        </h3>
        <ng-content />
        <div class="ft"><ng-content select="[foot]" /></div>
      </div>
    </article>
  `,
})
export class Card {
  readonly art = input.required<string>();
  readonly title = input.required<string>();
  readonly link = input.required<string>();
}

@Component({
  selector: 'app-file-row',
  imports: [Icon, SizePipe],
  host: { class: 'ct' },
  template: `
    <div class="fr">
      <svg icon="file"></svg>
      <span class="g">
        <strong dir="auto">{{ file().name }}</strong><br />
        <span class="m sm">{{ file().size | size }}</span>
      </span>
      <a class="lk" [href]="file().url" target="_blank" rel="noopener">Open</a>
      <a class="lk" [href]="file().url + '&download=true'">Download</a>
      <ng-content />
    </div>
  `,
})
export class FileRow {
  readonly file = input.required<StoredFile>();
}

@Component({
  selector: 'app-tags',
  imports: [Icon],
  host: { class: 'ct' },
  template: `
    @if (lesson().video) {
      <span class="tg"><svg icon="play" [size]="18"></svg>Video</span>
    }
    @if (lesson().files; as files) {
      <span class="tg"><svg icon="file" [size]="18"></svg>{{ files }} {{ files === 1 ? 'file' : 'files' }}</span>
    }
    @if (lesson().questions) {
      <span class="tg"><svg icon="quiz" [size]="18"></svg>Quiz</span>
    }
  `,
})
export class LessonTags {
  readonly lesson = input.required<LessonOutline>();
}

@Component({
  selector: 'app-steps',
  imports: [RouterLink, LessonTags],
  host: { class: 'ct' },
  template: `
    <ol class="st">
      @for (lesson of lessons(); track lesson.id) {
        <li [class.dn]="lesson.done" [class.cu]="lesson.id === current()">
          <i aria-hidden="true"></i>
          <div>
            @if (open()) {
              <a [routerLink]="'/lessons/' + lesson.id" [attr.aria-current]="lesson.id === current() ? 'true' : null" dir="auto">{{ lesson.title }}</a>
            } @else {
              <strong dir="auto">{{ lesson.title }}</strong>
            }
            <div class="r" style="gap: 4px 12px">
              <span class="m sm">{{ lesson.minutes }} min{{ lesson.done ? ', complete' : '' }}</span>
              <app-tags [lesson]="lesson" />
            </div>
          </div>
        </li>
      }
    </ol>
  `,
})
export class Steps {
  readonly lessons = input.required<LessonOutline[]>();
  readonly open = input(false);
  readonly current = input<number>();
}

@Component({
  selector: 'app-stats',
  imports: [NumPipe],
  host: { class: 'ct' },
  template: `
    @let s = stats();
    <dl class="stt">
      @for (cell of cells(); track cell.name) {
        <div>
          <dt>{{ cell.name }}</dt>
          <dd>
            @if (cell.value === null) {
              <span class="m">None yet</span>
            } @else {
              {{ cell.value | num }}
            }
          </dd>
          @if (full() && cell.value !== null) {
            <small class="ell">{{ cell.note }}</small>
          }
        </div>
      }
      <div>
        <dt>Submitted</dt>
        <dd>{{ s.submitted }} of {{ s.members }}</dd>
        @if (full()) {
          <small>{{ s.waiting ? s.waiting + ' to grade' : s.submitted ? 'All graded' : 'Nobody yet' }}</small>
        }
      </div>
    </dl>
    @if (s.average !== null && s.submitted - s.waiting > 1) {
      <div class="rw">
        <span>0</span>
        <div class="rg" role="img" [attr.aria-label]="label()">
          <i [style.left.%]="(s.lowest! / max()) * 100" [style.right.%]="100 - (s.highest! / max()) * 100"></i>
          <b [style.left.%]="(s.average / max()) * 100"></b>
        </div>
        <span>{{ max() }}</span>
      </div>
    }
  `,
})
export class Stats {
  readonly stats = input.required<AssignmentStats>();
  readonly max = input.required<number>();
  readonly full = input(false);
  protected readonly label = computed(
    () => `Scores from ${this.stats().lowest} to ${this.stats().highest}, average ${this.stats().average}, out of ${this.max()}`,
  );
  protected readonly cells = computed(() => {
    const s = this.stats();
    return [
      { name: 'Average', value: s.average, note: `out of ${this.max()}` },
      { name: 'Median', value: s.median, note: 'middle score' },
      { name: 'Highest', value: s.highest, note: s.highestName },
      { name: 'Lowest', value: s.lowest, note: s.lowestName },
    ];
  });
}

@Component({
  selector: 'app-not-found',
  imports: [Head, RouterLink],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      <app-head title="We could not find that page" text="It may have moved, or your account cannot open it." />
      <div><a class="b" [routerLink]="session.user() ? '/home' : '/login'">Go back</a></div>
    </div>
  `,
})
export class NotFound {
  protected readonly session = inject(Session);
}
