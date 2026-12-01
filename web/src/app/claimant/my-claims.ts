import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ClaimPage } from '../core/api-types';
import { CoreApi } from '../core/core-api';
import { Loader } from '../core/loader';
import { DayPipe, LabelPipe } from '../core/pipes';
import { LoadState } from '../shared/load-state';
import { Pager } from '../shared/pager';

@Component({
  selector: 'app-my-claims',
  imports: [RouterLink, DayPipe, LabelPipe, LoadState, Pager],
  template: `
    <h1>My claims</h1>
    <p><a routerLink="/claims/new" data-tour="report">Report a claim</a></p>
    <app-load-state [loader]="page" (retry)="load(wanted)" />
    @if (page.value(); as p) {
      <div class="card">
        <ul class="plain">
          @for (c of p.items; track c.claimId) {
            <li>
              <h3><a [routerLink]="['/claims', c.claimId]">{{ c.claimNumber }}</a> <span class="tag">{{ c.status | label: 'status' }}</span></h3>
              <p>{{ c.line | label: 'line' }}, incident on {{ c.incidentDate | day }}, {{ c.location }}</p>
            </li>
          } @empty {
            <li>You have not reported a claim yet.</li>
          }
        </ul>
      </div>
      <app-pager [page]="p" [busy]="page.loading()" (go)="load($event)" />
    }
  `,
})
export class MyClaims {
  protected readonly page = new Loader<ClaimPage>();
  protected wanted = 0;
  private readonly api = inject(CoreApi);

  constructor() {
    this.load(0);
  }

  protected load(page: number): void {
    this.wanted = page;
    this.page.load(this.api.listClaims(page));
  }
}
