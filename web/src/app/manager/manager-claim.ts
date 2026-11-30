import { Component, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { canReassign } from '../core/actions';
import { Claim } from '../core/api-types';
import { ClaimStore } from '../core/claim-store';
import { Notices } from '../core/notices';
import { ClaimClocks } from '../shared/claim-clocks';
import { ClaimSummary } from '../shared/claim-summary';
import { ClaimTimeline } from '../shared/claim-timeline';
import { InfoItems } from '../shared/info-items';
import { LoadState } from '../shared/load-state';
import { PromiseGroupsView } from '../shared/promise-groups';
import { ReassignForm } from './reassign-form';

@Component({
  selector: 'app-manager-claim',
  imports: [RouterLink, ClaimClocks, ClaimSummary, ClaimTimeline, InfoItems, LoadState, PromiseGroupsView, ReassignForm],
  template: `
    <p><a routerLink="/market-claims">Back to claims</a></p>
    <app-load-state [loader]="store" (retry)="store.reload()" />
    @if (store.value(); as c) {
      <app-claim-summary [claim]="c" />
      @if (allowed() || held()) {
        <app-reassign-form [claim]="c" [available]="allowed()" (done)="changed($event)" (reload)="reload()" />
      }
      <app-promise-groups [promises]="c.promises" viewer="STAFF" />
      <app-info-items [items]="c.infoItems ?? []" />
      <app-claim-clocks [claim]="c" />
      <app-claim-timeline [claim]="c" />
    }
  `,
})
export class ManagerClaim {
  readonly claimId = input.required<string>();

  protected readonly store = new ClaimStore(this.claimId);
  protected readonly allowed = computed(() => {
    const claim = this.store.value();
    return claim !== null && canReassign(claim.status);
  });
  /** Keeps the form, and the text in it, on screen after a reload. */
  protected readonly held = signal(false);
  private readonly notices = inject(Notices);

  protected changed(claim: Claim): void {
    this.held.set(false);
    this.store.set(claim);
    this.notices.say('The claim was reassigned.');
  }

  protected reload(): void {
    this.held.set(true);
    this.store.reload();
  }
}
