import { HttpErrorResponse } from '@angular/common/http';
import { toProblem } from './problem';

describe('toProblem', () => {
  it('keeps the problem detail the server sent', () => {
    const problem = {
      title: 'Unprocessable',
      status: 422,
      detail: 'An offer may not exceed the reserve',
      code: 'OFFER_ABOVE_RESERVE',
    };
    expect(toProblem(new HttpErrorResponse({ status: 422, error: problem }))).toEqual(problem);
  });

  it('explains a server that cannot be reached', () => {
    const problem = toProblem(new HttpErrorResponse({ status: 0, error: new ProgressEvent('error') }));
    expect(problem.title).toContain('cannot be reached');
  });

  it('explains an answer that is not a problem detail', () => {
    const problem = toProblem(new HttpErrorResponse({ status: 500, error: '<html>' }));
    expect(problem.status).toBe(500);
    expect(problem.title).toContain('went wrong');
  });

  it('copes with something that is not an HTTP error', () => {
    expect(toProblem(new Error('x')).title).toContain('went wrong');
  });
});
