import { Component, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { ClaimantAction, claimantActions, withHeld } from '../core/actions';
import { Claim } from '../core/api-types';
import { ClaimStore } from '../core/claim-store';
import { CoreApi } from '../core/core-api';
import { Notices } from '../core/notices';
import { MoneyPipe } from '../core/pipes';
import { ActionForm, ActionInput, ActionSpec } from '../shared/action-form';
import { ClaimClocks } from '../shared/claim-clocks';
import { ClaimSummary } from '../shared/claim-summary';
import { ClaimTimeline } from '../shared/claim-timeline';
import { LoadState } from '../shared/load-state';
import { PromiseGroupsView } from '../shared/promise-groups';
import { AnswerForm } from './answer-form';

type FormAction = Exclude<ClaimantAction, 'ANSWER'>;

const SPECS: Record<FormAction, ActionSpec> = {
  ACCEPT_OFFER: {
    title: 'Accept the offer', fields: 'NONE', button: 'Accept',
    confirm: 'Accepting settles this claim at the offered amount. You cannot change it afterwards.',
    done: 'You accepted the offer.',
  },
  DECLINE_OFFER: {
    title: 'Decline the offer', hint: 'The claim goes back to the officer.', fields: 'REASON', reasonLabel: 'Why do you decline?',
    button: 'Decline', done: 'You declined the offer.',
  },
  WITHDRAW: {
    title: 'Withdraw this claim', fields: 'REASON', reasonLabel: 'Why do you withdraw?', button: 'Withdraw', danger: true,
    confirm: 'Withdrawing closes this claim for good. You cannot undo it.', done: 'The claim was withdrawn.',
  },
};

@Component({
  selector: 'app-claim-page',
  imports: [RouterLink, MoneyPipe, ActionForm, AnswerForm, ClaimClocks, ClaimSummary, ClaimTimeline, LoadState, PromiseGroupsView],
  template: `
    <p><a routerLink="/claims">Back to my claims</a></p>
    <app-load-state [loader]="store" (retry)="store.reload()" />
    @if (store.value(); as c) {
      <app-claim-summary [claim]="c" />
      @if (c.status === 'OFFERED' && c.offer) {
        <p class="note">We offer {{ c.offer | money }}. You can accept or decline it below.</p>
      }
      <app-promise-groups [promises]="c.promises" viewer="CLAIMANT" />
      @if (c.infoItems?.length) {
        <app-answer-form [claim]="c" [available]="can('ANSWER')" (done)="changed($event, 'Your answers were sent.')" (reload)="store.reload()" />
      }
      @if (shown().length) {
        <section class="card">
          <h2>What you can do</h2>
          @for (action of shown(); track action) {
            <app-action-form
              [spec]="specs[action]" [send]="senders[action]" [available]="can(action)"
              (done)="changed($event, specs[action].done)" (reload)="reload(action)"
            />
          }
        </section>
      }
      <app-claim-clocks [claim]="c" />
      <app-claim-timeline [claim]="c" />
    }
  `,
})
export class ClaimPageComponent {
  readonly claimId = input.required<string>();

  protected readonly store = new ClaimStore(this.claimId);
  protected readonly specs = SPECS;
  /** The action whose typed text must survive a reload, even if the new state no longer allows it. */
  private readonly held = signal<FormAction | null>(null);
  private readonly allowed = computed(() => {
    const claim = this.store.value();
    return claim ? claimantActions(claim.status) : [];
  });
  protected readonly shown = computed(() =>
    withHeld(this.allowed().filter((a) => a !== 'ANSWER'), this.held()));

  private readonly api = inject(CoreApi);
  private readonly notices = inject(Notices);

  protected readonly senders: Record<FormAction, (value: ActionInput) => Observable<Claim>> = {
    ACCEPT_OFFER: () => this.api.decideOffer(this.claimId(), { ...this.version(), accepted: true, reason: null }),
    DECLINE_OFFER: ({ reason }) => this.api.decideOffer(this.claimId(), { ...this.version(), accepted: false, reason }),
    WITHDRAW: ({ reason }) => this.api.withdrawClaim(this.claimId(), { ...this.version(), reason }),
  };

  protected can(action: ClaimantAction): boolean {
    return this.allowed().includes(action);
  }

  protected changed(claim: Claim, message: string): void {
    this.held.set(null);
    this.store.set(claim);
    this.notices.say(message);
  }

  protected reload(action: FormAction): void {
    this.held.set(action);
    this.store.reload();
  }

  private version(): { expectedVersion: number } {
    return { expectedVersion: this.store.value()!.version };
  }
}
