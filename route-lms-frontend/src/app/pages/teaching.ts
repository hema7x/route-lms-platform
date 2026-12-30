import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { Api, load } from '../core/api';
import { CourseDetails, CourseOverview, CourseSummary, Group, Lesson, LessonOutline, LessonPage, Page, TeachingHome } from '../core/models';
import { Session } from '../core/session';
import { Form, Ui, tooBig } from '../core/ui';
import { Option } from '../shared/forms';
import { UI } from '../shared/ui';

const VIDEO_MB = 500;
const YOUTUBE = /(?:youtu\.be\/|youtube\.com\/(?:watch\?(?:.*&)?v=|embed\/|shorts\/|live\/))[\w-]{11}/;
const DRIVE = /(?:drive|docs)\.google\.com\/(?:file\/(?:u\/\d+\/)?d\/|(?:open|uc)\?(?:.*&)?id=)[\w-]{20,100}/;
const badLink = (link: string) =>
  !YOUTUBE.test(link) &&
  !DRIVE.test(link) &&
  (/google\.com\/drive\/.*folders/.test(link) ? 'That is a folder. Open the video in Drive and copy its own link' : 'Paste a link to one YouTube or Google Drive video');
const linkOf = (lesson?: LessonPage) =>
  lesson?.youtubeId ? 'https://youtu.be/' + lesson.youtubeId : lesson?.driveId ? `https://drive.google.com/file/d/${lesson.driveId}/view` : '';

const badVideo = (file: File | undefined) =>
  !file
    ? 'Choose a video file'
    : !file.type.startsWith('video/')
      ? 'Choose a video file, such as MP4'
      : file.size > VIDEO_MB * 1048576 && `Choose a video under ${VIDEO_MB} MB`;

const badPdfs = (files: File[]) => (files.some((file) => !/\.pdf$/i.test(file.name)) ? 'Only PDF files work here' : tooBig(files));

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (home.data(); as h) {
        <app-head [title]="'Welcome back, ' + (session.user()!.fullName | first)" [text]="h.toGrade.length + h.toAnswer.length ? (h.toGrade.length | plural: 'answer') + ' to grade and ' + (h.toAnswer.length | plural: 'question') + ' to answer.' : 'You are up to date.'">
          <a class="b" routerLink="/courses/new">New course</a>
        </app-head>
        <div class="nums">
          <div><strong>{{ h.students }}</strong>{{ h.students === 1 ? 'student' : 'students' }}</div>
          <div><strong>{{ h.rating === null ? 'None yet' : h.rating.toFixed(1) }}</strong>average rating</div>
          <div><strong>{{ running() }}</strong>running now</div>
          <div><strong>{{ courses.data()?.length ?? 0 }}</strong>{{ courses.data()?.length === 1 ? 'course' : 'courses' }}</div>
        </div>
        @if (h.toGrade.length || h.toAnswer.length) {
          <div class="gr" style="grid-template-columns: repeat(auto-fit, minmax(min(100%, 380px), 1fr))">
            @if (h.toGrade.length) {
              <div class="c">
                <h2>To grade</h2>
                <ul class="panel todo">
                  @for (item of h.toGrade; track item.submissionId) {
                    <li>
                      <a [routerLink]="'/assignments/' + item.assignmentId" [queryParams]="{ submission: item.submissionId }">{{ item.studentName }}</a>
                      <span class="m sm">{{ item.title }}</span>
                      <span [chip]="item.late ? 'LATE' : 'SUBMITTED'"></span>
                    </li>
                  }
                </ul>
              </div>
            }
            @if (h.toAnswer.length) {
              <div class="c">
                <h2>To answer</h2>
                <ul class="panel todo">
                  @for (item of h.toAnswer; track $index) {
                    <li>
                      <a [routerLink]="'/lessons/' + item.lessonId" [queryParams]="{ tab: 'questions' }" dir="auto">{{ item.content }}</a>
                      <span class="m sm">{{ item.studentName }}, {{ item.createdAt | ago }}</span>
                    </li>
                  }
                </ul>
              </div>
            }
          </div>
        }
        @if (courses.data(); as list) {
          @if (list.length) {
            <div class="c">
              <h2>Your courses</h2>
              <div class="cards">
                @for (course of list; track course.id) {
                  <app-card [art]="course.art" [title]="course.title" [link]="'/courses/' + course.id + '/edit'">
                    <div class="r sp"><span [chip]="course.level"></span><span [chip]="course.status"></span></div>
                    <div foot class="r sp sm">
                      <span class="m">{{ course.lessons | plural: 'lesson' }}, {{ course.minutes }} min</span>
                      @if (course.rating !== null) {
                        <span><app-stars [value]="course.rating" /></span>
                      }
                    </div>
                  </app-card>
                }
              </div>
            </div>
          } @else {
            <app-empty title="No courses yet" text="Create your first course, add lessons, then publish it." />
          }
        }
      } @else {
        <app-state [of]="home" />
      }
    </div>
  `,
})
export class TeachingHomePage {
  protected readonly session = inject(Session);
  protected readonly home = load<TeachingHome>(() => '/teaching/home');
  protected readonly courses = load<CourseSummary[]>(() => '/teaching/courses');
  private readonly groups = load<Group[]>(() => '/cohorts');
  protected readonly running = computed(() => (this.groups.data() ?? []).filter((group) => group.status === 'IN_PROGRESS').length);
}

@Component({
  selector: 'app-course-form',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <form class="box" [style.max-width.px]="course() ? null : 680" novalidate (submit)="save($event)">
      @if (course()) {
        <h2>Details</h2>
      }
      <app-field [f]="f" k="title" label="Title" hint="3 to 150 characters" [max]="150" />
      <app-field [f]="f" k="description" label="Short description" [rows]="2" hint="One or two lines. Students see it on the course card." />
      <app-field [f]="f" k="about" label="About this course" [rows]="7" [max]="5000" hint="The full description: what the course covers and how you teach it" />
      <app-field [f]="f" k="price" label="Price in EGP" type="number" step="any" hint="Write 0 for a free course" />
      <div class="gr">
        <app-select [f]="f" k="level" label="Level" [options]="levels" />
        <app-select [f]="f" k="prerequisiteId" label="Prerequisite" [options]="before()" />
      </div>
      <app-field [f]="f" k="tags" label="Tags" hint="Up to 20, separated by commas" />
      <app-field [f]="f" k="learn" label="What students will learn" [rows]="3" hint="Up to 8 points, one on each line" />
      <app-field [f]="f" k="audience" label="Who it is for" [rows]="2" hint="Up to 8 points, one on each line" />
      <app-field [f]="f" k="requirements" label="What students need first" [rows]="2" hint="Up to 8 points, one on each line" />
      <app-select [f]="f" k="cover" label="Cover" [options]="covers" />
      <div class="r">
        <button class="b" [class.s]="course()" [disabled]="f.busy()">{{ course() ? 'Save changes' : 'Create draft' }}</button>
        @if (!course()) {
          <a class="b s" routerLink="/home">Cancel</a>
        }
      </div>
    </form>
  `,
})
export class CourseForm {
  readonly course = input<CourseDetails>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  private readonly published = load<Page<CourseSummary>>(() => '/courses?size=50&sort=title');

  protected readonly levels: Option[] = [
    ['BEGINNER', 'Beginner'],
    ['INTERMEDIATE', 'Intermediate'],
    ['ADVANCED', 'Advanced'],
  ];
  protected readonly covers: Option[] = [
    ['', 'Match the tags'],
    ['cup', 'Coffee cup'],
    ['db', 'Database'],
    ['leaf', 'Leaf'],
    ['hex', 'Hexagons'],
    ['dial', 'Dial'],
    ['test', 'Checklist'],
    ['book', 'Book'],
  ];
  protected readonly before = computed((): Option[] => [
    ['', 'None'],
    ...(this.published.data()?.items ?? []).filter((other) => other.id !== this.course()?.id).map((other): Option => [other.id, other.title]),
  ]);
  protected readonly f = new Form({ title: '', description: '', level: 'BEGINNER', prerequisiteId: '', tags: '', learn: '', cover: '', price: '0', about: '', audience: '', requirements: '' });

  constructor() {
    const id = computed(() => this.course()?.id);
    effect(() => {
      if (id()) {
        const course = untracked(this.course)!;
        untracked(() =>
          this.f.reset({
            title: course.title,
            description: course.description,
            level: course.level,
            prerequisiteId: String(course.prerequisiteId ?? ''),
            tags: course.tags.join(', '),
            learn: course.learn.join('\n'),
            cover: course.cover ?? '',
            price: String(course.price),
            about: course.about ?? '',
            audience: course.audience.join('\n'),
            requirements: course.requirements.join('\n'),
          }),
        );
      }
    });
  }

  protected save(event: Event): void {
    this.f.submit(
      event,
      (v) => ({
        title: v.title.trim().length < 3 && 'Enter 3 to 150 characters',
        description: !v.description.trim() && 'Describe the course',
        tags: split(v.tags, ',').length > 20 && 'Use up to 20 tags',
        price: (v.price === '' || !(Number(v.price) >= 0 && Number(v.price) <= 100000)) && 'Enter a price from 0 to 100,000',
        learn: split(v.learn, '\n').length > 8 && 'Write up to 8 points',
        audience: split(v.audience, '\n').length > 8 && 'Write up to 8 points',
        requirements: split(v.requirements, '\n').length > 8 && 'Write up to 8 points',
      }),
      async (v) => {
        const course = this.course();
        const body = {
          title: v.title.trim(),
          description: v.description.trim(),
          level: v.level,
          prerequisiteId: v.prerequisiteId ? Number(v.prerequisiteId) : null,
          tags: split(v.tags, ','),
          learn: split(v.learn, '\n'),
          cover: v.cover || null,
          price: Math.round(Number(v.price) * 100) / 100,
          about: v.about.trim() || null,
          audience: split(v.audience, '\n'),
          requirements: split(v.requirements, '\n'),
        };
        if (course) {
          await this.api.put('/courses/' + course.id, body);
          this.ui.say('Course saved.');
        } else {
          const created = await this.api.post<CourseDetails>('/courses', body);
          await this.router.navigateByUrl(`/courses/${created.id}/edit`);
          this.ui.say('Draft created. Now add the first lesson.');
        }
      },
      (problem) => {
        const list = problem.fields.map((field) => field.field.split('[')).find((parts) => parts.length > 1)?.[0];
        return list ? { [list]: list === 'tags' ? 'Each tag can have up to 50 characters' : 'Each point can have up to 200 characters' } : undefined;
      },
    );
  }
}

const split = (text: string, mark: string) =>
  text
    .split(mark)
    .map((part) => part.trim())
    .filter(Boolean);

@Component({
  imports: [UI, CourseForm],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      <app-head title="New course" text="It starts as a draft that only you can see." />
      <app-course-form />
    </div>
  `,
})
export class NewCoursePage {}

@Component({
  imports: [UI, CourseForm],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (details.data(); as c) {
        @if (overview.data(); as o) {
          <p><a routerLink="/home">My courses</a></p>
          <app-head [title]="c.title" [text]="c.status === 'DRAFT' ? 'A course needs at least one lesson before you can publish it.' : 'Changes show to students at once.'">
            <span [chip]="c.status"></span>
            <a class="b s" routerLink="/materials">Upload videos or PDFs</a>
            <a class="b s" [routerLink]="'/courses/' + c.id">View as student</a>
            @if (c.status === 'DRAFT') {
              <button class="b" type="button" (click)="publish()">Publish</button>
            } @else if (c.status === 'PUBLISHED') {
              <button class="b d" type="button" (click)="archive()">Archive</button>
            }
          </app-head>
          <div class="two" style="grid-template-columns: repeat(auto-fit, minmax(min(100%, 400px), 1fr))">
            <div class="box">
              <div class="r sp">
                <h2>Lessons</h2>
                @if (c.status !== 'ARCHIVED') {
                  <a class="b" [routerLink]="'/courses/' + c.id + '/lessons/new'">Add lesson</a>
                }
              </div>
              @if (o.lessons.length) {
                <ol class="ed">
                  @for (lesson of o.lessons; track lesson.id; let i = $index) {
                    <li>
                      <b>{{ i + 1 }}</b>
                      <div class="g">
                        <strong dir="auto">{{ lesson.title }}</strong>
                        <div class="r" style="gap: 4px 12px">
                          <span class="m sm">{{ lesson.minutes }} min</span>
                          <app-tags [lesson]="lesson" />
                        </div>
                      </div>
                      <div class="r" style="gap: 2px">
                        @if (c.status !== 'ARCHIVED') {
                          <button type="button" class="ib" [disabled]="$first || moving()" (click)="move(i, -1)" [attr.aria-label]="'Move ' + lesson.title + ' up'">↑</button>
                          <button type="button" class="ib" [disabled]="$last || moving()" (click)="move(i, 1)" [attr.aria-label]="'Move ' + lesson.title + ' down'">↓</button>
                          <a class="ib t" [routerLink]="'/lessons/' + lesson.id + '/edit'">Edit</a>
                        }
                        <a class="ib t" [routerLink]="'/lessons/' + lesson.id">Preview</a>
                      </div>
                    </li>
                  }
                </ol>
              } @else {
                <p class="m">No lessons yet. Add a video, a PDF or plain text.</p>
              }
            </div>
            <app-course-form [course]="c" />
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
export class CourseEditPage {
  readonly id = input.required<string>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly moving = signal(false);
  protected readonly details = load<CourseDetails>(() => '/courses/' + this.id());
  protected readonly overview = load<CourseOverview>(() => `/courses/${this.id()}/overview`);

  protected async move(from: number, by: number): Promise<void> {
    const overview = this.overview.data()!;
    const lessons = [...overview.lessons];
    [lessons[from], lessons[from + by]] = [lessons[from + by], lessons[from]];
    this.moving.set(true);
    if (await this.ui.run(this.api.put(`/courses/${this.id()}/lesson-order`, { lessonIds: lessons.map((lesson) => lesson.id) }), 'Order saved.')) {
      this.overview.set({ ...overview, lessons });
    }
    this.moving.set(false);
  }

  protected async publish(): Promise<void> {
    if (await this.ui.run(this.api.patch(`/courses/${this.id()}/publish`), 'Published. You can open a group for it now.')) {
      this.details.reload();
    }
  }

  protected async archive(): Promise<void> {
    if (
      (await this.ui.ask('Archive this course?', 'It leaves the catalog and you cannot edit it any more.', 'Archive', 'Keep it')) &&
      (await this.ui.run(this.api.patch(`/courses/${this.id()}/archive`), 'The course is archived.'))
    ) {
      this.details.reload();
    }
  }
}

const EMPTY_LESSON = { title: '', content: '', source: 'none', link: '', video: [] as File[], minutes: '', pdfs: [] as File[] };
const EMPTY_QUESTION = { question: '', o1: '', o2: '', o3: '', o4: '', answer: '1' };

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (id() ? page.data() : course.data()) {
        <p>
          <a [routerLink]="'/courses/' + courseId() + '/edit'">{{ page.data()?.courseTitle ?? course.data()?.title }}</a>
        </p>
        <app-head [title]="id() ? 'Edit lesson' : 'New lesson'">
          @if (id()) {
            <a class="b s" [routerLink]="'/lessons/' + id()">Preview</a>
            <button class="b d" type="button" (click)="remove()">Delete lesson</button>
          }
        </app-head>
        <form class="two" novalidate (submit)="save($event)">
          <div class="box">
            <app-field [f]="f" k="title" label="Title" [max]="200" />
            <app-field [f]="f" k="content" label="Lesson text" [rows]="11" hint="The AI assistant answers students from this text, so write the key points even when the lesson is a video." />
          </div>
          <div class="c" style="gap: 20px">
            <div class="box">
              <h2>Video</h2>
              <app-select [f]="f" k="source" label="Source" [options]="sources" />
              @if (f.value().source === 'link') {
                <app-field [f]="f" k="link" label="Google Drive or YouTube link" type="url" hint="In Drive, choose Share, then Anyone with the link, then Copy link." placeholder="https://drive.google.com/file/d/..." />
              }
              @if (f.value().source === 'file') {
                @if (page.data()?.video; as video) {
                  <p class="sm">Current: <strong>{{ video.name }}</strong>, {{ video.size | size }}</p>
                }
                <app-file [f]="f" k="video" [label]="page.data()?.video ? 'Replace it' : 'Video file'" accept="video/*" hint="MP4 or WebM, up to 500 MB" />
              }
              <app-field [f]="f" k="minutes" label="Lesson length in minutes" type="number" />
            </div>
            <div class="box">
              <h2>Files</h2>
              @for (file of page.data()?.files; track file.id) {
                <app-file-row [file]="file">
                  <button type="button" class="lk" style="color: var(--bad)" (click)="removeFile(file.id)">Remove</button>
                </app-file-row>
              }
              <app-file [f]="f" k="pdfs" label="Add PDF files" accept="application/pdf,.pdf" hint="Up to 20 MB each. You can choose several." [multiple]="true" />
            </div>
            <button class="b" [disabled]="f.busy()">{{ f.busy() ? 'Saving…' : id() ? 'Save lesson' : 'Add lesson' }}</button>
          </div>
        </form>
        @if (page.data(); as lesson) {
          <section class="box">
            <h2>Quiz</h2>
            @if (lesson.quiz.length) {
              <ol class="ed">
                @for (question of lesson.quiz; track question.id) {
                  <li>
                    <b>{{ $index + 1 }}</b>
                    <div class="g">
                      <strong dir="auto">{{ question.question }}</strong
                      ><br /><span class="m sm">Answer: {{ question.options[question.answerIndex ?? 0] }}</span>
                    </div>
                    <button type="button" class="lk" style="color: var(--bad)" (click)="removeQuestion(question.id)">Remove</button>
                  </li>
                }
              </ol>
            } @else {
              <p class="m">No questions yet.</p>
            }
            <form class="c" novalidate (submit)="addQuestion($event)">
              <h3>Add a question</h3>
              <app-field [f]="q" k="question" label="Question" [max]="500" />
              <div class="gr">
                @for (n of [1, 2, 3, 4]; track n) {
                  <app-field [f]="q" [k]="'o' + n" [label]="'Choice ' + n + (n > 2 ? ' (optional)' : '')" [max]="300" />
                }
                <app-select [f]="q" k="answer" label="Correct choice" [options]="choices" />
              </div>
              <div><button class="b s" [disabled]="q.busy()">Add question</button></div>
            </form>
          </section>
        }
      } @else {
        <app-state [of]="id() ? page : course" />
      }
    </div>
  `,
})
export class LessonEditPage {
  readonly id = input<string>();
  readonly course_ = input<string>(undefined, { alias: 'courseId' });
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  protected readonly page = load<LessonPage>(() => (this.id() ? '/lessons/' + this.id() : undefined));
  protected readonly course = load<CourseDetails>(() => (this.course_() ? '/courses/' + this.course_() : undefined));
  protected readonly courseId = computed(() => this.course_() ?? this.page.data()?.courseId);
  protected readonly f = new Form(EMPTY_LESSON);
  protected readonly q = new Form(EMPTY_QUESTION);
  private stored = 0;

  protected readonly sources: Option[] = [
    ['none', 'No video'],
    ['file', 'Upload a video'],
    ['link', 'Google Drive or YouTube link'],
  ];
  protected readonly choices: Option[] = [1, 2, 3, 4].map((n): Option => [n, 'Choice ' + n]);

  constructor() {
    const lessonId = computed(() => this.page.data()?.id);
    effect(() => {
      if (lessonId()) {
        untracked(() => this.fill(this.page.data()!));
      }
    });
  }

  private fill(lesson: LessonPage): void {
    this.f.reset({
      ...EMPTY_LESSON,
      title: lesson.title,
      content: lesson.content,
      source: lesson.video ? 'file' : linkOf(lesson) ? 'link' : 'none',
      link: linkOf(lesson),
      minutes: String(lesson.durationMinutes),
    });
  }

  protected save(event: Event): void {
    const old = this.page.data();
    this.f.submit(
      event,
      (v) => ({
        title: !v.title.trim() && 'Give the lesson a title',
        content: !v.content.trim() && 'Write the lesson text',
        link: v.source === 'link' && badLink(v.link),
        video: v.source === 'file' && (v.video.length > 0 || !old?.video) && badVideo(v.video[0]),
        minutes: !(Number(v.minutes) >= 1) && 'Enter 1 or more',
        pdfs: badPdfs(v.pdfs),
      }),
      async (v) => {
        const body = { title: v.title.trim(), content: v.content.trim(), durationMinutes: Math.round(Number(v.minutes)) };
        let id = old?.id ?? this.stored;
        if (id) {
          await this.api.put('/lessons/' + id, body);
        } else {
          const orderIndex = Math.max(0, ...this.course.data()!.lessons.map((lesson) => lesson.orderIndex)) + 1;
          id = (await this.api.post<Lesson>(`/courses/${this.courseId()}/lessons`, { ...body, orderIndex })).id;
          this.stored = id;
        }
        await this.media(id, v, old);
        if (old) {
          const fresh = await this.api.get<LessonPage>('/lessons/' + id);
          this.page.set(fresh);
          this.fill(fresh);
          this.ui.say('Lesson saved.');
        } else {
          await this.router.navigateByUrl(`/lessons/${id}/edit`);
          this.ui.say('Lesson added. You can add a quiz below.');
        }
      },
    );
  }

  private async media(id: number, v: typeof EMPTY_LESSON, old?: LessonPage): Promise<void> {
    const oldLink = linkOf(old);
    if (v.source === 'file' && v.video[0]) {
      const file = await this.api.upload(v.video[0], (percent) => this.ui.say(`Uploading the video, ${percent}%`, false, true));
      await this.api.put(`/lessons/${id}/video`, { fileId: file.id });
      this.f.set('video', []);
    } else if (v.source === 'link' && v.link.trim() !== oldLink) {
      await this.api.put(`/lessons/${id}/video`, { link: v.link.trim() });
    } else if (v.source === 'none' && (old?.video || oldLink)) {
      await this.api.put(`/lessons/${id}/video`, {});
    }
    if (v.pdfs.length) {
      const fileIds: number[] = [];
      for (const pdf of v.pdfs) {
        this.ui.say(`Uploading ${pdf.name}…`, false, true);
        fileIds.push((await this.api.upload(pdf)).id);
      }
      await this.api.post(`/lessons/${id}/files`, { fileIds });
      this.f.set('pdfs', []);
    }
  }

  protected async remove(): Promise<void> {
    const lesson = this.page.data()!;
    if (
      (await this.ui.ask(`Delete ${lesson.title}?`, 'Its video, files, quiz and questions go too. You cannot undo this.', 'Delete lesson', 'Keep it')) &&
      (await this.ui.run(this.api.delete('/lessons/' + lesson.id), 'Lesson deleted.'))
    ) {
      this.router.navigateByUrl(`/courses/${lesson.courseId}/edit`);
    }
  }

  protected async removeFile(fileId: number): Promise<void> {
    const lesson = this.page.data()!;
    if (await this.ui.run(this.api.delete(`/lessons/${lesson.id}/files/${fileId}`), 'File removed.')) {
      this.page.set({ ...lesson, files: lesson.files.filter((file) => file.id !== fileId) });
    }
  }

  protected addQuestion(event: Event): void {
    this.q.submit(
      event,
      (v) => ({
        question: !v.question.trim() && 'Write the question',
        o1: !v.o1.trim() && 'Write this choice',
        o2: !v.o2.trim() && 'Write this choice',
        answer: ![v.o1, v.o2, v.o3, v.o4][Number(v.answer) - 1].trim() && 'This choice is empty',
      }),
      async (v) => {
        const all = [v.o1, v.o2, v.o3, v.o4].map((option) => option.trim());
        const answerIndex = all.slice(0, Number(v.answer) - 1).filter(Boolean).length;
        await this.api.post(`/lessons/${this.id()}/quiz-questions`, { question: v.question.trim(), options: all.filter(Boolean), answerIndex });
        this.q.reset();
        await this.reloadQuiz();
        this.ui.say('Question added.');
      },
    );
  }

  protected async removeQuestion(id: number): Promise<void> {
    if (await this.ui.run(this.api.delete('/quiz-questions/' + id), 'Question removed.')) {
      await this.reloadQuiz();
    }
  }

  private async reloadQuiz(): Promise<void> {
    const fresh = await this.api.get<LessonPage>('/lessons/' + this.id());
    this.page.set(fresh);
  }
}

interface Shelf {
  course: CourseSummary;
  lessons: LessonOutline[];
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (courses.data(); as all) {
        @if (!active().length) {
          <app-head title="Videos and files" />
          <app-empty title="Create a course first" text="Then upload its videos and PDFs here.">
            <a class="b" routerLink="/courses/new">New course</a>
          </app-empty>
        } @else {
          <app-head title="Videos and files" text="Upload once and students in the course see it in the lesson." />
          <div class="two">
            <div class="c" style="gap: 24px">
              @for (shelf of shelves(); track shelf.course.id) {
                <div class="box">
                  <div class="r sp">
                    <h2>{{ shelf.course.title }}</h2>
                    <span [chip]="shelf.course.status"></span>
                  </div>
                  @if (shelf.lessons.length) {
                    <ol class="ed">
                      @for (lesson of shelf.lessons; track lesson.id) {
                        <li>
                          <b>{{ $index + 1 }}</b>
                          <div class="g">
                            <a [routerLink]="'/lessons/' + lesson.id + '/edit'"><strong dir="auto">{{ lesson.title }}</strong></a>
                            <div class="r" style="gap: 4px 12px; margin-top: 4px">
                              @if (!lesson.video && !lesson.files) {
                                <span class="m sm">No video or files yet</span>
                              }
                              <app-tags [lesson]="lesson" />
                            </div>
                          </div>
                        </li>
                      }
                    </ol>
                  } @else {
                    <p class="m">No lessons yet.</p>
                  }
                </div>
              } @empty {
                <div class="load"></div>
              }
            </div>
            <form class="box" style="position: sticky; top: 90px" novalidate (submit)="upload($event)">
              <h2>Upload</h2>
              <app-kind [f]="f" k="kind" label="What is it?" [options]="kinds" />
              <div class="fd">
                <label for="lesson">Lesson</label>
                <select id="lesson" (change)="choose($event)">
                  @for (shelf of shelves(); track shelf.course.id) {
                    <optgroup [label]="shelf.course.title">
                      @for (lesson of shelf.lessons; track lesson.id) {
                        <option [value]="lesson.id" [selected]="f.value().lesson === '' + lesson.id">{{ lesson.title }}</option>
                      }
                      <option [value]="'new' + shelf.course.id" [selected]="f.value().lesson === 'new' + shelf.course.id">New lesson in {{ shelf.course.title }}</option>
                    </optgroup>
                  }
                </select>
              </div>
              @if (fresh()) {
                <app-field [f]="f" k="title" label="Lesson title" [max]="200" />
                <app-field [f]="f" k="about" label="What it covers" [rows]="3" hint="The AI assistant answers from this text." />
              }
              @if (f.value().kind === 'video') {
                <app-file [f]="f" k="video" label="Video file" accept="video/*" hint="MP4 or WebM, up to 500 MB. It replaces the current video." />
              } @else if (f.value().kind === 'link') {
                <app-field [f]="f" k="link" label="Google Drive or YouTube link" type="url" hint="In Drive, choose Share, then Anyone with the link, then Copy link." placeholder="https://drive.google.com/file/d/..." />
              } @else {
                <app-file [f]="f" k="pdfs" label="PDF files" accept="application/pdf,.pdf" hint="Up to 20 MB each. You can choose several." [multiple]="true" />
              }
              <button class="b" [disabled]="f.busy()">{{ f.busy() ? 'Saving…' : f.value().kind === 'link' ? 'Add video' : 'Upload' }}</button>
            </form>
          </div>
        }
      } @else {
        <app-state [of]="courses" />
      }
    </div>
  `,
})
export class MaterialsPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly courses = load<CourseSummary[]>(() => '/teaching/courses');
  protected readonly active = computed(() => (this.courses.data() ?? []).filter((course) => course.status !== 'ARCHIVED'));
  protected readonly shelves = signal<Shelf[]>([]);
  protected readonly kinds = [
    ['video', 'Video', 'play'],
    ['link', 'Google Drive', 'clip'],
    ['pdf', 'PDF', 'file'],
  ] as const;
  protected readonly f = new Form({ kind: 'video', lesson: '', title: '', about: '', link: '', video: [] as File[], pdfs: [] as File[] });
  protected readonly fresh = computed(() => this.f.value().lesson.startsWith('new'));

  constructor() {
    effect(() => {
      const courses = this.active();
      untracked(() => this.ui.run(this.fill(courses)));
    });
  }

  private async fill(courses: CourseSummary[]): Promise<void> {
    const shelves = await Promise.all(
      courses.map(async (course) => ({ course, lessons: (await this.api.get<CourseOverview>(`/courses/${course.id}/overview`)).lessons })),
    );
    this.shelves.set(shelves);
    if (!this.f.value().lesson && shelves.length) {
      this.f.set('lesson', String(shelves[0].lessons[0]?.id ?? 'new' + shelves[0].course.id));
    }
  }

  protected choose(event: Event): void {
    this.f.set('lesson', (event.target as HTMLSelectElement).value);
  }

  protected upload(event: Event): void {
    this.f.submit(
      event,
      (v) => ({
        title: this.fresh() && !v.title.trim() && 'Give the lesson a title',
        about: this.fresh() && !v.about.trim() && 'Write one line at least',
        video: v.kind === 'video' && badVideo(v.video[0]),
        link: v.kind === 'link' && badLink(v.link),
        pdfs: v.kind === 'pdf' && (v.pdfs.length ? badPdfs(v.pdfs) : 'Choose a PDF'),
      }),
      async (v) => {
        const files = v.kind === 'video' ? v.video.slice(0, 1) : v.kind === 'pdf' ? v.pdfs : [];
        const fileIds: number[] = [];
        for (const file of files) {
          fileIds.push((await this.api.upload(file, (percent) => this.ui.say(`Uploading ${file.name}, ${percent}%`, false, true))).id);
        }
        let id = Number(v.lesson);
        if (this.fresh()) {
          const courseId = v.lesson.slice(3);
          const { lessons } = await this.api.get<CourseDetails>('/courses/' + courseId);
          const orderIndex = Math.max(0, ...lessons.map((lesson) => lesson.orderIndex)) + 1;
          id = (await this.api.post<Lesson>(`/courses/${courseId}/lessons`, { title: v.title.trim(), content: v.about.trim(), orderIndex, durationMinutes: 10 })).id;
        }
        if (v.kind === 'video') {
          await this.api.put(`/lessons/${id}/video`, { fileId: fileIds[0] });
        } else if (v.kind === 'link') {
          await this.api.put(`/lessons/${id}/video`, { link: v.link.trim() });
        } else {
          await this.api.post(`/lessons/${id}/files`, { fileIds });
        }
        this.f.reset({ kind: v.kind, lesson: String(id), title: '', about: '', link: '', video: [], pdfs: [] });
        await this.fill(this.active());
        const lesson = this.shelves()
          .flatMap((shelf) => shelf.lessons)
          .find((item) => item.id === id);
        this.ui.say(`${v.kind === 'link' ? 'Added' : 'Uploaded'} to ${lesson?.title}.`);
      },
    );
  }
}
