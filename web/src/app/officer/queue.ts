import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { QueueItem, QueueKind } from '../core/api-types';
import { CoreApi } from '../core/core-api';
import { Loader } from '../core/loader';
import { InstantPipe, LabelPipe } from '../core/pipes';
import { LoadState } from '../shared/load-state';

const SECTIONS: { kind: QueueKind; title: string; empty: string }[] = [
  { kind: 'SUGGESTED', title: 'Suggested for you', empty: 'No suggestions at the moment.' },
  { kind: 'OPEN', title: 'Open', empty: 'No open claims that you can take.' },
  { kind: 'MINE', title: 'Mine', empty: 'You have no claims.' },
];

@Component({
  selector: 'app-queue',
  imports: [RouterLink, InstantPipe, LabelPipe, LoadState],
  template: `
    <h1>Queue</h1>
    <p><button type="button" class="quiet" data-tour="refresh" [disabled]="items.loading()" (click)="load()">Refresh</button></p>
    <app-load-state [loader]="items" (retry)="load()" />
    @if (items.value()) {
      @for (s of sections(); track s.kind) {
        <section class="card" [attr.data-tour]="'queue-' + s.kind">
          <h2>{{ s.title }} ({{ s.items.length }})</h2>
          <ul class="plain">
            @for (item of s.items; track item.claimId) {
              <li>
                <h3>
                  <a [routerLink]="['/queue', item.claimId]">{{ item.claimNumber }}</a>
                  <span class="tag">{{ item.status | label: 'status' }}</span>
                </h3>
                <p>{{ item.line | label: 'line' }}</p>
                @if (item.nextPromise; as p) {
                  <p>
                    Next: {{ p.type | label: 'promise' }}, due {{ p.dueAt | instant }}
                    @if (p.overdue) {
                      <span class="tag overdue">Overdue</span>
                    }
                  </p>
                }
                @if (item.reasons.length) {
                  <p class="muted">Why: {{ item.reasons.join('; ') }}</p>
                }
              </li>
            } @empty {
              <li>{{ s.empty }}</li>
            }
          </ul>
        </section>
      }
    }
  `,
})
export class Queue {
  protected readonly items = new Loader<QueueItem[]>();
  /** Split by kind. The order inside each part is the order the API gave. */
  protected readonly sections = computed(() =>
    SECTIONS.map((s) => ({ ...s, items: (this.items.value() ?? []).filter((i) => i.kind === s.kind) })));
  private readonly api = inject(CoreApi);

  constructor() {
    this.load();
  }

  protected load(): void {
    this.items.load(this.api.getQueue());
  }
}
