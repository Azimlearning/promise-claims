import { afterNextRender, Component, computed, ElementRef, inject, Injector, input, output, signal, viewChild } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { Claim } from '../core/api-types';
import { Command } from '../core/command';
import { amount, readyToSend, showError, textLength, uniqueId } from '../core/forms';
import { toAmount } from '../core/money';
import { ProblemBox } from './problem-box';

/** Describes one action so that a single form component can serve all of them. */
export interface ActionSpec {
  title: string;
  hint?: string;
  fields: 'NONE' | 'REASON' | 'AMOUNT';
  reasonLabel?: string;
  button: string;
  /** When set, the person must confirm this sentence before anything is sent. */
  confirm?: string;
  danger?: boolean;
  /** Said when it worked. */
  done: string;
}

export interface ActionInput {
  amount: string;
  reason: string;
}

@Component({
  selector: 'app-action-form',
  imports: [ReactiveFormsModule, ProblemBox],
  template: `
    <details>
      <summary>{{ spec().title }}</summary>
      <form [formGroup]="form()" (ngSubmit)="submit()" novalidate>
        @if (spec().hint) {
          <p class="hint">{{ spec().hint }}</p>
        }

        @if (spec().fields === 'AMOUNT') {
          <div class="field">
            <label [for]="id + '-amount'">Amount ({{ currency() }})</label>
            <input
              [id]="id + '-amount'" type="text" inputmode="decimal" autocomplete="off" formControlName="amount"
              [attr.aria-invalid]="showError(amountField)" [attr.aria-describedby]="showError(amountField) ? id + '-amount-error' : null"
            />
            @if (showError(amountField)) {
              <p class="field-error" [id]="id + '-amount-error'">Enter an amount above zero, for example 5000.00.</p>
            }
          </div>
        }

        @if (spec().fields !== 'NONE') {
          <div class="field">
            <label [for]="id + '-reason'">{{ spec().reasonLabel ?? 'Reason' }}</label>
            <textarea
              [id]="id + '-reason'" formControlName="reason" maxlength="1000"
              [attr.aria-invalid]="showError(reasonField)" [attr.aria-describedby]="showError(reasonField) ? id + '-reason-error' : null"
            ></textarea>
            @if (showError(reasonField)) {
              <p class="field-error" [id]="id + '-reason-error'">Write between 3 and 1000 characters.</p>
            }
          </div>
        }

        <app-problem-box [problem]="command.problem()" (reload)="loadLatest()" />
        @if (!available()) {
          <p class="note" role="status">This action is no longer available. Your text is kept here so that you can copy it.</p>
        }

        @if (confirming()) {
          <div class="note" role="group" [attr.aria-labelledby]="id + '-confirm'">
            <p [id]="id + '-confirm'">{{ spec().confirm }}</p>
            <div class="buttons">
              <button #main type="submit" [class.danger]="spec().danger" [disabled]="blocked()">Yes: {{ spec().button }}</button>
              <button type="button" class="quiet" [disabled]="command.running()" (click)="confirm(false)">Go back</button>
            </div>
          </div>
        } @else {
          <button #main type="submit" [class.danger]="spec().danger" [disabled]="blocked()">{{ spec().button }}</button>
        }
        @if (command.running()) {
          <span role="status">Sending…</span>
        }
      </form>
    </details>
  `,
})
export class ActionForm {
  readonly spec = input.required<ActionSpec>();
  readonly send = input.required<(value: ActionInput) => Observable<Claim>>();
  readonly currency = input('');
  readonly available = input(true);
  readonly done = output<Claim>();
  readonly reload = output<void>();

  protected readonly command = new Command();
  protected readonly confirming = signal(false);
  protected readonly blocked = computed(() => this.command.running() || !this.available());
  protected readonly id = uniqueId();
  protected readonly showError = showError;
  protected readonly amountField = new FormControl('', { nonNullable: true, validators: amount });
  protected readonly reasonField = new FormControl('', { nonNullable: true, validators: textLength(3, 1000) });
  /** Only the fields this action uses, so an unused field can never block it. */
  protected readonly form = computed(() => {
    const group = new FormGroup<Record<string, FormControl<string>>>({});
    if (this.spec().fields === 'AMOUNT') {
      group.addControl('amount', this.amountField);
    }
    if (this.spec().fields !== 'NONE') {
      group.addControl('reason', this.reasonField);
    }
    return group;
  });

  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);
  private readonly main = viewChild<ElementRef<HTMLButtonElement>>('main');

  protected submit(): void {
    if (this.blocked() || !readyToSend(this.form(), this.host.nativeElement)) {
      return;
    }
    if (this.spec().confirm && !this.confirming()) {
      this.confirm(true);
      return;
    }
    const value = { amount: toAmount(this.amountField.value) ?? '', reason: this.reasonField.value.trim() };
    this.command.run(this.send()(value), (claim) => {
      this.confirming.set(false);
      this.form().reset();
      this.done.emit(claim);
    });
  }

  /** The button is replaced, so the keyboard focus has to follow it. */
  protected confirm(confirming: boolean): void {
    this.confirming.set(confirming);
    afterNextRender(() => this.main()?.nativeElement.focus(), { injector: this.injector });
  }

  protected loadLatest(): void {
    this.command.clear();
    this.confirming.set(false);
    this.reload.emit();
  }
}
