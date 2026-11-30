import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { ClaimPromise } from '../core/api-types';
import { InstantPipe, LabelPipe } from '../core/pipes';
import { groupPromises } from '../core/promises';

/** The same promise records for both sides; only the headings change. */
@Component({
  selector: 'app-promise-groups',
  imports: [InstantPipe, LabelPipe, NgTemplateOutlet],
  template: `
    <div class="columns">
      <section class="card">
        <h2>Waiting on us</h2>
        <ng-container [ngTemplateOutlet]="list" [ngTemplateOutletContext]="{ $implicit: groups().insurer }" />
        @if (groups().missed.length) {
          <div class="missed-list">
            <h3>Missed deadlines</h3>
            <p class="muted">These were not done by the date promised. They stay on record.</p>
            <ng-container [ngTemplateOutlet]="list" [ngTemplateOutletContext]="{ $implicit: groups().missed }" />
          </div>
        }
      </section>
      <section class="card">
        <h2>{{ viewer() === 'CLAIMANT' ? 'Waiting on you' : 'Waiting on the claimant' }}</h2>
        <ng-container [ngTemplateOutlet]="list" [ngTemplateOutletContext]="{ $implicit: groups().claimant }" />
      </section>
    </div>
    @if (groups().finished.length) {
      <section class="card">
        <h2>Finished</h2>
        <ng-container [ngTemplateOutlet]="list" [ngTemplateOutletContext]="{ $implicit: groups().finished }" />
      </section>
    }

    <ng-template #list let-promises>
      <ul class="plain">
        @for (p of asPromises(promises); track p.promiseId) {
          <li>
            <h3>{{ p.type | label: 'promise' }}</h3>
            <p>
              Due {{ p.dueAt | instant }}
              @if (p.outcome !== 'OPEN') {
                <span class="tag" [class.overdue]="p.outcome === 'MISSED'">{{ p.outcome | label: 'outcome' }}</span>
              } @else if (p.overdue) {
                <span class="tag overdue">Overdue</span>
              }
            </p>
            @if (p.closedAt) {
              <p>Closed {{ p.closedAt | instant }}</p>
            }
            <p class="muted">Rule: {{ p.ruleSource ?? p.ruleId }} (version {{ p.ruleVersion }})</p>
          </li>
        } @empty {
          <li>Nothing.</li>
        }
      </ul>
    </ng-template>
  `,
})
export class PromiseGroupsView {
  readonly promises = input.required<ClaimPromise[]>();
  readonly viewer = input.required<'CLAIMANT' | 'STAFF'>();
  protected readonly groups = computed(() => groupPromises(this.promises()));

  /** A template variable has no type of its own; this gives it one. */
  protected asPromises(value: ClaimPromise[]): ClaimPromise[] {
    return value;
  }
}
