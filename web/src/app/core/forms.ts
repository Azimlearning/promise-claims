import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { toAmount } from './money';

/** Length without surrounding spaces, so that spaces alone do not count as a reason. */
export function textLength(min: number, max: number): ValidatorFn {
  return (control: AbstractControl<string>): ValidationErrors | null => {
    const length = control.value.trim().length;
    return length >= min && length <= max ? null : { textLength: true };
  };
}

export function amount(control: AbstractControl<string>): ValidationErrors | null {
  return toAmount(control.value) === null ? { amount: true } : null;
}

export function showError(control: AbstractControl): boolean {
  return control.touched && control.invalid;
}

/** True if the form may be sent. Otherwise shows every error and moves to the first field that needs attention. */
export function readyToSend(form: AbstractControl, host: HTMLElement): boolean {
  if (form.valid) {
    return true;
  }
  form.markAllAsTouched();
  host.querySelector<HTMLElement>('input.ng-invalid, select.ng-invalid, textarea.ng-invalid')?.focus();
  return false;
}

let next = 0;

/** Ids that link labels and errors to fields must be unique on the page. */
export function uniqueId(): string {
  return `f${next++}`;
}
