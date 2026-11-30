import { Component, effect, inject, input, untracked } from '@angular/core';
import { Claim, TimelineEntry } from '../core/api-types';
import { CoreApi } from '../core/core-api';
import { Loader } from '../core/loader';
import { InstantPipe, LabelPipe } from '../core/pipes';
import { LoadState } from './load-state';

/** What happened so far. Read again whenever the claim has a new version. */
@Component({
  selector: 'app-claim-timeline',
  imports: [InstantPipe, LabelPipe, LoadState],
  template: `
    <section class="card">
      <h2>Timeline</h2>
      <app-load-state [loader]="entries" (retry)="load()" />
      @if (entries.value(); as list) {
        <ol class="plain">
          @for (e of list; track $index) {
            <li>
              <h3>{{ e.action | label: 'action' }}</h3>
              <p>{{ e.at | instant }}@if (e.actorName) {, {{ e.actorName }}}</p>
              @if (e.fromStatus !== e.toStatus) {
                <p>Now: {{ e.toStatus | label: 'status' }}</p>
              }
              @if (e.reason) {
                <p>Reason: {{ e.reason }}</p>
              }
            </li>
          } @empty {
            <li>Nothing has been recorded yet.</li>
          }
        </ol>
      }
    </section>
  `,
})
export class ClaimTimeline {
  readonly claim = input.required<Claim>();
  protected readonly entries = new Loader<TimelineEntry[]>();
  private readonly api = inject(CoreApi);

  constructor() {
    effect(() => {
      this.claim();
      untracked(() => this.load());
    });
  }

  protected load(): void {
    this.entries.load(this.api.getTimeline(this.claim().claimId));
  }
}
