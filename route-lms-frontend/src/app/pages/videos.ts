import { Component, computed } from '@angular/core';
import { load } from '../core/api';
import { LearningVideo } from '../core/models';
import { UI } from '../shared/ui';

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (videos.data(); as all) {
        <app-head title="Videos" text="Every video in the courses you joined." />
        @for (course of courses(); track course.id) {
          <section class="c">
            <div class="r sp">
              <h2>
                <a style="color: inherit" [routerLink]="'/courses/' + course.id">{{ course.title }}</a>
              </h2>
              <span class="m">{{ course.done }} of {{ course.videos.length | plural: 'video' }} finished</span>
            </div>
            <div class="cards">
              @for (video of course.videos; track video.lessonId) {
                <article class="card">
                  <div class="thumb">
                    <svg preserveAspectRatio="xMidYMid slice" [cover]="video.art"></svg>
                    @if (picture(video); as src) {
                      <img #image [src]="src" alt="" loading="lazy" referrerpolicy="no-referrer" (error)="image.hidden = true" />
                    }
                    <span class="go"><svg icon="play"></svg></span>
                  </div>
                  <div class="bd">
                    <h3 dir="auto">
                      <a [routerLink]="'/lessons/' + video.lessonId">{{ video.title }}</a>
                    </h3>
                    <div class="r sp sm">
                      <span class="m">{{ video.minutes }} min, {{ video.driveId ? 'Google Drive' : video.youtubeId ? 'YouTube' : 'Uploaded' }}</span>
                      @if (video.done) {
                        <strong style="color: var(--ok)">Finished</strong>
                      }
                    </div>
                  </div>
                </article>
              }
            </div>
          </section>
        } @empty {
          <app-empty title="No videos yet" text="Join a course, and the videos your instructor uploads appear here.">
            <a class="b" routerLink="/courses">See all courses</a>
          </app-empty>
        }
      } @else {
        <app-state [of]="videos" />
      }
    </div>
  `,
})
export class VideosPage {
  protected readonly videos = load<LearningVideo[]>(() => '/learning/videos');
  protected picture(video: LearningVideo): string | null {
    if (video.youtubeId) {
      return `https://i.ytimg.com/vi/${encodeURIComponent(video.youtubeId)}/mqdefault.jpg`;
    }
    return video.driveId ? `https://drive.google.com/thumbnail?id=${encodeURIComponent(video.driveId)}&sz=w480` : null;
  }

  protected readonly courses = computed(() => {
    const courses = new Map<number, { id: number; title: string; done: number; videos: LearningVideo[] }>();
    for (const video of this.videos.data() ?? []) {
      const course = courses.get(video.courseId) ?? { id: video.courseId, title: video.courseTitle, done: 0, videos: [] };
      course.videos.push(video);
      course.done += Number(video.done);
      courses.set(video.courseId, course);
    }
    return [...courses.values()];
  });
}
