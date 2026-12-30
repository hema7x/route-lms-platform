import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Api, load } from '../core/api';
import { Checkout, Payment } from '../core/models';
import { Session } from '../core/session';
import { Form, Ui, tooBig } from '../core/ui';
import { UI } from '../shared/ui';

const IMAGES = ['image/png', 'image/jpeg', 'image/webp'];

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (checkout.data(); as c) {
        <p><a [routerLink]="'/courses/' + c.courseId">{{ c.courseTitle }}</a></p>
        <app-head title="Pay for this course" text="Transfer the price, then send a picture of the receipt. The administration checks it and adds you to the group." />
        <div class="two">
          <div class="c" style="gap: 24px">
            @if (c.payment; as p) {
              <div class="box">
                <div class="r sp">
                  <h2>Your payment</h2>
                  <span [chip]="p.status"></span>
                </div>
                @switch (p.status) {
                  @case ('PENDING') {
                    <p>We received your receipt {{ p.createdAt | ago }}. You will get a notification after the administration checks it.</p>
                  }
                  @case ('APPROVED') {
                    <p>Your payment is approved.</p>
                    <div><a class="b" [routerLink]="'/groups/' + p.cohortId">Go to your group</a></div>
                  }
                  @case ('REJECTED') {
                    <p dir="auto"><strong>Reason:</strong> {{ p.reason }}</p>
                  }
                }
                <app-file-row [file]="p.receipt" />
              </div>
            }
            @if (c.blocked; as why) {
              <p class="al" role="alert">{{ why }}. Do not transfer any money now.</p>
            } @else if (!c.payment || c.payment.status === 'REJECTED') {
              <div class="box">
                <h2>1. Transfer {{ c.amount | price }}</h2>
                <p dir="auto" style="white-space: pre-line; overflow-wrap: anywhere; font-size: 18px">{{ c.instructions }}</p>
              </div>
              <form class="box" novalidate (submit)="send($event)">
                <h2>2. Send the receipt</h2>
                <app-file [f]="f" k="files" label="Picture of the transfer" accept="image/png,image/jpeg,image/webp" hint="JPG, PNG or WebP, up to 20 MB. The amount and date must be clear." />
                @if (preview(); as url) {
                  <img [src]="url" alt="The receipt you chose" style="max-width: 100%; max-height: 360px; border-radius: 8px; justify-self: start" />
                }
                <div><button class="b" [disabled]="f.busy()">{{ f.busy() ? 'Sending' : 'Send receipt' }}</button></div>
              </form>
            }
          </div>
          <div class="box">
            <h2>{{ c.courseTitle }}</h2>
            <p style="font-size: 26px"><strong>{{ c.amount | price }}</strong></p>
            <p class="m">
              <span dir="auto">{{ c.cohortName }}</span><br />
              @if (c.meets) {
                {{ c.meets }}<br />
              }
              Starts {{ c.startDate | day }}
            </p>
            <p class="sm">Already transferred and something is wrong? <a routerLink="/reports">Send a report</a> to the administration.</p>
          </div>
        </div>
      } @else {
        <app-state [of]="checkout" />
      }
    </div>
  `,
})
export class CheckoutPage {
  readonly id = input.required<string>();
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  protected readonly checkout = load<Checkout>(() => `/cohorts/${this.id()}/checkout`);
  protected readonly f = new Form({ files: [] as File[] });
  protected readonly preview = signal('');

  constructor() {
    effect((onCleanup) => {
      const file = this.f.value().files[0];
      const url = file && IMAGES.includes(file.type) ? URL.createObjectURL(file) : '';
      this.preview.set(url);
      onCleanup(() => URL.revokeObjectURL(url));
    });
  }

  protected send(event: Event): void {
    this.f.submit(
      event,
      (v) => ({
        files: !v.files.length
          ? 'Choose the picture of your transfer'
          : !IMAGES.includes(v.files[0].type)
            ? 'Choose a JPG, PNG or WebP image'
            : tooBig(v.files),
      }),
      async (v) => {
        const file = await this.api.upload(v.files[0]);
        await this.api.post(`/cohorts/${this.id()}/payments`, { fileId: file.id });
        this.f.reset();
        this.checkout.reload();
        this.ui.say('Receipt sent. The administration will check it.');
      },
    );
  }
}

@Component({
  imports: [UI],
  host: { class: 'ct' },
  template: `
    <div class="in pg">
      @if (payments.data(); as list) {
        <app-head title="Payments" [text]="waiting().length ? (waiting().length | plural: 'receipt') + ' to check.' : 'No receipts to check.'" />
        <div class="two">
          <div class="c" style="gap: 24px">
            @for (p of waiting(); track p.id) {
              <article class="box">
                <div class="r">
                  <span [avatar]="p.student" [size]="48"></span>
                  <div class="g">
                    <h2 style="font-size: 20px">{{ p.student.name }}</h2>
                    <span class="m sm" style="overflow-wrap: anywhere">{{ p.email }}{{ p.phone ? ', ' + p.phone : '' }}</span>
                  </div>
                  <strong style="font-size: 24px">{{ p.amount | price }}</strong>
                </div>
                <p>{{ p.courseTitle }}, <span dir="auto">{{ p.cohortName }}</span><span class="m">, sent {{ p.createdAt | ago }}</span></p>
                <a [href]="p.receipt.url" target="_blank" rel="noopener" style="justify-self: start">
                  <img [src]="p.receipt.url" [alt]="'Receipt from ' + p.student.name + ', opens full size'" style="max-width: 100%; max-height: 420px; border-radius: 8px" />
                </a>
                @if (rejecting() === p.id) {
                  <form class="c" novalidate (submit)="reject($event, p)">
                    <app-field [f]="f" k="reason" label="Why is it not accepted?" [rows]="2" [max]="300" hint="The student sees this and can send the receipt again." />
                    <div class="r">
                      <button class="b d" [disabled]="f.busy()">Reject payment</button>
                      <button class="b s" type="button" (click)="rejecting.set(0)">Cancel</button>
                    </div>
                  </form>
                } @else {
                  <div class="r">
                    <button class="b" type="button" [disabled]="busy()" (click)="approve(p)">Approve and enroll</button>
                    <button class="b d" type="button" [disabled]="busy()" (click)="f.reset(); rejecting.set(p.id)">Reject</button>
                  </div>
                }
              </article>
            } @empty {
              <app-empty title="Nothing to check" text="When a student sends a transfer receipt, it appears here." />
            }
            @if (reviewed().length) {
              <h2>Checked</h2>
              <ul class="panel todo">
                @for (p of reviewed(); track p.id) {
                  <li>
                    <div class="g">
                      <strong>{{ p.student.name }}</strong>, {{ p.amount | price }}<br />
                      <span class="m sm">{{ p.courseTitle }}, by {{ p.reviewedBy }}, {{ p.reviewedAt! | ago }}</span>
                      @if (p.reason) {
                        <p class="sm" dir="auto">{{ p.reason }}</p>
                      }
                    </div>
                    <span [chip]="p.status"></span>
                    <a class="b s" [href]="p.receipt.url" target="_blank" rel="noopener">Receipt</a>
                  </li>
                }
              </ul>
            }
          </div>
          <form class="box" novalidate (submit)="save($event)">
            <h2>Transfer details</h2>
            @if (settings.data() && !settings.data()!.instructions) {
              <p class="al y">Students cannot pay until you add this.</p>
            }
            <app-field [f]="s" k="instructions" label="Where should students transfer?" [rows]="6" [max]="1000" hint="Write the wallet, InstaPay or bank details, and the account name. Only students who are paying see this." />
            <div><button class="b" [disabled]="s.busy() || !settings.data()">Save details</button></div>
          </form>
        </div>
      } @else {
        <app-state [of]="payments" />
      }
    </div>
  `,
})
export class PaymentsPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly session = inject(Session);
  protected readonly payments = load<Payment[]>(() => '/payments');
  protected readonly settings = load<{ instructions: string | null }>(() => '/admin/payment-settings');
  protected readonly waiting = computed(() => (this.payments.data() ?? []).filter((payment) => payment.status === 'PENDING'));
  protected readonly reviewed = computed(() => (this.payments.data() ?? []).filter((payment) => payment.status !== 'PENDING'));
  protected readonly rejecting = signal(0);
  protected readonly busy = signal(false);
  protected readonly f = new Form({ reason: '' });
  protected readonly s = new Form({ instructions: '' });

  constructor() {
    effect(() => {
      const saved = this.settings.data();
      if (saved) {
        this.s.reset({ instructions: saved.instructions ?? '' });
      }
    });
  }

  protected async approve(payment: Payment): Promise<void> {
    const sure = await this.ui.ask(
      'Approve this payment?',
      `${payment.student.name} joins ${payment.courseTitle} right away. Check that the money arrived first.`,
      'Approve',
      'Not yet',
    );
    if (!sure) {
      return;
    }
    this.busy.set(true);
    await this.ui.run(this.api.post(`/payments/${payment.id}/approve`), `${payment.student.name} is in the group.`);
    this.busy.set(false);
    this.refresh();
  }

  protected reject(event: Event, payment: Payment): void {
    this.f.submit(
      event,
      (v) => ({ reason: !v.reason.trim() && 'Write the reason for the student' }),
      async (v) => {
        await this.api.post(`/payments/${payment.id}/reject`, v);
        this.rejecting.set(0);
        this.refresh();
        this.ui.say('Payment rejected. The student was told why.');
      },
    );
  }

  protected save(event: Event): void {
    this.s.submit(
      event,
      (v) => ({ instructions: !v.instructions.trim() && 'Write where students should transfer' }),
      async (v) => {
        this.settings.set(await this.api.put<{ instructions: string }>('/admin/payment-settings', v));
        this.ui.say('Transfer details saved.');
      },
    );
  }

  private refresh(): void {
    this.payments.reload();
    this.session.reloadBadges();
  }
}
