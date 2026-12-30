import { Component, computed, inject, input, output, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api, load } from '../core/api';
import { CourseDetails, CourseOverview, CourseSummary, Instructor, LearningItem, Page, Payment } from '../core/models';
import { Session } from '../core/session';
import { Form, Ui } from '../core/ui';
import { back } from '../shared/graphics';
import { UI } from '../shared/ui';

@Component({
  selector: 'app-course-card',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    @let c = course();
    <app-card [art]="c.art" [title]="c.title" [link]="'/courses/' + c.id">
      <ng-container ngProjectAs="[top]">
        @if (session.role() === 'STUDENT') {
          <button type="button" class="ht up" (click)="heart()" [attr.aria-pressed]="c.saved" [attr.aria-label]="'Save ' + c.title">
            <svg width="22" height="22" viewBox="0 0 24 24" aria-hidden="true">
              <path d="M12 21C5 15 2 12 2 8a5 5 0 0 1 10-1a5 5 0 0 1 10 1c0 4-3 7-10 13z" stroke="currentColor" stroke-width="2.2" />
            </svg>
          </button>
        }
      </ng-container>
      <p class="m sm" dir="auto">{{ c.description }}</p>
      <ng-container ngProjectAs="[foot]">
        <div class="r sp sm">
          <span>
            @if (c.rating !== null) {
              <app-stars [value]="c.rating" [count]="c.reviews" />
            } @else {
              <span class="m">No reviews yet</span>
            }
          </span>
          <span [chip]="c.level"></span>
        </div>
        <p style="margin-top: 10px; font-size: 20px"><strong>{{ c.price | price }}</strong></p>
        <p class="sm" style="margin-top: 4px"><span class="m">By </span>{{ c.instructorName }}<span class="m">, {{ c.lessons | plural: 'lesson' }}, {{ c.minutes }} min</span></p>
        @if (session.role() === 'STUDENT') {
          <div class="r" style="margin-top: 14px; min-height: 44px">
            @if (joined()) {
              <a class="b s up" [routerLink]="'/courses/' + c.id">You are enrolled</a>
            } @else if (c.open) {
              <a class="b up" [routerLink]="'/courses/' + c.id">View and enroll</a>
            } @else {
              <span class="m sm">No group is open right now</span>
            }
          </div>
        }
      </ng-container>
    </app-card>
  `,
})
export class CourseCard {
  readonly course = input.required<CourseSummary>();
  readonly joined = input(false);
  readonly changed = output<CourseSummary>();
  protected readonly session = inject(Session);
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);

  protected async heart(): Promise<void> {
    const course = this.course();
    const path = `/courses/${course.id}/saved`;
    const done = await this.ui.run(
      course.saved ? this.api.delete(path) : this.api.put(path),
      course.saved ? 'Removed from your saved courses.' : 'Saved. Find it under Saved in Courses.',
    );
    if (done) {
      this.changed.emit({ ...course, saved: !course.saved });
    }
  }
}

interface Station {
  id: number;
  title: string;
  level: string;
  x: number;
  y: number;
  anchor: string;
  dx: number;
  dy: number;
}

@Component({
  selector: 'app-course-map',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <svg viewBox="0 0 620 330" style="width: 100%; height: auto" role="img" aria-label="Map of courses, each line leads from one course to the next">
      <g fill="none" stroke-width="12" stroke-linejoin="round" stroke-linecap="round">
        @for (line of lines(); track line.color) {
          <path [attr.stroke]="line.color" [attr.d]="line.path" />
        }
      </g>
      @for (line of lines(); track line.color) {
        @for (stop of line.stops; track stop.id) {
          <a [routerLink]="'/courses/' + stop.id" [attr.aria-label]="stop.title">
            <circle [attr.cx]="stop.x" [attr.cy]="stop.y" r="11" fill="#fff" stroke="#12161f" stroke-width="4" />
            <text [attr.x]="stop.x + stop.dx" [attr.y]="stop.y + stop.dy" [attr.text-anchor]="stop.anchor" font-size="17" font-weight="700" fill="#fff">{{ stop.title }}</text>
            <text [attr.x]="stop.x + stop.dx" [attr.y]="stop.y + stop.dy + (stop.dy > 0 ? 20 : -20)" [attr.text-anchor]="stop.anchor" font-size="15" fill="#cfdcff">{{ stop.level }}</text>
          </a>
        }
      }
    </svg>
  `,
})
export class CourseMap {
  readonly courses = input.required<CourseSummary[]>();

  protected readonly lines = computed(() =>
    chains(this.courses())
      .slice(0, 2)
      .map((chain, row) => {
        const bent = row === 0 && chain.length === 3;
        const spots = bent
          ? [
              [50, 90],
              [300, 180],
              [560, 180],
            ]
          : chain.map((_, i) => [chain.length === 1 ? 50 : 50 + (510 * i) / (chain.length - 1), row ? 262 : 90]);
        const stops = chain.map((course, i): Station => {
          const last = i > 0 && i === chain.length - 1;
          const [x, y] = spots[i];
          return {
            id: course.id,
            title: short(course.title),
            level: course.level.charAt(0) + course.level.slice(1).toLowerCase(),
            x,
            y,
            anchor: last ? 'end' : 'start',
            dx: last ? 14 : i ? 10 : -14,
            dy: row ? 34 : -24,
          };
        });
        return {
          color: row ? '#ffb400' : '#3ddc97',
          path: bent ? 'M50 90H210L300 180H560' : `M50 ${row ? 262 : 90}H560`,
          stops,
        };
      }),
  );
}

const short = (title: string) => (title.length > 22 ? title.slice(0, 21) + '…' : title);

function chains(courses: CourseSummary[]): CourseSummary[][] {
  const next = (id: number) => courses.filter((course) => course.prerequisiteId === id);
  const longest = (course: CourseSummary, depth: number): CourseSummary[] =>
    depth === 1
      ? [course]
      : [course, ...next(course.id).map((c) => longest(c, depth - 1)).sort((a, b) => b.length - a.length)[0] ?? []];
  return courses
    .filter((course) => !course.prerequisiteId)
    .map((course) => longest(course, 3))
    .sort((a, b) => b.length - a.length);
}

@Component({
  selector: 'app-learning-card',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    @let e = item();
    <app-card [art]="e.art" [title]="e.courseTitle" [link]="open() ? '/lessons/' + e.nextLessonId : '/courses/' + e.courseId">
      <div class="r sp sm">
        <span class="m">{{ e.instructor.name }}</span>
        <span [chip]="e.status === 'ACTIVE' && !e.accessActive ? 'INACTIVE' : e.status"></span>
      </div>
      <ng-container ngProjectAs="[foot]">
        @if (e.finalGrade !== null) {
          <p>Final grade <strong style="font-size: 22px">{{ e.finalGrade.toFixed(2) }}</strong></p>
        } @else {
          <app-bar [value]="e.progressPercent" />
          <div class="r sp sm" style="margin-top: 12px">
            <span class="m">{{ e.cohortStatus === 'OPEN' ? 'Starts ' + (e.startDate | day) : e.cohortName }}</span>
            <a class="up" [routerLink]="'/groups/' + e.cohortId">Open group</a>
          </div>
        }
      </ng-container>
    </app-card>
  `,
})
export class LearningCard {
  readonly item = input.required<LearningItem>();
  protected readonly open = computed(() => {
    const item = this.item();
    return item.status === 'ACTIVE' && item.accessActive && item.cohortStatus === 'IN_PROGRESS' && item.nextLessonId;
  });
}

@Component({
  imports: [UI, CourseCard, CourseMap, LearningCard],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (mine().length) {
        <app-head title="My courses" />
        <div class="cards">
          @for (item of mine(); track item.enrollmentId) {
            <app-learning-card [item]="item" />
          }
        </div>
        <h2 style="font-size: 30px; margin-top: 20px">All courses</h2>
      } @else {
        <section class="ban" style="background: var(--navy); flex-wrap: wrap; align-items: center">
          <div style="flex: 1 1 300px">
            <h1 tabindex="-1">Every course leads to the next one</h1>
            <p style="color: #dbe5ff; max-width: 40ch">Pass a course to earn a certificate and open the ones that need it.</p>
          </div>
          <div style="flex: 1 1 380px; max-width: none; padding: 12px 24px">
            <app-course-map [courses]="everything.data()?.items ?? []" />
          </div>
        </section>
      }
      <app-pills [options]="categories()" [(value)]="tag" />
      <div class="flt" style="grid-template-columns: repeat(auto-fit, minmax(min(100%, 190px), 1fr))" (input)="typed()">
        <app-field [f]="f" k="q" label="Search" placeholder="Title or description" />
        <app-select [f]="f" k="level" label="Level" [options]="levels" />
        <app-select [f]="f" k="sort" label="Sort by" [options]="sorts" />
      </div>
      <div class="c">
        @if (list.data(); as page) {
          @if (page.items.length) {
            <p class="m">{{ page.totalItems | plural: 'course' }}</p>
            <div class="cards">
              @for (course of page.items; track course.id) {
                <app-course-card [course]="course" [joined]="joined().has(course.id)" (changed)="saved($event)" />
              }
            </div>
            @if (page.totalPages > 1) {
              <div class="r" style="justify-content: center">
                <button class="b s" type="button" [disabled]="!page.page" (click)="number.set(page.page - 1)">Previous</button>
                <span class="m">Page {{ page.page + 1 }} of {{ page.totalPages }}</span>
                <button class="b s" type="button" [disabled]="page.page + 1 >= page.totalPages" (click)="number.set(page.page + 1)">Next</button>
              </div>
            }
          } @else if (tag() === 'saved' && !query() && !f.value().level) {
            <app-empty title="Nothing saved yet" text="Press the heart on a course to keep it here." />
          } @else {
            <app-empty title="No courses match" text="Try another word, or clear the filters.">
              <button class="b s" type="button" (click)="clear()">Clear filters</button>
            </app-empty>
          }
        } @else {
          <app-state [of]="list" />
        }
      </div>
    </div>
  `,
})
export class CoursesPage {
  private readonly session = inject(Session);
  private readonly learning = load<LearningItem[]>(() => (this.session.role() === 'STUDENT' ? '/learning' : undefined));
  protected readonly everything = load<Page<CourseSummary>>(() => '/courses?size=50');
  protected readonly mine = computed(() =>
    (this.learning.data() ?? [])
      .filter((item) => item.status !== 'WITHDRAWN')
      .sort((a, b) => Number(b.status === 'ACTIVE') - Number(a.status === 'ACTIVE') || a.enrollmentId - b.enrollmentId),
  );

  protected readonly joined = computed(
    () => new Set((this.learning.data() ?? []).filter((item) => item.status === 'ACTIVE').map((item) => item.courseId)),
  );

  protected readonly levels = [
    ['', 'All levels'],
    ['BEGINNER', 'Beginner'],
    ['INTERMEDIATE', 'Intermediate'],
    ['ADVANCED', 'Advanced'],
  ] as const;
  protected readonly sorts = [
    ['newest', 'Newest'],
    ['rating', 'Highest rated'],
    ['title', 'Title'],
  ] as const;
  protected readonly categories = computed(() => {
    const counts = new Map<string, number>();
    this.everything.data()?.items.forEach((course) => course.tags.forEach((tag) => counts.set(tag, (counts.get(tag) ?? 0) + 1)));
    const top = [...counts].sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0])).slice(0, 6);
    return [
      ['', 'All'] as const,
      ...top.map(([tag]) => [tag, tag.charAt(0).toUpperCase() + tag.slice(1)] as const),
      ...(this.session.role() === 'STUDENT' ? [['saved', 'Saved'] as const] : []),
    ];
  });

  protected readonly f = new Form({ q: '', level: '', sort: 'newest' });
  protected readonly tag = signal('');
  protected readonly query = signal('');
  protected readonly number = signal(0);
  private timer = 0;

  protected readonly list = load<Page<CourseSummary>>(() => {
    const { level, sort } = this.f.value();
    const params = new URLSearchParams({ sort, size: '12', page: String(this.number()) });
    if (this.query()) params.set('q', this.query());
    if (level) params.set('level', level);
    if (this.tag() === 'saved') params.set('saved', 'true');
    else if (this.tag()) params.set('tag', this.tag());
    return '/courses?' + params;
  });

  protected typed(): void {
    clearTimeout(this.timer);
    this.timer = window.setTimeout(() => {
      this.number.set(0);
      this.query.set(this.f.value().q.trim());
    }, 300);
  }

  protected clear(): void {
    this.f.reset();
    this.tag.set('');
    this.query.set('');
    this.number.set(0);
  }

  protected saved(course: CourseSummary): void {
    const page = this.list.data();
    if (page) {
      this.list.set({ ...page, items: page.items.map((item) => (item.id === course.id ? course : item)) });
    }
  }
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (details.data(); as c) {
        @if (overview.data(); as o) {
          <section class="ban" [style.background]="back(o.art)">
            <svg preserveAspectRatio="xMaxYMid slice" [cover]="o.art"></svg>
            <div>
              <strong>{{ c.level.charAt(0) + c.level.slice(1).toLowerCase() }}</strong>
              <h1 tabindex="-1" dir="auto">{{ c.title }}</h1>
              <p style="font-size: 18px" dir="auto">{{ c.description }}</p>
              <div class="r wh">
                @if (o.rating !== null) {
                  <span><app-stars [value]="o.rating" /></span><span>{{ o.reviews.length | plural: 'review' }}</span>
                } @else {
                  <span>No reviews yet</span>
                }
                <span>{{ o.students | plural: 'student' }}</span>
              </div>
              @if (session.role() === 'STUDENT') {
                @if (mine(); as group) {
                  <div><a class="b" [routerLink]="'/groups/' + group.id">Go to your group</a></div>
                } @else if (!o.enrolled) {
                  @if (o.prerequisite && o.prerequisiteGrade === null) {
                    <p>
                      Pass <a style="color: #fff" [routerLink]="'/courses/' + o.prerequisite.id">{{ o.prerequisite.title }}</a> first, then you can
                      enroll.
                    </p>
                  } @else if (seats().length === 1) {
                    @let sent = payment(seats()[0].id);
                    <div class="r">
                      @if (sent?.status === 'PENDING') {
                        <a class="b" [routerLink]="'/pay/' + seats()[0].id">Payment under review</a>
                      } @else {
                        <button class="b" type="button" (click)="enroll(seats()[0].id)">{{ c.price > 0 ? 'Pay and enroll' : 'Enroll in this course' }}</button>
                      }
                      <span><strong>{{ c.price | price }}</strong></span>
                      <span>Starts {{ seats()[0].startDate | day }}</span>
                    </div>
                  } @else if (seats().length) {
                    <div><button class="b" type="button" (click)="join.scrollIntoView({ behavior: 'smooth' })">Choose a group</button></div>
                  } @else {
                    <p>Enrollment is closed. It opens again with the next group.</p>
                  }
                }
              }
            </div>
          </section>
          <div class="nums facts">
            <div><strong>{{ c.price | price }}</strong>{{ c.price > 0 ? 'price' : 'no fee' }}</div>
            <div><strong>{{ o.lessons.length }}</strong>{{ o.lessons.length === 1 ? 'lesson' : 'lessons' }}, {{ minutes() }} min</div>
            <div><strong>{{ videos() }}</strong>{{ videos() === 1 ? 'video' : 'videos' }}</div>
            <div><strong>{{ c.level.charAt(0) + c.level.slice(1).toLowerCase() }}</strong>level</div>
          </div>
          <div class="two">
            <div class="c" style="gap: 24px">
              <div class="box">
                <h2>About this course</h2>
                @for (line of about(); track $index) {
                  <p dir="auto" style="white-space: pre-line">{{ line }}</p>
                }
                <p class="m sm">
                  @if (c.tags.length) {
                    Topics: {{ c.tags.join(', ') }}.
                  }
                  Last updated {{ c.updatedAt | day }}.
                </p>
              </div>
              @if (c.learn.length) {
                <div class="box">
                  <h2>What you will learn</h2>
                  <ul class="ck">
                    @for (point of c.learn; track $index) {
                      <li dir="auto">{{ point }}</li>
                    }
                  </ul>
                </div>
              }
              @if (c.audience.length) {
                <div class="box">
                  <h2>Who it is for</h2>
                  <ul class="ck">
                    @for (point of c.audience; track $index) {
                      <li dir="auto">{{ point }}</li>
                    }
                  </ul>
                </div>
              }
              @if (c.requirements.length) {
                <div class="box">
                  <h2>What you need first</h2>
                  <ul class="ck">
                    @for (point of c.requirements; track $index) {
                      <li dir="auto">{{ point }}</li>
                    }
                  </ul>
                </div>
              }
              <div class="box">
                <h2>{{ o.lessons.length | plural: 'lesson' }}, {{ minutes() }} minutes</h2>
                <app-steps [lessons]="o.lessons" [open]="o.enrolled || manager()" />
              </div>
              @if (o.prerequisite || o.next.length) {
                <div class="box" style="gap: 8px">
                  <h2>Where it fits</h2>
                  @if (o.prerequisite; as before) {
                    <p>
                      You need <a [routerLink]="'/courses/' + before.id">{{ before.title }}</a> first.
                      @if (o.prerequisiteGrade !== null) {
                        You passed it with {{ o.prerequisiteGrade.toFixed(2) }}.
                      }
                    </p>
                  } @else {
                    <p>This course has no prerequisite.</p>
                  }
                  @if (o.next.length) {
                    <p>
                      Passing it opens
                      @for (next of o.next; track next.id) {
                        <a [routerLink]="'/courses/' + next.id">{{ next.title }}</a
                        >{{ $last ? '.' : ', ' }}
                      }
                    </p>
                  }
                </div>
              }
              <div class="box" style="gap: 18px">
                <div class="r sp">
                  <h2>Reviews</h2>
                  @if (o.rating !== null) {
                    <span><app-stars [value]="o.rating" [count]="o.reviews.length" /></span>
                  }
                </div>
                @if (o.canReview) {
                  <form class="c" novalidate (submit)="review($event)">
                    <fieldset class="r" style="gap: 4px">
                      <legend>Your rating</legend>
                      @for (n of [1, 2, 3, 4, 5]; track n) {
                        <label class="sr">
                          <input type="radio" name="rating" [checked]="f.value().rating === n" (change)="f.set('rating', n)" />
                          <span>{{ n }} ★</span>
                        </label>
                      }
                    </fieldset>
                    <app-field [f]="f" k="content" label="Your review" [rows]="2" [max]="500" />
                    <div><button class="b" [disabled]="f.busy()">Post review</button></div>
                  </form>
                }
                @for (item of o.reviews; track item.id) {
                  <div class="r" style="flex-wrap: nowrap; align-items: flex-start">
                    <span [avatar]="item.student" [size]="40"></span>
                    <div>
                      <strong>{{ item.student.name }}</strong> <span class="m sm">&nbsp;{{ item.createdAt | day }}</span
                      ><br />
                      <span class="sm"><app-stars [value]="item.rating" /></span>
                      <p dir="auto">{{ item.content }}</p>
                    </div>
                  </div>
                } @empty {
                  <p class="m">No reviews yet.</p>
                }
              </div>
            </div>
            <div class="c" style="gap: 24px">
              <div class="c" #join>
                <h2>Join a group</h2>
                @for (group of o.groups; track group.id) {
                  <div class="box">
                    <div class="r sp">
                      <h3 dir="auto">{{ group.name }}</h3>
                      <span [chip]="group.status"></span>
                    </div>
                    <p class="m">
                      @if (group.meets) {
                        {{ group.meets }}<br />
                      }
                      {{ group.startDate | day }} to {{ group.endDate | day }}<br />{{ group.taken }} of {{ group.capacity }} places taken
                    </p>
                    @if (group.myStatus === 'WITHDRAWN') {
                      <p class="m">You withdrew from this group.</p>
                    } @else if (group.myStatus) {
                      <a class="b s" [routerLink]="'/groups/' + group.id">You are enrolled</a>
                    } @else if (payment(group.id)?.status === 'PENDING') {
                      <p><span chip="PENDING"></span></p>
                      <a class="b s" [routerLink]="'/pay/' + group.id">See your payment</a>
                    } @else if (group.status !== 'OPEN') {
                      <p>Enrollment closed when this group started.</p>
                    } @else if (group.taken >= group.capacity) {
                      <p><strong>This group is full.</strong></p>
                    } @else if (session.role() !== 'STUDENT') {
                      <p class="m">Only students can enroll.</p>
                    } @else if (o.prerequisite && o.prerequisiteGrade === null) {
                      <p class="al">Pass {{ o.prerequisite.title }} before you join.</p>
                    } @else {
                      @if (payment(group.id)?.status === 'REJECTED') {
                        <p class="al">Your payment was not accepted. See why and send it again.</p>
                      }
                      <button class="b" type="button" (click)="enroll(group.id)">{{ c.price > 0 ? 'Pay and enroll' : 'Enroll' }}</button>
                    }
                  </div>
                } @empty {
                  <p class="m">No group is open yet. Check back soon.</p>
                }
              </div>
              <div class="box">
                <h2>Your instructor</h2>
                <div class="r" style="flex-wrap: nowrap">
                  <span [avatar]="o.instructor" [size]="56"></span>
                  <div>
                    <h3>
                      <a [routerLink]="'/instructors/' + o.instructor.id">{{ o.instructor.name }}</a>
                    </h3>
                    @if (teacher.data(); as t) {
                      <p class="m sm">
                        {{ t.courses.length | plural: 'course' }}, {{ t.students | plural: 'student' }}
                        @if (t.rating !== null) {
                          <br /><app-stars [value]="t.rating" />
                        }
                      </p>
                    }
                  </div>
                </div>
                @if (o.instructorBio) {
                  <p dir="auto">{{ o.instructorBio }}</p>
                }
              </div>
            </div>
          </div>
        } @else {
          <app-state [of]="overview" />
        }
      } @else {
        <app-state [of]="details" />
      }
    </div>
  `,
})
export class CoursePage {
  readonly id = input.required<string>();
  protected readonly session = inject(Session);
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  protected readonly back = back;
  protected readonly details = load<CourseDetails>(() => '/courses/' + this.id());
  protected readonly overview = load<CourseOverview>(() => `/courses/${this.id()}/overview`);
  protected readonly minutes = computed(() => this.overview.data()?.lessons.reduce((sum, lesson) => sum + lesson.minutes, 0));
  protected readonly teacher = load<Instructor>(() => {
    const id = this.overview.data()?.instructor.id;
    return id ? '/instructors/' + id : undefined;
  });
  private readonly payments = load<Payment[]>(() => (this.session.role() === 'STUDENT' ? '/payments' : undefined));
  protected readonly about = computed(() => {
    const course = this.details.data();
    return (course?.about || course?.description || '').split(/\n\n+/);
  });
  protected readonly videos = computed(() => this.overview.data()?.lessons.filter((lesson) => lesson.video).length ?? 0);
  protected readonly mine = computed(() =>
    this.overview.data()?.groups.find((group) => group.myStatus && group.myStatus !== 'WITHDRAWN'),
  );
  protected readonly seats = computed(() =>
    (this.overview.data()?.groups ?? []).filter((group) => group.status === 'OPEN' && !group.myStatus && group.taken < group.capacity),
  );
  protected readonly manager = computed(
    () => this.session.role() === 'ADMIN' || this.details.data()?.instructorId === this.session.user()?.id,
  );
  protected readonly f = new Form({ rating: 0, content: '' });

  protected review(event: Event): void {
    this.f.submit(
      event,
      (v) => ({
        content: !v.rating
          ? 'Choose a rating from 1 to 5, then write a line about the course'
          : !v.content.trim() && 'Write a line about the course',
      }),
      async (v) => {
        await this.api.post(`/courses/${this.id()}/reviews`, v);
        this.overview.reload();
        this.ui.say('Thanks. Your review is live.');
      },
    );
  }

  protected payment(cohortId: number): Payment | undefined {
    return this.payments.data()?.find((payment) => payment.cohortId === cohortId);
  }

  protected async enroll(cohortId: number): Promise<void> {
    if (this.details.data()!.price > 0) {
      this.router.navigateByUrl('/pay/' + cohortId);
      return;
    }
    if (await this.ui.run(this.api.post(`/cohorts/${cohortId}/enrollments`), 'You are in. Say hello to the group.')) {
      this.router.navigateByUrl('/groups/' + cohortId);
    }
  }
}

@Component({
  imports: [UI, CourseCard],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (page.data(); as t) {
        <div class="box r" style="display: flex; gap: 28px; padding: 32px">
          <span [avatar]="t" [size]="110"></span>
          <div class="c g" style="gap: 10px">
            <h1 tabindex="-1">{{ t.name }}</h1>
            <p style="font-size: 18px; max-width: 60ch" dir="auto">{{ t.bio || 'Instructor at Route LMS.' }}</p>
            <div class="r" style="gap: 24px">
              @if (t.rating !== null) {
                <span><app-stars [value]="t.rating" /></span>
              }
              <span>{{ t.courses.length | plural: 'course' }}</span>
              <span>{{ t.students | plural: 'student' }}</span>
            </div>
          </div>
        </div>
        <h2>Courses</h2>
        <div class="cards">
          @for (course of t.courses; track course.id) {
            <app-course-card [course]="course" (changed)="page.reload()" />
          }
        </div>
      } @else {
        <app-state [of]="page" />
      }
    </div>
  `,
})
export class InstructorPage {
  readonly id = input.required<string>();
  protected readonly page = load<Instructor>(() => '/instructors/' + this.id());
}
