import { DestroyRef, inject, signal } from '@angular/core';
import { Observable, Subscription } from 'rxjs';
import { Problem } from './api-types';
import { toProblem } from './problem';

/**
 * One value read from a service, with its loading and error state.
 * While loading again the old value stays, so forms on the page keep their text.
 */
export class Loader<T> {
  readonly value = signal<T | null>(null);
  readonly loading = signal(false);
  readonly problem = signal<Problem | null>(null);
  private request?: Subscription;

  constructor() {
    inject(DestroyRef).onDestroy(() => this.request?.unsubscribe());
  }

  /** A newer load replaces an older one that has not answered yet. */
  load(source: Observable<T>): void {
    this.request?.unsubscribe();
    this.loading.set(true);
    this.problem.set(null);
    this.request = source.subscribe({
      next: (value) => {
        this.value.set(value);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.problem.set(toProblem(error));
        this.loading.set(false);
      },
    });
  }

  /** Uses a value that came from somewhere else, such as the answer to a command. */
  set(value: T | null): void {
    this.request?.unsubscribe();
    this.loading.set(false);
    this.problem.set(null);
    this.value.set(value);
  }
}
