import { effect, inject, Signal, untracked } from '@angular/core';
import { Claim } from './api-types';
import { CoreApi } from './core-api';
import { Loader } from './loader';

/** Loads the claim named in the address, and loads again when the address changes. Create it in a component field. */
export class ClaimStore extends Loader<Claim> {
  private readonly api = inject(CoreApi);

  constructor(private readonly claimId: Signal<string>) {
    super();
    effect(() => {
      this.claimId();
      untracked(() => {
        this.set(null);
        this.reload();
      });
    });
  }

  reload(): void {
    this.load(this.api.getClaim(this.claimId()));
  }
}
