import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Role } from './api-types';
import { Session } from './session';

export function homeFor(role: Role | undefined): string {
  switch (role) {
    case 'CLAIMANT':
      return '/claims';
    case 'OFFICER':
      return '/queue';
    case 'MANAGER':
      return '/approvals';
    default:
      return '/sign-in';
  }
}

/** Keeps people out of screens that are not for them. The server is the real check. */
export function roleGuard(role: Role): CanActivateFn {
  return (_route, state) => {
    const router = inject(Router);
    const user = inject(Session).user();
    if (!user) {
      return router.createUrlTree(['/sign-in'], { queryParams: { returnUrl: state.url } });
    }
    return user.role === role || router.createUrlTree([homeFor(user.role)]);
  };
}
