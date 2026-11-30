import { Injectable, signal } from '@angular/core';

/** The one line, read out by screen readers, that says what just happened. */
@Injectable({ providedIn: 'root' })
export class Notices {
  private readonly current = signal('');
  readonly text = this.current.asReadonly();

  say(text: string): void {
    this.current.set(text);
  }

  clear(): void {
    this.current.set('');
  }
}
