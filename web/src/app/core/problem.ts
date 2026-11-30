import { HttpErrorResponse } from '@angular/common/http';
import { Problem } from './api-types';

/** Turns any failure into something that can be shown, keeping the server's own explanation when there is one. */
export function toProblem(error: unknown): Problem {
  if (!(error instanceof HttpErrorResponse)) {
    return { title: 'Something went wrong in this page.', status: 0 };
  }
  if (error.status === 0) {
    return { title: 'The service cannot be reached. Check your connection and try again.', status: 0 };
  }
  const body: unknown = error.error;
  if (typeof body === 'object' && body !== null && 'title' in body && typeof body.title === 'string') {
    return { ...(body as Problem), status: error.status };
  }
  return { title: 'Something went wrong. Please try again.', status: error.status };
}

/** The service is down or unreachable, as opposed to answering with a refusal. */
export function isUnavailable(problem: Problem): boolean {
  return problem.status === 0 || problem.status >= 500;
}

/**
 * When a 429 (too many attempts) says to try again, or null. Retry-After is either a number of seconds
 * or an HTTP date (RFC 9110 section 10.2.3).
 */
export function retryAfter(error: unknown, now: Date): Date | null {
  if (!(error instanceof HttpErrorResponse) || error.status !== 429) {
    return null;
  }
  const header = error.headers.get('Retry-After')?.trim();
  if (!header) {
    return null;
  }
  if (/^\d+$/.test(header)) {
    return new Date(now.getTime() + Number(header) * 1000);
  }
  const date = Date.parse(header);
  return Number.isNaN(date) ? null : new Date(date);
}
