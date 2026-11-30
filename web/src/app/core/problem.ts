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
