import { Component, computed, effect, inject, input, linkedSignal, signal } from '@angular/core';
import { DomSanitizer } from '@angular/platform-browser';
import { Api, load } from '../core/api';
import { AnswerSource, LessonPage as Lesson, Post, QuizResult } from '../core/models';
import { Form, Ui } from '../core/ui';
import { UI } from '../shared/ui';

@Component({
  selector: 'app-quiz',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <form class="c" style="gap: 22px" novalidate (submit)="check($event)">
      @if (result(); as r) {
        <p class="al" [class.g]="r.correct === quiz().length" [class.y]="r.correct !== quiz().length" role="status">
          {{ r.correct === quiz().length ? 'All correct.' : r.correct + ' of ' + quiz().length + ' correct. Look at the marked answers, then try again.' }}
        </p>
      }
      @for (question of quiz(); track question.id; let i = $index) {
        <fieldset>
          <legend dir="auto">{{ question.question }}</legend>
          @for (option of question.options; track $index; let j = $index) {
            @let picked = answers()[i] === j;
            <label class="op" [class.yes]="picked && result()?.right?.[i]" [class.no]="picked && result() && !result()!.right[i]">
              <input type="radio" [name]="'q' + i" [checked]="picked" [disabled]="!!result()" (change)="pick(i, j)" />
              <span dir="auto">{{ option }}</span>
              @if (picked && result(); as r) {
                <strong>{{ r.right[i] ? 'Correct' : 'Not this one' }}</strong>
              }
            </label>
          }
        </fieldset>
      }
      @if (error()) {
        <p class="al" role="alert">Answer every question first.</p>
      }
      @if (!lesson().manager) {
        <div>
          @if (result()) {
            <button class="b s" type="button" (click)="again()">Try again</button>
          } @else {
            <button class="b">Check answers</button>
          }
        </div>
      }
    </form>
  `,
})
export class Quiz {
  readonly lesson = input.required<Lesson>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly quiz = computed(() => this.lesson().quiz);
  protected readonly result = linkedSignal<QuizResult | null>(() => this.lesson().attempt);
  protected readonly answers = linkedSignal<number[]>(() => this.lesson().attempt?.answers ?? this.quiz().map(() => -1));
  protected readonly error = signal(false);

  protected pick(question: number, option: number): void {
    this.answers.update((old) => old.map((value, i) => (i === question ? option : value)));
  }

  protected again(): void {
    this.result.set(null);
    this.answers.set(this.quiz().map(() => -1));
  }

  protected async check(event: Event): Promise<void> {
    event.preventDefault();
    this.error.set(this.answers().includes(-1));
    if (!this.error()) {
      const answer = this.api
        .post<QuizResult>(`/lessons/${this.lesson().id}/quiz-attempts`, { answers: this.answers() })
        .then((result) => this.result.set(result));
      await this.ui.run(answer);
    }
  }
}

@Component({
  selector: 'app-posts',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <form class="c" novalidate (submit)="ask($event)">
      <app-field [f]="f" k="content" label="Ask the class a question" [rows]="2" [max]="1000" />
      <div><button class="b" [disabled]="f.busy()">Post question</button></div>
    </form>
    @for (post of posts.data(); track post.id) {
      <div class="thr">
        @for (item of [post, ...post.replies]; track item.id) {
          <div [class.rep]="!$first">
            <div class="r" style="gap: 10px; flex-wrap: nowrap; align-items: flex-start">
              <span [avatar]="item.author" [size]="36"></span>
              <div>
                <strong>{{ item.author.name }}</strong>
                @if (item.instructor) {
                  <span class="tg">Instructor</span>
                }
                <span class="m sm">&nbsp;{{ item.createdAt | ago }}</span>
                <p dir="auto">{{ item.content }}</p>
              </div>
            </div>
          </div>
        }
        <details [open]="open() === post.id" (toggle)="toggled($event, post.id)">
          <summary>Reply</summary>
          <form class="c" novalidate (submit)="reply($event, post.id)">
            @if (open() === post.id) {
              <app-field [f]="r" k="reply" label="Your reply" [rows]="2" [max]="1000" />
            }
            <div><button class="b s" [disabled]="r.busy()">Post reply</button></div>
          </form>
        </details>
      </div>
    } @empty {
      @if (posts.data()) {
        <p class="m">No questions yet. Ask the first one.</p>
      } @else {
        <app-state [of]="posts" />
      }
    }
  `,
})
export class Posts {
  readonly lessonId = input.required<number>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly posts = load<Post[]>(() => `/lessons/${this.lessonId()}/posts`);
  protected readonly f = new Form({ content: '' });
  protected readonly r = new Form({ reply: '' });
  protected readonly open = signal(0);

  protected toggled(event: Event, id: number): void {
    if ((event.target as HTMLDetailsElement).open) {
      if (this.open() !== id) {
        this.r.reset();
      }
      this.open.set(id);
    } else if (this.open() === id) {
      this.open.set(0);
    }
  }

  protected ask(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ content: !v.content.trim() && 'Write your question first' }),
      async (v) => {
        await this.api.post(`/lessons/${this.lessonId()}/posts`, v);
        this.f.reset();
        this.posts.reload();
        this.ui.say('Question posted.');
      },
    );
  }

  protected reply(event: Event, id: number): void {
    this.r.submit(
      event,
      (v) => ({ reply: !v.reply.trim() && 'Write a reply first' }),
      async (v) => {
        await this.api.post(`/posts/${id}/replies`, { content: v.reply });
        this.r.reset();
        this.open.set(0);
        this.posts.reload();
        this.ui.say('Reply posted.');
      },
    );
  }
}

interface Answer {
  question: string;
  answer: string;
  sources: AnswerSource[];
}

@Component({
  selector: 'app-assistant',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <section class="box">
      <h2>Ask the assistant</h2>
      <div class="sg" role="group" aria-label="Where to look">
        <button type="button" [attr.aria-pressed]="!whole()" (click)="whole.set(false)">This lesson</button>
        <button type="button" [attr.aria-pressed]="whole()" (click)="whole.set(true)">Whole course</button>
      </div>
      @for (item of answers(); track $index) {
        <div class="c" style="gap: 8px">
          <p dir="auto" class="qq">{{ item.question }}</p>
          <p dir="auto" style="white-space: pre-wrap">{{ item.answer }}</p>
          @if (item.sources.length) {
            <p class="sm">
              From:
              @for (source of item.sources; track source.lessonId) {
                <a [routerLink]="'/lessons/' + source.lessonId">{{ source.title }}</a
                >{{ $last ? '' : ', ' }}
              }
            </p>
          }
        </div>
      }
      <form class="c" novalidate (submit)="ask($event)">
        <app-field [f]="f" k="question" label="Your question" [rows]="2" [max]="1000" hint="Up to 10 questions an hour" />
        <button class="b" [disabled]="f.busy()">{{ f.busy() ? 'Thinking…' : 'Ask' }}</button>
      </form>
    </section>
  `,
})
export class Assistant {
  readonly lesson = input.required<Lesson>();
  private readonly api = inject(Api);
  protected readonly whole = signal(false);
  protected readonly answers = linkedSignal<number, Answer[]>({ source: () => this.lesson().id, computation: () => [] });
  protected readonly f = new Form({ question: '' });

  protected ask(event: Event): void {
    this.f.submit(
      event,
      (v) => ({ question: !v.question.trim() && 'Write a question first' }),
      async (v) => {
        const { id, courseId } = this.lesson();
        const path = this.whole() ? `/courses/${courseId}/ask` : `/lessons/${id}/ask`;
        const reply = await this.api.post<{ answer: string; sources?: AnswerSource[] }>(path, v);
        this.answers.update((old) => [...old, { question: v.question, answer: reply.answer, sources: reply.sources ?? [] }]);
        this.f.reset();
      },
      (problem) => (problem.status === 429 || problem.status >= 500 ? { question: problem.message } : undefined),
    );
  }
}

@Component({
  imports: [UI, Quiz, Posts, Assistant],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (page.data(); as l) {
        <p>
          <a [routerLink]="'/courses/' + l.courseId + (l.manager ? '/edit' : '')">{{ l.courseTitle }}</a>
        </p>
        <app-head [title]="l.title" [text]="'Lesson ' + (index() + 1) + ' of ' + l.outline.length + ', ' + (l.durationMinutes | plural: 'minute')">
          @if (l.manager) {
            <span chip="VIEW"></span>
            <a class="b s" [routerLink]="'/lessons/' + l.id + '/edit'">Edit lesson</a>
          }
        </app-head>
        <div class="cls">
          <div class="c" style="gap: 20px">
            @if (video(); as file) {
              <div class="pl"><video controls playsinline [src]="file.url"></video></div>
            } @else if (player(); as src) {
              <div class="pl">
                <iframe [src]="src" title="Lesson video" allow="autoplay; fullscreen; picture-in-picture; encrypted-media" allowfullscreen style="position: absolute; inset: 0; width: 100%; height: 100%; border: 0"></iframe>
              </div>
              @if (watch(); as link) {
                <div class="r sp">
                  <span class="m sm">Watch it here, or open it in {{ link.name }}.</span>
                  <a class="b s" [href]="link.url" target="_blank" rel="noopener">Open in {{ link.name }}</a>
                </div>
              }
            }
            <article class="rd">
              <app-pills [options]="tabs()" [value]="shown()" (valueChange)="current.set($event)" />
              <div class="c lb2">
                @switch (shown()) {
                  @case ('text') {
                    @for (line of paragraphs(); track $index) {
                      <p dir="auto" style="white-space: pre-line">{{ line }}</p>
                    }
                  }
                  @case ('files') {
                    @for (file of l.files; track file.id) {
                      <app-file-row [file]="file" />
                    }
                  }
                  @case ('quiz') {
                    <app-quiz [lesson]="l" />
                  }
                  @case ('questions') {
                    <app-posts [lessonId]="l.id" />
                  }
                  @case ('notes') {
                    <form class="c" novalidate (submit)="save($event)">
                      <app-field [f]="notes" k="content" label="Only you can read these" [rows]="7" [max]="20000" />
                      <div><button class="b" [disabled]="notes.busy()">Save notes</button></div>
                    </form>
                  }
                }
              </div>
            </article>
            <div class="r sp">
              <div class="r">
                @if (l.outline[index() - 1]; as before) {
                  <a class="b s" [routerLink]="'/lessons/' + before.id">Previous</a>
                }
                @if (l.outline[index() + 1]; as next) {
                  <a class="b s" [routerLink]="'/lessons/' + next.id">Next: {{ next.title }}</a>
                }
              </div>
              @if (!l.manager) {
                @if (l.outline[index()].done) {
                  <span chip="COMPLETE"></span>
                } @else if (l.canComplete) {
                  <button class="b" type="button" (click)="complete()">Mark as complete</button>
                } @else {
                  <span class="m">You can complete lessons while the group is running.</span>
                }
              }
            </div>
          </div>
          <aside class="c" style="gap: 20px">
            <nav aria-label="Lessons" class="box">
              @if (!l.manager) {
                <app-bar [value]="percent()" />
              }
              <app-steps [lessons]="l.outline" [open]="true" [current]="l.id" />
            </nav>
            @if (!l.manager) {
              <app-assistant [lesson]="l" />
            }
          </aside>
        </div>
      } @else {
        <app-state [of]="page" />
      }
    </div>
  `,
})
export class LessonPage {
  readonly id = input.required<string>();
  readonly tab = input<string>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly sanitizer = inject(DomSanitizer);
  protected readonly page = load<Lesson>(() => '/lessons/' + this.id());
  protected readonly notes = new Form({ content: '' });

  protected readonly current = linkedSignal(() => this.tab() ?? 'text');
  protected readonly tabs = computed(() => {
    const l = this.page.data();
    return [
      ['text', 'Lesson'] as const,
      ...(l?.files.length ? [['files', `Files (${l.files.length})`] as const] : []),
      ...(l?.quiz.length ? [['quiz', 'Quiz'] as const] : []),
      ['questions', `Questions (${l?.posts ?? 0})`] as const,
      ...(l?.manager ? [] : [['notes', 'My notes'] as const]),
    ];
  });
  protected readonly shown = computed(() => (this.tabs().some(([key]) => key === this.current()) ? this.current() : 'text'));
  protected readonly paragraphs = computed(() => this.page.data()?.content.split(/\n\n+/) ?? []);
  protected readonly index = computed(() => this.page.data()?.outline.findIndex((x) => x.id === this.page.data()?.id) ?? 0);
  protected readonly percent = computed(() => {
    const outline = this.page.data()?.outline ?? [];
    return outline.length ? Math.round((outline.filter((x) => x.done).length / outline.length) * 100) : 0;
  });
  protected readonly video = computed(() => this.page.data()?.video, { equal: (a, b) => a?.id === b?.id });
  private readonly source = computed(() => {
    const page = this.page.data();
    if (page?.youtubeId) {
      return 'https://www.youtube-nocookie.com/embed/' + encodeURIComponent(page.youtubeId);
    }
    return page?.driveId ? `https://drive.google.com/file/d/${encodeURIComponent(page.driveId)}/preview` : null;
  });
  protected readonly watch = computed(() => {
    const page = this.page.data();
    if (page?.youtubeId) {
      return { name: 'YouTube', url: 'https://www.youtube.com/watch?v=' + encodeURIComponent(page.youtubeId) };
    }
    return page?.driveId ? { name: 'Google Drive', url: `https://drive.google.com/file/d/${encodeURIComponent(page.driveId)}/view` } : null;
  });
  protected readonly player = computed(() => {
    const url = this.source();
    return url ? this.sanitizer.bypassSecurityTrustResourceUrl(url) : null;
  });

  constructor() {
    const lessonId = computed(() => this.page.data()?.id);
    effect(() => {
      if (lessonId()) {
        this.notes.reset({ content: this.page.data()?.note ?? '' });
      }
    });
  }

  protected save(event: Event): void {
    this.notes.submit(
      event,
      () => ({}),
      async (v) => {
        await this.api.put(`/lessons/${this.id()}/note`, v);
        this.ui.say('Notes saved.');
      },
    );
  }

  protected async complete(): Promise<void> {
    const l = this.page.data()!;
    if (await this.ui.run(this.api.post(`/enrollments/${l.enrollmentId}/lessons/${l.id}/complete`), 'Lesson complete.')) {
      this.page.set({ ...l, outline: l.outline.map((x) => (x.id === l.id ? { ...x, done: true } : x)), note: this.notes.value().content });
    }
  }
}
