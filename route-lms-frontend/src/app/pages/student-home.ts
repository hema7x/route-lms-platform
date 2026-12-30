import { Component, computed, inject } from '@angular/core';
import { load } from '../core/api';
import { past } from '../core/format';
import { Announcement, CourseSummary, LearningItem, Page, ScheduleEvent, StudentAssignment } from '../core/models';
import { Session } from '../core/session';
import { back } from '../shared/graphics';
import { UI } from '../shared/ui';

const ORDER = ['ACTIVE', 'PASSED', 'FAILED', 'WITHDRAWN'];

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (learning.data(); as all) {
        @if (!all.length) {
          <app-head [title]="'Welcome, ' + name()" text="Start with a course that needs nothing before it, then join an open group.">
            <a class="b s" routerLink="/courses">See all courses</a>
          </app-head>
          <div class="cards">
            @for (course of starters(); track course.id) {
              <app-card [art]="course.art" [title]="course.title" [link]="'/courses/' + course.id">
                <p class="m sm">{{ course.description }}</p>
                <span foot [chip]="course.level"></span>
              </app-card>
            }
          </div>
        } @else {
          @if (running(); as now) {
            <section class="ban" [style.background]="back(now.art)">
              <svg preserveAspectRatio="xMaxYMid slice" [cover]="now.art"></svg>
              <div>
                <p>Welcome back, {{ name() }}</p>
                @let left = now.lessons - now.completed;
                <h1 tabindex="-1">
                  @if (left) {
                    {{ left === 1 ? 'One lesson' : left + ' lessons' }} left in {{ now.courseTitle }}
                  } @else {
                    You finished every lesson in {{ now.courseTitle }}
                  }
                </h1>
                <div style="max-width: 340px"><app-bar [value]="now.progressPercent" /></div>
                <div class="r">
                  @if (now.nextLessonId) {
                    <a class="b w" [routerLink]="'/lessons/' + now.nextLessonId">Continue: {{ now.nextLessonTitle }}</a>
                  } @else {
                    <a class="b w" [routerLink]="'/courses/' + now.courseId">Open the course</a>
                  }
                </div>
              </div>
            </section>
          } @else {
            <app-head [title]="'Welcome back, ' + name()" text="Nothing is running right now.">
              <a class="b" routerLink="/courses">Browse courses</a>
            </app-head>
          }
          <div class="nums">
            <div>
              <strong>{{ active() }}</strong
              >{{ active() === 1 ? 'active course' : 'active courses' }}
            </div>
            <div><strong>{{ finished() }}</strong>lessons finished</div>
            <div>
              <strong>{{ passed().length }}</strong
              >{{ passed().length === 1 ? 'certificate' : 'certificates' }}
            </div>
            <div>
              <strong>{{ average() ?? 'None yet' }}</strong
              >average passing grade
            </div>
          </div>
          @if (live() || news.data()?.length) {
            <div class="gr" style="grid-template-columns: repeat(auto-fit, minmax(min(100%, 320px), 1fr))">
              @if (live(); as next) {
                <div class="box">
                  <h2>Next live class</h2>
                  <h3>{{ next.title }}</h3>
                  <p class="m">{{ next.subtitle }}, {{ next.at | moment }}</p>
                  <div class="r">
                    <a class="b" [href]="next.url" target="_blank" rel="noopener">Join class</a>
                    <a class="b s" routerLink="/schedule">See schedule</a>
                  </div>
                </div>
              }
              @if (news.data()?.length) {
                <div class="box">
                  <h2>Announcements</h2>
                  @for (item of news.data()!.slice(0, 2); track item.id) {
                    <div class="r" style="flex-wrap: nowrap; align-items: flex-start">
                      <span [avatar]="item.author" [size]="40"></span>
                      <div>
                        <strong>{{ item.author.name }}</strong>
                        <span class="m sm">&nbsp;{{ item.courseTitle }}, {{ item.createdAt | ago }}</span>
                        <p dir="auto">{{ item.content }}</p>
                      </div>
                    </div>
                  }
                </div>
              }
            </div>
          }
          @if (tasks().length) {
            <div class="c">
              <h2>Assignments</h2>
              <ul class="panel todo">
                @for (task of tasks(); track task.id) {
                  <li>
                    <a [routerLink]="'/assignments/' + task.id">{{ task.title }}</a>
                    <span class="m sm">{{ task.courseTitle }}, due {{ task.dueAt | moment }}</span>
                    @if (task.finalScore !== null) {
                      <span class="r" style="gap: 8px"><span chip="GRADED"></span><strong>{{ task.finalScore | num }} of {{ task.maxScore }}</strong></span>
                    } @else {
                      <span [chip]="task.submissionId ? 'SUBMITTED' : past(task.dueAt) ? 'OVERDUE' : 'TODO'"></span>
                    }
                  </li>
                }
              </ul>
            </div>
          }
          <div class="c">
            <h2>Your courses</h2>
            <div class="cards">
              @for (item of sorted(); track item.enrollmentId) {
                <app-card [art]="item.art" [title]="item.courseTitle" [link]="'/courses/' + item.courseId">
                  <div class="r sp sm">
                    <span class="m">{{ item.cohortName }}</span>
                    <span [chip]="item.status === 'ACTIVE' && !item.accessActive ? 'INACTIVE' : item.status"></span>
                  </div>
                  <ng-container ngProjectAs="[foot]">
                    @if (item.finalGrade !== null) {
                      <p>Final grade <strong style="font-size: 22px">{{ item.finalGrade.toFixed(2) }}</strong></p>
                      <div class="r" style="margin-top: 12px">
                        @if (item.certificateCode) {
                          <a class="b up" [routerLink]="'/certificates/' + item.certificateCode">Certificate</a>
                        }
                        <a class="b s up" [routerLink]="'/leaderboard/' + item.cohortId">Leaderboard</a>
                      </div>
                    } @else {
                      <app-bar [value]="item.progressPercent" />
                      <div class="r sp sm" style="margin-top: 10px">
                        <span class="m">{{ item.cohortStatus === 'OPEN' ? 'Starts ' + (item.startDate | day) : item.cohortStatus === 'CANCELLED' ? 'Group cancelled' : item.completed + ' of ' + (item.lessons | plural: 'lesson') }}</span>
                      </div>
                    }
                  </ng-container>
                </app-card>
              }
            </div>
          </div>
        }
      } @else {
        <app-state [of]="learning" />
      }
    </div>
  `,
})
export class StudentHomePage {
  private readonly session = inject(Session);
  protected readonly back = back;
  protected readonly past = past;
  protected readonly name = computed(() => this.session.user()?.fullName.split(' ')[0] ?? '');

  protected readonly learning = load<LearningItem[]>(() => '/learning');
  protected readonly news = load<Announcement[]>(() => '/announcements');
  private readonly events = load<ScheduleEvent[]>(() => '/schedule');
  private readonly work = load<StudentAssignment[]>(() => '/assignments/mine');
  private readonly catalog = load<Page<CourseSummary>>(() => (this.learning.data()?.length === 0 ? '/courses?size=50' : undefined));

  protected readonly starters = computed(() => this.catalog.data()?.items.filter((course) => !course.prerequisiteId) ?? []);
  protected readonly sorted = computed(() =>
    [...(this.learning.data() ?? [])].sort((a, b) => ORDER.indexOf(a.status) - ORDER.indexOf(b.status) || a.enrollmentId - b.enrollmentId),
  );
  protected readonly running = computed(
    () =>
      this.sorted()
        .filter((item) => item.status === 'ACTIVE' && item.accessActive && item.cohortStatus === 'IN_PROGRESS')
        .sort((a, b) => Number(!a.nextLessonId) - Number(!b.nextLessonId))[0],
  );
  protected readonly active = computed(() => this.sorted().filter((item) => item.status === 'ACTIVE').length);
  protected readonly finished = computed(() => this.sorted().reduce((sum, item) => sum + item.completed, 0));
  protected readonly passed = computed(() => this.sorted().filter((item) => item.status === 'PASSED'));
  protected readonly average = computed(() => {
    const passed = this.passed();
    return passed.length ? (passed.reduce((sum, item) => sum + (item.finalGrade ?? 0), 0) / passed.length).toFixed(1) : null;
  });
  protected readonly live = computed(() =>
    this.events.data()?.find((event) => event.kind === 'LIVE' && new Date(event.at).getTime() > Date.now() - 7_200_000),
  );
  protected readonly tasks = computed(() => (this.work.data() ?? []).filter((task) => task.accessActive));
}
