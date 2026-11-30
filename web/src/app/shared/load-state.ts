import { Component, input, output } from '@angular/core';
import { Loader } from '../core/loader';

/** "Loading" and "could not load" for one Loader. Shows nothing once the value is there. */
@Component({
  selector: 'app-load-state',
  template: `
    @if (loader().loading()) {
      <p role="status">Loading…</p>
    }
    @if (loader().problem(); as p) {
      <div class="problem" role="alert">
        <p><strong>{{ p.title }}</strong></p>
        @if (p.detail) {
          <p>{{ p.detail }}</p>
        }
        @if (p.correlationId) {
          <p class="muted">Reference: {{ p.correlationId }}</p>
        }
        <button type="button" [disabled]="loader().loading()" (click)="retry.emit()">Try again</button>
      </div>
    }
  `,
})
export class LoadState {
  readonly loader = input.required<Loader<unknown>>();
  readonly retry = output<void>();
}
