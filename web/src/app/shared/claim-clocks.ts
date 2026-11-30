import { Component, computed, inject, input } from '@angular/core';
import { isClosed } from '../core/actions';
import { Claim } from '../core/api-types';
import { CLOCK, wholeDaysBetween } from '../core/clock';
import { InstantPipe } from '../core/pipes';

/** Both clocks side by side, so a restart cannot hide how long the claim has really taken. */
@Component({
  selector: 'app-claim-clocks',
  imports: [InstantPipe],
  template: `
    @let c = claim().clocks;
    <section class="card">
      <h2>Time so far</h2>
      <dl>
        <dt>Since it was reported</dt>
        <dd>
          @if (open()) { <strong>{{ days(c.notifiedAt) }}</strong>, }
          from {{ c.notifiedAt | instant }}. This clock never restarts.
        </dd>
        <dt>In the current stage</dt>
        <dd>
          @if (open()) { <strong>{{ days(c.stageStartedAt) }}</strong>, }
          from {{ c.stageStartedAt | instant }}.
        </dd>
        <dt>Stage clock restarts</dt>
        <dd>
          {{ restarts() }}
          @if (c.lastRestartReason) { Latest reason: {{ c.lastRestartReason }} }
        </dd>
      </dl>
    </section>
  `,
})
export class ClaimClocks {
  readonly claim = input.required<Claim>();
  private readonly clock = inject(CLOCK);

  protected readonly open = computed(() => !isClosed(this.claim().status));
  protected readonly restarts = computed(() => {
    const count = this.claim().clocks.stageRestarts;
    return count === 0 ? 'Never restarted.' : count === 1 ? 'Restarted once.' : `Restarted ${count} times.`;
  });

  protected days(from: string): string {
    const count = wholeDaysBetween(from, this.clock());
    return count === 1 ? '1 day' : `${count} days`;
  }
}
