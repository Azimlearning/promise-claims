import { computed, Injectable, signal } from '@angular/core';
import { LoginResponse } from './api-types';

/** Who is signed in. Held in memory only, so closing or reloading the page signs out. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly current = signal<LoginResponse | null>(null);

  readonly user = this.current.asReadonly();
  readonly token = computed(() => this.current()?.accessToken ?? null);

  start(login: LoginResponse): void {
    this.current.set(login);
  }

  end(): void {
    this.current.set(null);
  }
}
