import { Component, inject } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ExposureRow, Report, RiskRow, WorkloadRow } from '../core/api-types';
import { showError } from '../core/forms';
import { InsightsApi } from '../core/insights-api';
import { Loader } from '../core/loader';
import { AmountPipe, InstantPipe, LabelPipe } from '../core/pipes';
import { ReportState } from './report-state';

@Component({
  selector: 'app-figures',
  imports: [ReactiveFormsModule, RouterLink, AmountPipe, InstantPipe, LabelPipe, ReportState],
  template: `
    <h1>Figures</h1>

    <section class="card">
      <h2>Exposure</h2>
      <app-report-state [loader]="exposure" (retry)="loadExposure()" />
      @if (exposure.value(); as report) {
        <div class="scroll" tabindex="0" role="region" aria-label="Exposure table">
          <table>
            <caption>Outstanding liability, one row per line and currency. Currencies are never added together.</caption>
            <thead>
              <tr>
                <th scope="col">Line</th><th scope="col">Currency</th>
                <th scope="col" class="number">Open claims</th><th scope="col" class="number">Exposure</th>
              </tr>
            </thead>
            <tbody>
              @for (row of report.rows; track row.market + row.line + row.currency) {
                <tr>
                  <th scope="row">{{ row.line | label: 'line' }} ({{ row.market }})</th>
                  <td>{{ row.currency }}</td>
                  <td class="number">{{ row.openClaims }}</td>
                  <td class="number">{{ row.exposure | amount }}</td>
                </tr>
              } @empty {
                <tr><td colspan="4">No open claims.</td></tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>

    <section class="card">
      <h2>Workload</h2>
      <app-report-state [loader]="workload" (retry)="loadWorkload()" />
      @if (workload.value(); as report) {
        <div class="scroll" tabindex="0" role="region" aria-label="Workload table">
          <table>
            <caption>Open work for each officer. Missed promises counts our deadlines that passed unkept, on open or closed claims.</caption>
            <thead>
              <tr>
                <th scope="col">Officer id</th><th scope="col" class="number">Open claims</th>
                <th scope="col" class="number">Overdue promises</th><th scope="col" class="number">Missed promises</th>
                <th scope="col" class="number">Stage restarts</th>
              </tr>
            </thead>
            <tbody>
              @for (row of report.rows; track row.officerId) {
                <tr>
                  <th scope="row">{{ row.officerId ?? 'Not assigned' }}</th>
                  <td class="number">{{ row.openClaims }}</td>
                  <td class="number">{{ row.overduePromises }}</td>
                  <td class="number">{{ row.missedPromises }}</td>
                  <td class="number">{{ row.stageRestarts }}</td>
                </tr>
              } @empty {
                <tr><td colspan="5">No open work.</td></tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>

    <section class="card">
      <h2>Promises at risk</h2>
      <form [formGroup]="riskForm" (ngSubmit)="loadRisk()" novalidate>
        <div class="field">
          <label for="days">Overdue, or due within this many days</label>
          <div class="buttons">
            <input
              id="days" type="text" inputmode="numeric" formControlName="days" style="width: 6rem"
              [attr.aria-invalid]="showError(days)" [attr.aria-describedby]="showError(days) ? 'days-error' : null"
            />
            <button type="submit" [disabled]="risk.loading()">Show</button>
          </div>
          @if (showError(days)) {
            <p class="field-error" id="days-error">Enter a whole number from 0 to 60.</p>
          }
        </div>
      </form>
      <app-report-state [loader]="risk" (retry)="loadRisk()" />
      @if (risk.value(); as report) {
        <ul class="plain">
          @for (row of report.rows; track row.claimId + row.type) {
            <li>
              <h3><a [routerLink]="['/market-claims', row.claimId]">{{ row.claimNumber }}</a></h3>
              <p>
                {{ row.type | label: 'promise' }}, due {{ row.dueAt | instant }}
                @if (row.overdue) {
                  <span class="tag overdue">Overdue</span>
                }
              </p>
              <p class="muted">Officer id: {{ row.officerId ?? 'not assigned' }}</p>
            </li>
          } @empty {
            <li>No promises at risk.</li>
          }
        </ul>
      }
    </section>
  `,
})
export class Figures {
  protected readonly exposure = new Loader<Report<ExposureRow>>();
  protected readonly workload = new Loader<Report<WorkloadRow>>();
  protected readonly risk = new Loader<Report<RiskRow>>();
  protected readonly showError = showError;
  protected readonly days = new FormControl('3', {
    nonNullable: true, validators: [Validators.required, Validators.pattern(/^([0-9]|[1-5][0-9]|60)$/)],
  });
  protected readonly riskForm = new FormGroup({ days: this.days });
  private readonly api = inject(InsightsApi);

  constructor() {
    this.loadExposure();
    this.loadWorkload();
    this.loadRisk();
  }

  protected loadExposure(): void {
    this.exposure.load(this.api.getExposure());
  }

  protected loadWorkload(): void {
    this.workload.load(this.api.getWorkload());
  }

  protected loadRisk(): void {
    this.days.markAsTouched();
    if (this.days.valid) {
      this.risk.load(this.api.getPromisesAtRisk(Number(this.days.value)));
    }
  }
}
