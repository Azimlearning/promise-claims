import { Component, ElementRef, inject, input, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { tap } from 'rxjs';
import { CLOCK } from '../core/clock';
import { Command } from '../core/command';
import { CoreApi } from '../core/core-api';
import { readyToSend, showError } from '../core/forms';
import { homeFor } from '../core/guards';
import { InstantPipe } from '../core/pipes';
import { retryAfter } from '../core/problem';
import { Session } from '../core/session';
import { ProblemBox } from '../shared/problem-box';

@Component({
  selector: 'app-sign-in',
  imports: [ReactiveFormsModule, InstantPipe, ProblemBox],
  template: `
    <div class="card narrow">
      <h1>Sign in</h1>
      @if (expired()) {
        <p class="note" role="status">Your session has ended. Please sign in again.</p>
      }
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div class="field">
          <label for="username">Username</label>
          <input
            id="username" type="text" autocomplete="username" maxlength="100" formControlName="username"
            [attr.aria-invalid]="showError(form.controls.username)" [attr.aria-describedby]="showError(form.controls.username) ? 'username-error' : null"
          />
          @if (showError(form.controls.username)) {
            <p class="field-error" id="username-error">Enter your username.</p>
          }
        </div>
        <div class="field">
          <label for="password">Password</label>
          <input
            id="password" type="password" autocomplete="current-password" maxlength="200" formControlName="password"
            [attr.aria-invalid]="showError(form.controls.password)" [attr.aria-describedby]="showError(form.controls.password) ? 'password-error' : null"
          />
          @if (showError(form.controls.password)) {
            <p class="field-error" id="password-error">Enter your password.</p>
          }
        </div>
        <app-problem-box [problem]="command.problem()" />
        @if (retryAt(); as at) {
          <p class="note" role="status">Try again after {{ at | instant }}.</p>
        }
        <button type="submit" [disabled]="command.running()">Sign in</button>
      </form>
    </div>
  `,
})
export class SignIn {
  /** Both come from the address. */
  readonly returnUrl = input<string>();
  readonly expired = input<string>();

  protected readonly command = new Command();
  /** Set when the server said there were too many attempts (429) and when to try again. */
  protected readonly retryAt = signal<string | null>(null);
  protected readonly showError = showError;
  protected readonly form = new FormGroup({
    username: new FormControl('', { nonNullable: true, validators: Validators.required }),
    password: new FormControl('', { nonNullable: true, validators: Validators.required }),
  });

  private readonly api = inject(CoreApi);
  private readonly session = inject(Session);
  private readonly router = inject(Router);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly now = inject(CLOCK);

  protected submit(): void {
    if (!readyToSend(this.form, this.host.nativeElement)) {
      return;
    }
    this.retryAt.set(null);
    const attempt = this.api.login(this.form.getRawValue()).pipe(
      tap({ error: (error: unknown) => this.retryAt.set(retryAfter(error, this.now())?.toISOString() ?? null) }),
    );
    this.command.run(attempt, (login) => {
      this.session.start(login);
      this.form.reset();
      const wanted = this.returnUrl();
      // Only a page of this app. If it is for another role, its guard sends the person home.
      const inside = wanted?.startsWith('/') && !wanted.startsWith('//') && !wanted.startsWith('/sign-in');
      this.router.navigateByUrl(inside ? wanted! : homeFor(login.role));
    });
  }
}
