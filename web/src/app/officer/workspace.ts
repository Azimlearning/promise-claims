import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { OfficerAction, officerActions, withHeld } from '../core/actions';
import { Claim, QueueItem } from '../core/api-types';
import { ClaimStore } from '../core/claim-store';
import { CoreApi } from '../core/core-api';
import { Loader } from '../core/loader';
import { Notices } from '../core/notices';
import { ActionForm, ActionInput, ActionSpec } from '../shared/action-form';
import { ClaimClocks } from '../shared/claim-clocks';
import { ClaimSummary } from '../shared/claim-summary';
import { ClaimTimeline } from '../shared/claim-timeline';
import { InfoItems } from '../shared/info-items';
import { LoadState } from '../shared/load-state';
import { PromiseGroupsView } from '../shared/promise-groups';
import { InfoRequestForm } from './info-request-form';

type FormAction = Exclude<OfficerAction, 'REQUEST_INFO'>;

const SPECS: Record<FormAction, ActionSpec> = {
  ACCEPT: { title: 'Accept this claim', fields: 'NONE', button: 'Accept', done: 'The claim is now yours.' },
  DECLINE: {
    title: 'Decline this claim', hint: 'It is then suggested to someone else, or goes back to the open list.', fields: 'REASON',
    button: 'Decline', done: 'You declined the claim.',
  },
  DOCUMENTS_COMPLETE: {
    title: 'Confirm the documents are complete', hint: 'Starts the time to assess the damage.', fields: 'NONE', button: 'Confirm',
    done: 'The documents are confirmed as complete.',
  },
  ASSESS: {
    title: 'Record the assessment', hint: 'Needed before an offer.', fields: 'AMOUNT', reasonLabel: 'Findings', button: 'Record assessment',
    done: 'The assessment was recorded.',
  },
  OFFER: {
    title: 'Make an offer', hint: 'Cannot exceed the reserve. Above your limit, a manager decides first.', fields: 'AMOUNT',
    button: 'Make offer', done: 'The offer was recorded.',
  },
  RESERVE: {
    title: 'Change the reserve', hint: 'Above your limit, the old reserve stays until a manager approves.', fields: 'AMOUNT',
    button: 'Change reserve', done: 'The reserve change was recorded.',
  },
  STATUS_UPDATE: {
    title: 'Send a status update', fields: 'REASON', reasonLabel: 'Update for the claimant', button: 'Send update', done: 'The update was sent.',
  },
  REJECT: {
    title: 'Reject the claim', fields: 'REASON', button: 'Reject', danger: true,
    confirm: 'Rejecting closes this claim for good.', done: 'The claim was rejected.',
  },
  PAY: {
    title: 'Record the payment', hint: 'Simulated. No money moves.', fields: 'NONE', button: 'Record payment',
    confirm: 'This records the accepted amount as paid and closes the claim.', done: 'The payment was recorded.',
  },
};

@Component({
  selector: 'app-workspace',
  imports: [RouterLink, ActionForm, ClaimClocks, ClaimSummary, ClaimTimeline, InfoItems, InfoRequestForm, LoadState, PromiseGroupsView],
  template: `
    <p><a routerLink="/queue">Back to the queue</a></p>
    <app-load-state [loader]="store" (retry)="store.reload()" />
    @if (store.value(); as c) {
      <app-claim-summary [claim]="c" />
      <section class="card">
        <h2>Actions</h2>
        <app-load-state [loader]="queue" (retry)="loadQueue()" />
        @if (reasons().length) {
          <p>Suggested to you because:</p>
          <ul>
            @for (reason of reasons(); track $index) {
              <li>{{ reason }}</li>
            }
          </ul>
        }
        @for (action of shown(); track action) {
          @if (action === 'REQUEST_INFO') {
            <app-info-request-form
              [claim]="c" [available]="can(action)" (done)="changed($event, 'The request was sent to the claimant.')" (reload)="reload(action)"
            />
          } @else {
            <app-action-form
              [spec]="specs[action]" [send]="senders[action]" [currency]="c.reserve?.currency ?? ''" [available]="can(action)"
              (done)="finished(action, $event)" (reload)="reload(action)"
            />
          }
        } @empty {
          @if (queue.value() && !queue.loading()) {
            <p>{{ kind() ? 'Nothing to do in this state.' : 'This claim is not in your queue, so you can only read it.' }}</p>
          }
        }
      </section>
      <app-promise-groups [promises]="c.promises" viewer="STAFF" />
      <app-info-items [items]="c.infoItems ?? []" />
      <app-claim-clocks [claim]="c" />
      <app-claim-timeline [claim]="c" />
    }
  `,
})
export class Workspace {
  readonly claimId = input.required<string>();

  protected readonly store = new ClaimStore(this.claimId);
  /** The claim does not say whose it is, but the queue does. */
  protected readonly queue = new Loader<QueueItem[]>();
  protected readonly specs = SPECS;

  private readonly item = computed(() => this.queue.value()?.find((i) => i.claimId === this.claimId()));
  protected readonly kind = computed(() => this.item()?.kind ?? null);
  protected readonly reasons = computed(() => (this.kind() === 'SUGGESTED' ? this.item()!.reasons : []));
  /** The action whose typed text must survive a reload, even if the new state no longer allows it. */
  private readonly held = signal<OfficerAction | null>(null);
  private readonly allowed = computed(() => {
    const claim = this.store.value();
    return claim ? officerActions(claim.status, this.kind()) : [];
  });
  protected readonly shown = computed(() => withHeld(this.allowed(), this.held()));

  private readonly api = inject(CoreApi);
  private readonly notices = inject(Notices);
  private readonly router = inject(Router);

  protected readonly senders: Record<FormAction, (value: ActionInput) => Observable<Claim>> = {
    ACCEPT: () => this.api.acceptAssignment(this.claimId(), this.version()),
    DECLINE: ({ reason }) => this.api.declineAssignment(this.claimId(), { ...this.version(), reason }),
    DOCUMENTS_COMPLETE: () => this.api.confirmDocumentsComplete(this.claimId(), this.version()),
    ASSESS: ({ amount, reason }) => this.api.recordAssessment(this.claimId(), { ...this.version(), amount, reason }),
    OFFER: ({ amount, reason }) => this.api.makeOffer(this.claimId(), { ...this.version(), amount, reason }),
    RESERVE: ({ amount, reason }) => this.api.changeReserve(this.claimId(), { ...this.version(), amount, reason }),
    STATUS_UPDATE: ({ reason }) => this.api.recordStatusUpdate(this.claimId(), { ...this.version(), reason }),
    REJECT: ({ reason }) => this.api.rejectClaim(this.claimId(), { ...this.version(), reason }),
    PAY: () => this.api.recordPayment(this.claimId(), this.version()),
  };

  constructor() {
    effect(() => {
      this.claimId();
      untracked(() => this.loadQueue());
    });
  }

  protected loadQueue(): void {
    this.queue.load(this.api.getQueue());
  }

  protected can(action: OfficerAction): boolean {
    return this.allowed().includes(action);
  }

  protected finished(action: FormAction, claim: Claim): void {
    const message = SPECS[action].done;
    if (action === 'DECLINE') {
      this.router.navigate(['/queue']).then(() => this.notices.say(message));
      return;
    }
    this.changed(claim, message);
    if (action === 'ACCEPT') {
      this.loadQueue();
    }
  }

  protected changed(claim: Claim, message: string): void {
    this.held.set(null);
    this.store.set(claim);
    this.notices.say(message);
  }

  protected reload(action: OfficerAction): void {
    this.held.set(action);
    this.store.reload();
    this.loadQueue();
  }

  private version(): { expectedVersion: number } {
    return { expectedVersion: this.store.value()!.version };
  }
}
