import { Component, input, output } from '@angular/core';
import { Problem } from '../core/api-types';

/** Shows what went wrong. A conflict (409) gets its own explanation and a reload button. */
@Component({
  selector: 'app-problem-box',
  template: `
    @if (problem(); as p) {
      <div class="problem" role="alert">
        @if (p.status === 409) {
          <p>
            <strong>This changed after you opened it, so nothing was saved.</strong>
            What you typed is kept. Load the latest version, check it, then send again.
          </p>
        } @else {
          <p><strong>{{ p.title }}</strong></p>
        }
        @if (p.detail) {
          <p>{{ p.detail }}</p>
        }
        @if (p.code || p.correlationId) {
          <p class="muted">
            @if (p.code) { Code: {{ p.code }}. }
            @if (p.correlationId) { Reference: {{ p.correlationId }} }
          </p>
        }
        @if (p.status === 409) {
          <button type="button" (click)="reload.emit()">Load the latest version</button>
        }
      </div>
    }
  `,
})
export class ProblemBox {
  readonly problem = input.required<Problem | null>();
  readonly reload = output<void>();
}
