import { Component, input } from '@angular/core';
import { InfoItem } from '../core/api-types';

/** The checklist as staff see it. */
@Component({
  selector: 'app-info-items',
  template: `
    @if (items().length) {
      <section class="card">
        <h2>Requested information</h2>
        <ul class="plain">
          @for (item of items(); track item.itemId) {
            <li>
              <h3>{{ item.label }} <span class="tag">{{ item.answer ? 'Answered' : 'Not answered' }}</span></h3>
              <p class="muted">Why needed: {{ item.whyNeeded }}</p>
              @if (item.answer) {
                <p>{{ item.answer }}</p>
              }
            </li>
          }
        </ul>
      </section>
    }
  `,
})
export class InfoItems {
  readonly items = input.required<InfoItem[]>();
}
