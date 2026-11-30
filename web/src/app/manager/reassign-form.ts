import { Component, computed, ElementRef, inject, input, output } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Claim, Report, WorkloadRow } from '../core/api-types';
import { Command } from '../core/command';
import { CoreApi } from '../core/core-api';
import { readyToSend, showError, textLength } from '../core/forms';
import { InsightsApi } from '../core/insights-api';
import { Loader } from '../core/loader';
import { ProblemBox } from '../shared/problem-box';

const UUID = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i;

/**
 * The contract has no list of officers and no officer names for managers, only ids in the workload report.
 * So the id is typed, or picked from that report when Insights is available.
 */
@Component({
  selector: 'app-reassign-form',
  imports: [ReactiveFormsModule, ProblemBox],
  template: `
    <section class="card">
      <h2>Reassign</h2>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div class="field">
          <label for="officer">New officer (id)</label>
          <p class="hint" id="officer-hint">
            @if (officerIds().length) {
              Choose from officers with open work, or enter another id.
            } @else if (workload.problem()) {
              Suggestions are unavailable because figures cannot be reached. You can still enter an id.
            } @else {
              Enter the officer's id.
            }
          </p>
          <input
            id="officer" type="text" list="officers" autocomplete="off" spellcheck="false" formControlName="officerId"
            [attr.aria-invalid]="showError(form.controls.officerId)"
            [attr.aria-describedby]="showError(form.controls.officerId) ? 'officer-hint officer-error' : 'officer-hint'"
          />
          <datalist id="officers">
            @for (row of officerIds(); track row.officerId) {
              <option [value]="row.officerId">{{ row.openClaims }} open claims, {{ row.overduePromises }} overdue promises</option>
            }
          </datalist>
          @if (showError(form.controls.officerId)) {
            <p class="field-error" id="officer-error">Enter a full officer id.</p>
          }
        </div>
        <div class="field">
          <label for="reassign-reason">Reason</label>
          <textarea
            id="reassign-reason" formControlName="reason" maxlength="1000"
            [attr.aria-invalid]="showError(form.controls.reason)" [attr.aria-describedby]="showError(form.controls.reason) ? 'reassign-reason-error' : null"
          ></textarea>
          @if (showError(form.controls.reason)) {
            <p class="field-error" id="reassign-reason-error">Write between 3 and 1000 characters.</p>
          }
        </div>
        <app-problem-box [problem]="command.problem()" (reload)="loadLatest()" />
        @if (!available()) {
          <p class="note" role="status">This claim can no longer be reassigned. Your text is kept here so that you can copy it.</p>
        }
        <button type="submit" [disabled]="blocked()">Reassign</button>
        @if (command.running()) {
          <span role="status">Sending…</span>
        }
      </form>
    </section>
  `,
})
export class ReassignForm {
  readonly claim = input.required<Claim>();
  readonly available = input.required<boolean>();
  readonly done = output<Claim>();
  readonly reload = output<void>();

  protected readonly workload = new Loader<Report<WorkloadRow>>();
  protected readonly officerIds = computed(() => (this.workload.value()?.rows ?? []).filter((r) => r.officerId !== null));
  protected readonly command = new Command();
  protected readonly blocked = computed(() => this.command.running() || !this.available());
  protected readonly showError = showError;
  protected readonly form = new FormGroup({
    officerId: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern(UUID)] }),
    reason: new FormControl('', { nonNullable: true, validators: textLength(3, 1000) }),
  });

  private readonly api = inject(CoreApi);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  constructor() {
    this.workload.load(inject(InsightsApi).getWorkload());
  }

  protected submit(): void {
    if (this.blocked() || !readyToSend(this.form, this.host.nativeElement)) {
      return;
    }
    const { officerId, reason } = this.form.getRawValue();
    const body = { expectedVersion: this.claim().version, officerId, reason: reason.trim() };
    this.command.run(this.api.reassignClaim(this.claim().claimId, body), (claim) => {
      this.form.reset();
      this.done.emit(claim);
    });
  }

  protected loadLatest(): void {
    this.command.clear();
    this.reload.emit();
  }
}
