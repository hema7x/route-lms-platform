import { Component, computed, signal } from '@angular/core';
import { load } from '../core/api';
import { ScheduleEvent } from '../core/models';
import { UI } from '../shared/ui';

const CLASS = { LIVE: 'live', DUE: 'due', GROUP: 'co' };

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      <app-head title="Schedule" text="Live classes, deadlines and group dates in one place." />
      @if (events.data()) {
        <div class="two">
          <div class="box">
            <div class="r sp">
              <h2>{{ title() }}</h2>
              <div class="r">
                <button class="b s" type="button" (click)="move(-1)">Previous</button>
                <button class="b s" type="button" (click)="move(1)">Next</button>
              </div>
            </div>
            <div class="cal" role="group" [attr.aria-label]="title()">
              @for (name of week; track name) {
                <b>{{ name }}</b>
              }
              @for (blank of blanks(); track $index) {
                <span></span>
              }
              @for (day of days(); track day.number) {
                <div [class.td]="day.today">
                  <i>{{ day.number }}</i>
                  @for (event of day.events; track $index) {
                    <em [class]="classes[event.kind]" [title]="event.title">{{ event.title }}</em>
                  }
                </div>
              }
            </div>
            <div class="r sm" style="gap: 18px">
              <span class="key live">Live class</span><span class="key due">Deadline</span><span class="key co">Group</span>
            </div>
          </div>
          <div class="c">
            <h2>Coming up</h2>
            @if (soon().length) {
              <ul class="panel todo">
                @for (event of soon(); track $index) {
                  <li>
                    <div class="g">
                      <strong>
                        @if (event.link) {
                          <a [routerLink]="event.link">{{ event.title }}</a>
                        } @else {
                          {{ event.title }}
                        }
                      </strong>
                      <br /><span class="m sm">{{ event.allDay ? (event.at | day) : (event.at | moment) }}<br />{{ event.subtitle }}</span>
                    </div>
                    @if (event.url) {
                      <a class="b s" [href]="event.url" target="_blank" rel="noopener">Join</a>
                    }
                  </li>
                }
              </ul>
            } @else {
              <p class="m">Nothing is planned yet.</p>
            }
          </div>
        </div>
      } @else {
        <app-state [of]="events" />
      }
    </div>
  `,
})
export class SchedulePage {
  protected readonly events = load<ScheduleEvent[]>(() => '/schedule');
  protected readonly week = ['Sat', 'Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri'];
  protected readonly classes = CLASS;
  private readonly month = signal(first(0));

  protected readonly title = computed(() => this.month().toLocaleDateString('en-GB', { month: 'long', year: 'numeric' }));
  protected readonly blanks = computed(() => Array((this.month().getDay() + 1) % 7));
  protected readonly days = computed(() => {
    const year = this.month().getFullYear();
    const month = this.month().getMonth();
    const today = new Date().toDateString();
    const events = this.events.data() ?? [];
    return Array.from({ length: new Date(year, month + 1, 0).getDate() }, (_, i) => {
      const date = new Date(year, month, i + 1).toDateString();
      return { number: i + 1, today: date === today, events: events.filter((event) => new Date(event.at).toDateString() === date) };
    });
  });
  protected readonly soon = computed(() => (this.events.data() ?? []).filter((event) => new Date(event.at).getTime() > Date.now()).slice(0, 6));

  protected move(by: number): void {
    this.month.update((old) => new Date(old.getFullYear(), old.getMonth() + by, 1));
  }
}

const first = (offset: number) => new Date(new Date().getFullYear(), new Date().getMonth() + offset, 1);
