import { Component, computed, ElementRef, inject, input, output } from '@angular/core';
import { FormArray, FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { Claim } from '../core/api-types';
import { Command } from '../core/command';
import { CoreApi } from '../core/core-api';
import { readyToSend, showError, textLength, uniqueId } from '../core/forms';
import { ProblemBox } from '../shared/problem-box';

const MOST_ITEMS = 20;

function newItem() {
  return new FormGroup({
    label: new FormControl('', { nonNullable: true, validators: textLength(2, 200) }),
    whyNeeded: new FormControl('', { nonNullable: true, validators: textLength(3, 500) }),
  });
}

@Component({
  selector: 'app-info-request-form',
  imports: [ReactiveFormsModule, ProblemBox],
  template: `
    <details>
      <summary>Ask the claimant for information</summary>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div class="field">
          <label [for]="id + '-reason'">Reason</label>
          <textarea
            [id]="id + '-reason'" formControlName="reason" maxlength="1000"
            [attr.aria-invalid]="showError(form.controls.reason)" [attr.aria-describedby]="showError(form.controls.reason) ? id + '-reason-error' : null"
          ></textarea>
          @if (showError(form.controls.reason)) {
            <p class="field-error" [id]="id + '-reason-error'">Write between 3 and 1000 characters.</p>
          }
        </div>
        @for (item of items.controls; track item; let i = $index) {
          <fieldset [formGroup]="item">
            <legend>Item {{ i + 1 }}</legend>
            <div class="field">
              <label [for]="id + '-label-' + i">What is needed</label>
              <input
                [id]="id + '-label-' + i" type="text" maxlength="200" formControlName="label"
                [attr.aria-invalid]="showError(item.controls.label)" [attr.aria-describedby]="showError(item.controls.label) ? id + '-label-error-' + i : null"
              />
              @if (showError(item.controls.label)) {
                <p class="field-error" [id]="id + '-label-error-' + i">Write between 2 and 200 characters.</p>
              }
            </div>
            <div class="field">
              <label [for]="id + '-why-' + i">Why it is needed (the claimant sees this)</label>
              <input
                [id]="id + '-why-' + i" type="text" maxlength="500" formControlName="whyNeeded"
                [attr.aria-invalid]="showError(item.controls.whyNeeded)" [attr.aria-describedby]="showError(item.controls.whyNeeded) ? id + '-why-error-' + i : null"
              />
              @if (showError(item.controls.whyNeeded)) {
                <p class="field-error" [id]="id + '-why-error-' + i">Write between 3 and 500 characters.</p>
              }
            </div>
            @if (items.length > 1) {
              <button type="button" class="quiet" (click)="items.removeAt(i)">Remove item {{ i + 1 }}</button>
            }
          </fieldset>
        }
        <p><button type="button" class="quiet" [disabled]="items.length >= mostItems" (click)="add()">Add an item</button></p>
        <app-problem-box [problem]="command.problem()" (reload)="loadLatest()" />
        @if (!available()) {
          <p class="note" role="status">This action is no longer available. Your text is kept here so that you can copy it.</p>
        }
        <button type="submit" [disabled]="blocked()">Send request</button>
        @if (command.running()) {
          <span role="status">Sending…</span>
        }
      </form>
    </details>
  `,
})
export class InfoRequestForm {
  readonly claim = input.required<Claim>();
  readonly available = input.required<boolean>();
  readonly done = output<Claim>();
  readonly reload = output<void>();

  protected readonly command = new Command();
  protected readonly blocked = computed(() => this.command.running() || !this.available());
  protected readonly id = uniqueId();
  protected readonly mostItems = MOST_ITEMS;
  protected readonly showError = showError;
  protected readonly items = new FormArray([newItem()]);
  protected readonly form = new FormGroup({
    reason: new FormControl('', { nonNullable: true, validators: textLength(3, 1000) }),
    items: this.items,
  });

  private readonly api = inject(CoreApi);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected add(): void {
    this.items.push(newItem());
  }

  protected submit(): void {
    if (this.blocked() || !readyToSend(this.form, this.host.nativeElement)) {
      return;
    }
    const { reason, items } = this.form.getRawValue();
    const body = {
      expectedVersion: this.claim().version,
      reason: reason.trim(),
      items: items.map((i) => ({ label: i.label.trim(), whyNeeded: i.whyNeeded.trim() })),
    };
    this.command.run(this.api.requestInfo(this.claim().claimId, body), (claim) => {
      this.form.reset();
      this.done.emit(claim);
    });
  }

  protected loadLatest(): void {
    this.command.clear();
    this.reload.emit();
  }
}
