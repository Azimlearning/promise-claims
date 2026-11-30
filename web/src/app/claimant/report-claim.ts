import { Component, computed, ElementRef, inject } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Policy } from '../core/api-types';
import { Command } from '../core/command';
import { CoreApi } from '../core/core-api';
import { readyToSend, showError, textLength } from '../core/forms';
import { Loader } from '../core/loader';
import { Notices } from '../core/notices';
import { DayPipe, LabelPipe } from '../core/pipes';
import { LoadState } from '../shared/load-state';
import { ProblemBox } from '../shared/problem-box';

@Component({
  selector: 'app-report-claim',
  imports: [ReactiveFormsModule, RouterLink, DayPipe, LabelPipe, LoadState, ProblemBox],
  template: `
    <h1>Report a claim</h1>
    <app-load-state [loader]="policies" (retry)="loadPolicies()" />
    @if (policies.value()?.length === 0) {
      <p>You have no policies to claim on.</p>
    }
    @if (policies.value()?.length) {
      <form class="card" [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div class="field">
          <label for="policy">Policy</label>
          <select
            id="policy" formControlName="policyId"
            [attr.aria-invalid]="showError(form.controls.policyId)" [attr.aria-describedby]="showError(form.controls.policyId) ? 'policy-error' : null"
          >
            <option value="">Choose a policy</option>
            @for (p of policies.value(); track p.policyId) {
              <option [value]="p.policyId">
                {{ p.policyNumber }}, {{ p.line | label: 'line' }}, covered {{ p.coverFrom | day }} to {{ p.coverTo | day }}
              </option>
            }
          </select>
          @if (showError(form.controls.policyId)) {
            <p class="field-error" id="policy-error">Choose the policy this claim is about.</p>
          }
        </div>
        <div class="field">
          <label for="incidentDate">Incident date</label>
          <input
            id="incidentDate" type="date" formControlName="incidentDate"
            [attr.aria-invalid]="showError(form.controls.incidentDate)"
            [attr.aria-describedby]="showError(form.controls.incidentDate) ? 'incidentDate-error' : null"
          />
          @if (showError(form.controls.incidentDate)) {
            <p class="field-error" id="incidentDate-error">Enter the date it happened.</p>
          }
        </div>
        <div class="field">
          <label for="location">Where it happened</label>
          <input
            id="location" type="text" maxlength="200" formControlName="location"
            [attr.aria-invalid]="showError(form.controls.location)" [attr.aria-describedby]="showError(form.controls.location) ? 'location-error' : null"
          />
          @if (showError(form.controls.location)) {
            <p class="field-error" id="location-error">Write between 2 and 200 characters.</p>
          }
        </div>
        <div class="field">
          <label for="description">What happened</label>
          <textarea
            id="description" maxlength="4000" formControlName="description"
            [attr.aria-invalid]="showError(form.controls.description)"
            [attr.aria-describedby]="showError(form.controls.description) ? 'description-error' : null"
          ></textarea>
          @if (showError(form.controls.description)) {
            <p class="field-error" id="description-error">Write between 10 and 4000 characters.</p>
          }
        </div>

        @if (keyReused()) {
          <div class="problem" role="alert">
            <p><strong>An earlier version of this report was already received.</strong></p>
            <p>Your first try arrived even though no answer came back. See <a routerLink="/claims">My claims</a>. Nothing new was saved.</p>
            <p>Only if this is a different incident:</p>
            <button type="button" class="quiet" (click)="startSeparateReport()">Report this as a separate claim</button>
          </div>
        } @else {
          <app-problem-box [problem]="command.problem()" />
        }
        <button type="submit" [disabled]="command.running()">Report claim</button>
        @if (command.running()) {
          <span role="status">Sending…</span>
        }
      </form>
    }
  `,
})
export class ReportClaimPage {
  protected readonly policies = new Loader<Policy[]>();
  protected readonly command = new Command();
  protected readonly keyReused = computed(() => this.command.problem()?.code === 'IDEMPOTENCY_KEY_REUSED');
  protected readonly showError = showError;
  protected readonly form = new FormGroup({
    policyId: new FormControl('', { nonNullable: true, validators: Validators.required }),
    incidentDate: new FormControl('', { nonNullable: true, validators: Validators.required }),
    location: new FormControl('', { nonNullable: true, validators: textLength(2, 200) }),
    description: new FormControl('', { nonNullable: true, validators: textLength(10, 4000) }),
  });

  /**
   * One key for this report, kept on every retry and after edits.
   * If the first answer was lost, the server recognises the key and one incident cannot become two claims.
   */
  protected idempotencyKey = crypto.randomUUID();

  private readonly api = inject(CoreApi);
  private readonly router = inject(Router);
  private readonly notices = inject(Notices);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  constructor() {
    this.loadPolicies();
  }

  protected loadPolicies(): void {
    this.policies.load(this.api.listMyPolicies());
  }

  protected submit(): void {
    if (!readyToSend(this.form, this.host.nativeElement)) {
      return;
    }
    const typed = this.form.getRawValue();
    const body = { ...typed, location: typed.location.trim(), description: typed.description.trim() };
    this.command.run(this.api.reportClaim(this.idempotencyKey, body), (claim) => {
      this.router
        .navigate(['/claims', claim.claimId])
        .then(() => this.notices.say(`Claim ${claim.claimNumber} was reported.`));
    });
  }

  protected startSeparateReport(): void {
    this.idempotencyKey = crypto.randomUUID();
    this.command.clear();
  }
}
