import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { Approval, Claim } from '../core/api-types';
import { CoreApi } from '../core/core-api';
import { Loader } from '../core/loader';
import { Notices } from '../core/notices';
import { InstantPipe, MoneyPipe } from '../core/pipes';
import { ActionForm, ActionInput, ActionSpec } from '../shared/action-form';
import { LoadState } from '../shared/load-state';

const APPROVE: ActionSpec = {
  title: 'Approve', fields: 'NONE', button: 'Approve', confirm: 'Approve this amount?', done: 'Approved.',
};
const REFUSE: ActionSpec = { title: 'Refuse', fields: 'REASON', button: 'Refuse', done: 'Refused.' };

@Component({
  selector: 'app-approvals',
  imports: [RouterLink, InstantPipe, MoneyPipe, ActionForm, LoadState],
  template: `
    <h1>Approvals</h1>
    <app-load-state [loader]="approvals" (retry)="load()" />
    @if (approvals.value()) {
      @for (row of shown(); track row.approval.approvalId) {
        @let a = row.approval;
        <section class="card">
          <h2>{{ a.subject === 'RESERVE' ? 'Reserve' : 'Settlement' }} of {{ a.amount | money }}</h2>
          <dl>
            <dt>Claim</dt>
            <dd><a [routerLink]="['/market-claims', a.claimId]">{{ a.claimNumber }}</a></dd>
            <dt>Asked by</dt>
            <dd>{{ a.requestedBy }}, {{ a.requestedAt | instant }}</dd>
            <dt>Reason</dt>
            <dd>{{ a.reason }}</dd>
          </dl>
          <app-action-form [spec]="approve" [send]="row.approve" [available]="row.pending" (done)="decided(a, approve)" (reload)="reload(a)" />
          <app-action-form [spec]="refuse" [send]="row.refuse" [available]="row.pending" (done)="decided(a, refuse)" (reload)="reload(a)" />
        </section>
      } @empty {
        <p>Nothing is waiting for you.</p>
      }
    }
  `,
})
export class Approvals {
  protected readonly approvals = new Loader<Approval[]>();
  protected readonly approve = APPROVE;
  protected readonly refuse = REFUSE;
  /** An approval that stays on screen so that its typed text is not lost, even if someone else has decided it. */
  private readonly held = signal<Approval | null>(null);
  protected readonly shown = computed(() => {
    const pending = this.approvals.value() ?? [];
    const held = this.held();
    const rows = pending.map((approval) => this.row(approval, true));
    if (held && !pending.some((a) => a.approvalId === held.approvalId)) {
      rows.push(this.row(held, false));
    }
    return rows;
  });

  private readonly api = inject(CoreApi);
  private readonly notices = inject(Notices);

  constructor() {
    this.load();
  }

  protected load(): void {
    this.approvals.load(this.api.listApprovals());
  }

  protected decided(approval: Approval, spec: ActionSpec): void {
    this.held.set(null);
    this.approvals.set((this.approvals.value() ?? []).filter((a) => a.approvalId !== approval.approvalId));
    this.notices.say(`${spec.done} Claim ${approval.claimNumber}.`);
    this.load();
  }

  protected reload(approval: Approval): void {
    this.held.set(approval);
    this.load();
  }

  private row(approval: Approval, pending: boolean) {
    const decide = (approved: boolean, reason: string | null): Observable<Claim> =>
      this.api.decideApproval(approval.approvalId, { expectedVersion: approval.claimVersion, approved, reason });
    return {
      approval,
      pending,
      approve: () => decide(true, null),
      refuse: ({ reason }: ActionInput) => decide(false, reason),
    };
  }
}
