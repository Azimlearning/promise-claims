import { Component, input, output } from '@angular/core';
import { ClaimPage } from '../core/api-types';

@Component({
  selector: 'app-pager',
  template: `
    @let p = page();
    @if (p.total > p.size) {
      <nav class="buttons" aria-label="Pages">
        <button type="button" class="quiet" [disabled]="busy() || p.page === 0" (click)="go.emit(p.page - 1)">Previous</button>
        <span>Page {{ p.page + 1 }}, {{ p.total }} claims</span>
        <button type="button" class="quiet" [disabled]="busy() || (p.page + 1) * p.size >= p.total" (click)="go.emit(p.page + 1)">Next</button>
      </nav>
    }
  `,
})
export class Pager {
  readonly page = input.required<ClaimPage>();
  readonly busy = input.required<boolean>();
  readonly go = output<number>();
}
