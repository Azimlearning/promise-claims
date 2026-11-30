import { Component, computed, ElementRef, inject, input, output } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Claim, Officer } from '../core/api-types';
import { Command } from '../core/command';
import { CoreApi } from '../core/core-api';
import { readyToSend, showError, textLength } from '../core/forms';
import { LINE_LABELS } from '../core/labels';
import { Loader } from '../core/loader';
import { formatMoney } from '../core/money';
import { LoadState } from '../shared/load-state';
import { ProblemBox } from '../shared/problem-box';

/** "Siti: Motor and Property, limit MYR 50,000.00", so the manager picks a person, not an id. */
export function officerChoice(officer: Officer): string {
  const lines = officer.lines.map((line) => LINE_LABELS[line]).join(' and ');
  return `${officer.displayName}: ${lines}, limit ${formatMoney(officer.authorityLimit)}`;
}

/** The officer comes from GET /api/officers, the officers in the manager's market. The server still checks the choice. */
@Component({
  selector: 'app-reassign-form',
  imports: [ReactiveFormsModule, LoadState, ProblemBox],
  template: `
    <section class="card">
      <h2>Reassign</h2>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div class="field">
          <label for="officer">New officer</label>
          <app-load-state [loader]="officers" (retry)="loadOfficers()" />
          @if (officers.value()?.length === 0) {
            <p class="note" role="status">No officers in your market.</p>
          }
          <select
            id="officer" formControlName="officerId"
            [attr.aria-invalid]="showError(form.controls.officerId)"
            [attr.aria-describedby]="showError(form.controls.officerId) ? 'officer-error' : null"
          >
            <option value="">Pick one</option>
            @for (officer of officers.value() ?? []; track officer.officerId) {
              <option [value]="officer.officerId">{{ choice(officer) }}</option>
            }
          </select>
          @if (showError(form.controls.officerId)) {
            <p class="field-error" id="officer-error">Choose an officer.</p>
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

  protected readonly officers = new Loader<Officer[]>();
  protected readonly command = new Command();
  /** Nothing to send until there is someone to choose. */
  protected readonly blocked = computed(() => this.command.running() || !this.available() || !this.officers.value()?.length);
  protected readonly showError = showError;
  protected readonly choice = officerChoice;
  protected readonly form = new FormGroup({
    officerId: new FormControl('', { nonNullable: true, validators: Validators.required }),
    reason: new FormControl('', { nonNullable: true, validators: textLength(3, 1000) }),
  });

  private readonly api = inject(CoreApi);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  constructor() {
    this.loadOfficers();
  }

  protected loadOfficers(): void {
    this.officers.load(this.api.listOfficers());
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
