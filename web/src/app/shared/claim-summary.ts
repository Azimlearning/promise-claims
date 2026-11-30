import { Component, input } from '@angular/core';
import { Claim } from '../core/api-types';
import { DayPipe, InstantPipe, LabelPipe, MoneyPipe } from '../core/pipes';

@Component({
  selector: 'app-claim-summary',
  imports: [DayPipe, InstantPipe, LabelPipe, MoneyPipe],
  template: `
    @let c = claim();
    <h1>Claim {{ c.claimNumber }} <span class="tag">{{ c.status | label: 'status' }}</span></h1>
    <section class="card" aria-label="Claim details">
      <dl>
        <dt>Type</dt>
        <dd>{{ c.line | label: 'line' }} ({{ c.market }})</dd>
        <dt>Handled by</dt>
        <dd>{{ c.officerName ?? 'Not assigned yet' }}</dd>
        <dt>Incident date</dt>
        <dd>{{ c.incidentDate | day }}</dd>
        <dt>Location</dt>
        <dd>{{ c.location }}</dd>
        <dt>What happened</dt>
        <dd>{{ c.description }}</dd>
        <dt>Reported</dt>
        <dd>{{ c.reportedAt | instant }}</dd>
        @if (c.reserve) {
          <dt>Reserve</dt>
          <dd>{{ c.reserve | money }}</dd>
        }
        @if (c.offer) {
          <dt>Offer</dt>
          <dd>{{ c.offer | money }}</dd>
        }
      </dl>
    </section>
  `,
})
export class ClaimSummary {
  readonly claim = input.required<Claim>();
}
