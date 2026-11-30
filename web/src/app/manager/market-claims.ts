import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { ClaimPage, ClaimStatus } from '../core/api-types';
import { CoreApi } from '../core/core-api';
import { STATUS_LABELS } from '../core/labels';
import { Loader } from '../core/loader';
import { LabelPipe } from '../core/pipes';
import { LoadState } from '../shared/load-state';
import { Pager } from '../shared/pager';

@Component({
  selector: 'app-market-claims',
  imports: [ReactiveFormsModule, RouterLink, LabelPipe, LoadState, Pager],
  template: `
    <h1>Claims in your market</h1>
    <div class="field">
      <label for="status">Status</label>
      <select id="status" [formControl]="status">
        <option value="">All</option>
        @for (s of statuses; track s) {
          <option [value]="s">{{ s | label: 'status' }}</option>
        }
      </select>
    </div>
    <app-load-state [loader]="page" (retry)="load(wanted)" />
    @if (page.value(); as p) {
      <div class="card">
        <ul class="plain">
          @for (c of p.items; track c.claimId) {
            <li>
              <h3><a [routerLink]="['/market-claims', c.claimId]">{{ c.claimNumber }}</a> <span class="tag">{{ c.status | label: 'status' }}</span></h3>
              <p>{{ c.line | label: 'line' }}, {{ c.officerName ?? 'not assigned yet' }}</p>
            </li>
          } @empty {
            <li>No claims to show.</li>
          }
        </ul>
      </div>
      <app-pager [page]="p" [busy]="page.loading()" (go)="load($event)" />
    }
  `,
})
export class MarketClaims {
  protected readonly page = new Loader<ClaimPage>();
  protected readonly statuses = Object.keys(STATUS_LABELS) as ClaimStatus[];
  protected readonly status = new FormControl<ClaimStatus | ''>('', { nonNullable: true });
  protected wanted = 0;
  private readonly api = inject(CoreApi);

  constructor() {
    this.load(0);
    this.status.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.load(0));
  }

  protected load(page: number): void {
    this.wanted = page;
    this.page.load(this.api.listClaims(page, this.status.value || undefined));
  }
}
