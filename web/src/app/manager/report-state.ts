import { Component, computed, input, output } from '@angular/core';
import { Report } from '../core/api-types';
import { Loader } from '../core/loader';
import { InstantPipe } from '../core/pipes';
import { isUnavailable } from '../core/problem';
import { LoadState } from '../shared/load-state';

/** How fresh a report is, or why there is none. Each report fails on its own. */
@Component({
  selector: 'app-report-state',
  imports: [InstantPipe, LoadState],
  template: `
    @if (unavailable()) {
      <div class="problem" role="alert">
        <p><strong>Figures are unavailable right now.</strong> Claims, approvals and reassignment still work.</p>
        <button type="button" (click)="retry.emit()">Try again</button>
      </div>
    } @else {
      <app-load-state [loader]="loader()" (retry)="retry.emit()" />
    }
    @if (loader().value(); as report) {
      <p class="muted">
        @if (report.asOf) { As of {{ report.asOf | instant }} } @else { No events received yet }
      </p>
    }
  `,
})
export class ReportState {
  readonly loader = input.required<Loader<Report<unknown>>>();
  readonly retry = output<void>();

  protected readonly unavailable = computed(() => {
    const problem = this.loader().problem();
    return problem !== null && isUnavailable(problem);
  });
}
