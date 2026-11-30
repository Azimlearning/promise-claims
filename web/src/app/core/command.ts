import { DestroyRef, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { Problem } from './api-types';
import { toProblem } from './problem';

/** One thing the user asked for, with its running and error state. Never runs twice at once, never retries by itself. */
export class Command {
  readonly running = signal(false);
  readonly problem = signal<Problem | null>(null);
  private leftPage = false;

  constructor() {
    // Leaving the page does not cancel the request, because the server may already be doing the work.
    inject(DestroyRef).onDestroy(() => (this.leftPage = true));
  }

  run<T>(source: Observable<T>, done: (result: T) => void): void {
    if (this.running()) {
      return;
    }
    this.running.set(true);
    this.problem.set(null);
    source.subscribe({
      next: (result) => {
        this.running.set(false);
        if (!this.leftPage) {
          done(result);
        }
      },
      error: (error: unknown) => {
        this.running.set(false);
        this.problem.set(toProblem(error));
      },
    });
  }

  clear(): void {
    this.problem.set(null);
  }
}
