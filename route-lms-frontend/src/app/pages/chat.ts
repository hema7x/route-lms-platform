import { Component, ElementRef, computed, effect, inject, input, signal, untracked, viewChild } from '@angular/core';
import { Api, load } from '../core/api';
import { clock } from '../core/format';
import { Chat, ChatMessage, Group } from '../core/models';
import { Session } from '../core/session';
import { Ui, tooBig } from '../core/ui';
import { back, hue } from '../shared/graphics';
import { UI } from '../shared/ui';

const EMOJI = ['👍', '❤️', '😂', '🎉'];
const POLL = 3000;
const GAP = 900_000;

interface Row {
  m: ChatMessage;
  own: boolean;
  day: string;
  fresh: number;
  first: boolean;
  last: boolean;
  image: boolean;
}

@Component({
  selector: 'app-chat',
  imports: [UI],
  host: { class: 'ct' },
  template: `
    @let g = group();
    <div class="app2">
      <nav class="gl" aria-label="Your groups">
        <strong class="glh">Chats</strong>
        @for (chat of chats(); track chat.id) {
          <a [routerLink]="'/groups/' + chat.id" [queryParams]="{ tab: 'chat' }" [attr.aria-current]="chat.id === g.id ? 'page' : null">
            <span class="cv3" [style.background]="back(chat.art)"><svg preserveAspectRatio="xMidYMid slice" [cover]="chat.art"></svg></span>
            <span class="gt">
              <span
                ><strong>{{ chat.courseTitle }}</strong
                ><small>{{ chat.lastMessage ? stamp(chat.lastMessage.createdAt) : '' }}</small></span
              >
              <span>
                <span class="ell">
                  @if (chat.lastMessage; as last) {
                    {{ last.authorId === me() ? 'You' : (last.authorName | first) }}: {{ last.text }}
                  } @else {
                    {{ chat.name }}
                  }
                </span>
                @if (chat.unread && chat.id !== g.id) {
                  <b>{{ chat.unread }}</b>
                }
              </span>
            </span>
          </a>
        }
      </nav>
      <section class="cw" aria-label="Group chat">
        <header>
          <span class="cv3" [style.background]="back(g.art)"><svg preserveAspectRatio="xMidYMid slice" [cover]="g.art"></svg></span>
          <div class="g">
            <strong>{{ g.courseTitle }}, {{ g.name }}</strong
            ><small class="ell">{{ names() }}</small>
          </div>
          <span class="stk" aria-hidden="true">
            @for (person of people().slice(0, 4); track person.id) {
              <span [avatar]="person" [size]="34" [tinted]="true"></span>
            }
            @if (people().length > 4) {
              <span class="av" style="width: 34px; height: 34px; font-size: 13px; background: var(--tint); color: var(--ink)">+{{ people().length - 4 }}</span>
            }
          </span>
        </header>
        <div class="cb" id="chat" #box tabindex="0" role="log" aria-label="Messages" (pointerover)="place($event)" (focusin)="place($event)">
          @for (row of rows(); track row.m.id) {
            @let m = row.m;
            @if (row.day) {
              <div class="dd">
                <span>{{ row.day }}</span>
              </div>
            }
            @if (row.fresh) {
              <div class="dd nw">
                <span>{{ row.fresh | plural: 'new message' }}</span>
              </div>
            }
            <div class="bm" [class.me]="row.own" [class.st]="row.first" [class.en]="row.last">
              @if (!row.own) {
                @if (row.last) {
                  <span [avatar]="m.author" [size]="34" [tinted]="true"></span>
                } @else {
                  <span class="ph"></span>
                }
              }
              <div class="bw">
                <div class="bb" [class.im]="row.image && !m.content" tabindex="0">
                  @if (row.first && !row.own) {
                    <strong class="wh2" [style.color]="ink(m.author.id)"
                      >{{ m.author.name }}
                      @if (m.author.id === g.instructor.id) {
                        <em>Instructor</em>
                      }
                    </strong>
                  }
                  @if (m.replyTo; as quote) {
                    <span class="qt" [style.border-color]="hue(quote.authorId)">
                      <strong [style.color]="ink(quote.authorId)">{{ quote.authorId === me() ? 'You' : quote.authorName }}</strong>
                      <span dir="auto">{{ quote.text }}</span>
                    </span>
                  }
                  @if (m.file; as file) {
                    @if (row.image) {
                      <a class="ph2" [href]="file.url" target="_blank" rel="noopener" [attr.aria-label]="'Open ' + file.name"><img [src]="file.url" [alt]="file.name" (load)="grown()" /></a>
                    } @else {
                      <a class="fb" [href]="file.url" target="_blank" rel="noopener" style="text-decoration: none">
                        <svg icon="file"></svg>
                        <span
                          ><strong>{{ file.name }}</strong
                          ><small>{{ file.size | size }}</small></span
                        >
                      </a>
                    }
                  }
                  @if (m.content) {
                    <span class="tx" dir="auto">{{ m.content }}</span>
                  }
                  <time>{{ m.createdAt | clock }}</time>
                </div>
                <div class="tl" role="group" aria-label="Message actions">
                  @for (emoji of emojis; track emoji; let i = $index) {
                    <button type="button" (click)="react(m, i)" [attr.aria-label]="'React ' + emoji">{{ emoji }}</button>
                  }
                  <button type="button" class="w" (click)="quote(m)">Reply</button>
                  @if (row.own || me() === g.instructor.id) {
                    <button type="button" class="w" style="color: var(--bad)" (click)="remove(m)">Delete</button>
                  }
                </div>
                @if (m.reactions.length) {
                  <div class="rx">
                    @for (r of m.reactions; track r.emoji) {
                      <button type="button" (click)="react(m, r.emoji)" [attr.aria-pressed]="r.mine" [title]="r.names.join(', ')">{{ emojis[r.emoji] }} {{ r.names.length }}</button>
                    }
                  </div>
                }
              </div>
            </div>
          } @empty {
            @if (chat.data()) {
              <div class="em"><svg logo width="76"></svg><strong>No messages yet</strong><span>Say hello to the group.</span></div>
            } @else {
              <app-state [of]="chat" />
            }
          }
        </div>
        <form class="cf" novalidate (submit)="send($event)">
          @if (error()) {
            <p class="er" role="alert">{{ error() }}</p>
          }
          @if (reply(); as to) {
            <div class="rb">
              <span class="qt" [style.border-color]="hue(to.author.id)">
                <strong [style.color]="ink(to.author.id)">Reply to {{ to.author.id === me() ? 'yourself' : to.author.name }}</strong>
                <span dir="auto">{{ to.content || to.file?.name }}</span>
              </span>
              <button type="button" (click)="reply.set(null)" aria-label="Cancel reply">✕</button>
            </div>
          }
          @if (file(); as chosen) {
            <div class="rb">
              <span class="tg"><svg icon="file" [size]="18"></svg><span>{{ chosen.name }}, {{ chosen.size | size }}</span></span>
              <button type="button" (click)="file.set(null)" aria-label="Remove file">✕</button>
            </div>
          }
          <div class="ci">
            <label class="at" title="Attach a file">
              <input type="file" #picker aria-label="Attach a file" (change)="choose(picker)" />
              <svg icon="clip"></svg>
            </label>
            <textarea #writer rows="1" maxlength="2000" dir="auto" placeholder="Write a message" aria-label="Message" [value]="text()" (input)="typed(writer)" (keydown.enter)="enter($event)"></textarea>
            <button class="sd" aria-label="Send" [disabled]="busy()">
              <svg width="24" height="24" viewBox="0 0 24 24" aria-hidden="true"><path d="M3 3l19 9-19 9 3-9zM6 12h8" fill="currentColor" stroke="var(--btn)" stroke-width="1.8" /></svg>
            </button>
          </div>
        </form>
      </section>
    </div>
  `,
})
export class GroupChat {
  readonly group = input.required<Group>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly session = inject(Session);
  private readonly box = viewChild.required<ElementRef<HTMLElement>>('box');
  private readonly writer = viewChild.required<ElementRef<HTMLTextAreaElement>>('writer');

  protected readonly back = back;
  protected readonly hue = hue;
  protected readonly emojis = EMOJI;
  protected readonly me = computed(() => this.session.user()?.id);
  private readonly groupId = computed(() => this.group().id);
  protected readonly chat = load<Chat>(() => `/cohorts/${this.groupId()}/messages`);
  private readonly groups = load<Group[]>(() => '/cohorts');

  protected readonly text = signal('');
  protected readonly file = signal<File | null>(null);
  protected readonly reply = signal<ChatMessage | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  private readonly marker = signal<{ group: number; read: number } | null>(null);
  private stick = true;

  protected readonly people = computed(() => [this.group().instructor, ...(this.group().people ?? [])]);
  protected readonly names = computed(() =>
    this.people()
      .map((person) => (person.id === this.me() ? 'You' : person.name.split(' ')[0]))
      .join(', '),
  );
  protected readonly chats = computed(() =>
    (this.groups.data() ?? [])
      .filter((group) => group.status !== 'CANCELLED' && group.accessActive)
      .sort((a, b) => (b.lastMessage?.createdAt ?? '').localeCompare(a.lastMessage?.createdAt ?? '')),
  );

  protected readonly rows = computed((): Row[] => {
    const list = this.chat.data()?.messages ?? [];
    const read = this.marker()?.group === this.groupId() ? this.marker()!.read : Infinity;
    const fresh = list.filter((m) => m.author.id !== this.me() && m.id > read);
    return list.map((m, i) => {
      const before = list[i - 1];
      const after = list[i + 1];
      const newDay = !before || !sameDay(before.createdAt, m.createdAt);
      const isFresh = m.id === fresh[0]?.id;
      return {
        m,
        own: m.author.id === this.me(),
        day: newDay ? dayName(m.createdAt) : '',
        fresh: isFresh ? fresh.length : 0,
        first: newDay || isFresh || before.author.id !== m.author.id || apart(before, m),
        last: !after || after.author.id !== m.author.id || !sameDay(m.createdAt, after.createdAt) || apart(m, after),
        image: !!m.file?.contentType.startsWith('image/'),
      };
    });
  });

  constructor() {
    effect((onCleanup) => {
      const id = this.groupId();
      this.stick = true;
      const timer = setInterval(() => document.hidden || this.poll(id), POLL);
      onCleanup(() => clearInterval(timer));
    });
    effect(() => {
      const chat = this.chat.data();
      if (!chat) {
        return;
      }
      untracked(() => {
        if (this.marker()?.group !== this.groupId()) {
          this.marker.set({ group: this.groupId(), read: chat.lastReadId });
        }
        const last = chat.messages.at(-1);
        if (last && last.id > chat.lastReadId && last.author.id !== this.me() && !document.hidden) {
          this.api.post(`/cohorts/${this.groupId()}/messages/seen`).then(
            () => this.session.reloadBadges(),
            () => undefined,
          );
        }
      });
      setTimeout(() => this.stick && this.bottom());
    });
  }

  protected ink(id: number): string {
    return `color-mix(in srgb, ${hue(id)} var(--hm), #fff)`;
  }

  protected stamp(when: string): string {
    return sameDay(when, new Date()) ? clock(when) : new Date(when).toLocaleDateString('en-GB', { day: 'numeric', month: 'short' });
  }

  protected typed(area: HTMLTextAreaElement): void {
    this.text.set(area.value);
    area.style.height = 'auto';
    area.style.height = Math.min(area.scrollHeight + 2, 150) + 'px';
  }

  protected enter(event: Event): void {
    const key = event as KeyboardEvent;
    if (!key.shiftKey && !key.isComposing && matchMedia('(pointer:fine)').matches) {
      this.send(event);
    }
  }

  protected choose(picker: HTMLInputElement): void {
    const file = picker.files?.[0] ?? null;
    picker.value = '';
    if (file) {
      this.error.set(tooBig([file]) || '');
      this.file.set(this.error() ? null : file);
      this.writer().nativeElement.focus();
    }
  }

  protected async send(event: Event): Promise<void> {
    event.preventDefault();
    const content = this.text().trim();
    const file = this.file();
    if (this.busy()) {
      return;
    }
    this.error.set(content || file ? '' : 'Write a message or attach a file');
    if (this.error()) {
      return;
    }
    this.busy.set(true);
    const id = this.groupId();
    const send = async () => {
      const stored = file ? await this.api.upload(file) : null;
      await this.api.post(`/cohorts/${id}/messages`, { content: content || null, fileId: stored?.id ?? null, replyToId: this.reply()?.id ?? null });
    };
    if (await this.ui.run(send())) {
      this.text.set('');
      this.file.set(null);
      this.reply.set(null);
      this.marker.set({ group: id, read: Infinity });
      this.stick = true;
      this.writer().nativeElement.style.height = 'auto';
      this.writer().nativeElement.value = '';
      await this.poll(id);
      this.groups.reload();
    }
    this.busy.set(false);
    this.writer().nativeElement.focus();
  }

  protected async react(message: ChatMessage, emoji: number): Promise<void> {
    if (await this.ui.run(this.api.post(`/messages/${message.id}/reactions/${emoji}`))) {
      await this.poll(this.groupId());
    }
  }

  protected quote(message: ChatMessage): void {
    this.reply.set(message);
    this.writer().nativeElement.focus();
  }

  protected async remove(message: ChatMessage): Promise<void> {
    if (
      (await this.ui.ask('Delete this message?', 'It disappears for everyone in the group.', 'Delete', 'Keep it')) &&
      (await this.ui.run(this.api.delete('/messages/' + message.id)))
    ) {
      if (this.reply()?.id === message.id) {
        this.reply.set(null);
      }
      await this.poll(this.groupId());
    }
  }

  protected grown(): void {
    if (this.stick) {
      this.bottom();
    }
  }

  protected place(event: Event): void {
    const bubble = (event.target as HTMLElement).closest<HTMLElement>('.bw');
    const tools = bubble?.querySelector<HTMLElement>('.tl');
    if (!bubble || !tools || tools.contains(event.target as Node)) {
      return;
    }
    tools.style.cssText = '';
    const area = this.box().nativeElement.getBoundingClientRect();
    const own = bubble.getBoundingClientRect();
    if (own.top - tools.offsetHeight + 6 < area.top) {
      tools.style.bottom = 'auto';
      tools.style.top = (own.bottom + tools.offsetHeight - 4 < area.bottom ? own.height - 4 : Math.max(area.top - own.top + 4, 4)) + 'px';
    }
    const placed = tools.getBoundingClientRect();
    const shift = placed.right > area.right - 6 ? area.right - 6 - placed.right : placed.left < area.left + 6 ? area.left + 6 - placed.left : 0;
    if (shift) {
      tools.style.transform = `translateX(${shift}px)`;
    }
  }

  private bottom(): void {
    const element = this.box().nativeElement;
    element.scrollTop = element.scrollHeight;
  }

  private async poll(id: number): Promise<void> {
    try {
      const next = await this.api.get<Chat>(`/cohorts/${id}/messages`);
      const now = this.chat.data();
      if (id !== this.groupId() || JSON.stringify(next.messages) === JSON.stringify(now?.messages)) {
        return;
      }
      const element = this.box().nativeElement;
      this.stick = this.busy() || atBottom(element);
      this.chat.set(next);
      this.groups.reload();
    } catch {
      return;
    }
  }
}

const atBottom = (element: HTMLElement) => element.scrollHeight - element.scrollTop - element.clientHeight < 80;
const sameDay = (a: string | Date, b: string | Date) => new Date(a).toDateString() === new Date(b).toDateString();
const apart = (a: ChatMessage, b: ChatMessage) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime() > GAP;

function dayName(when: string): string {
  if (sameDay(when, new Date())) return 'Today';
  if (sameDay(when, new Date(Date.now() - 86_400_000))) return 'Yesterday';
  return new Date(when).toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' });
}
