import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { Session } from './session';

/** Adds the token and a correlation id to our own API calls, and opens sign-in on 401. */
export const apiInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/')) {
    return next(request);
  }
  const session = inject(Session);
  const router = inject(Router);
  const token = request.url === '/api/auth/login' ? null : session.token();

  const headers: Record<string, string> = { 'X-Correlation-Id': crypto.randomUUID() };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  return next(request.clone({ setHeaders: headers })).pipe(
    catchError((error: HttpErrorResponse) => {
      // Only a token still in use can end the session; a late answer to an old one cannot.
      if (error.status === 401 && token && token === session.token()) {
        session.end();
        router.navigate(['/sign-in'], { queryParams: { returnUrl: router.url, expired: true } });
      }
      return throwError(() => error);
    }),
  );
};
