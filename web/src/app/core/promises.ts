import { ClaimPromise } from './api-types';

export interface PromiseGroups {
  insurer: ClaimPromise[];
  claimant: ClaimPromise[];
  /** Our own promises that were still unkept when they fell away (D-24). They stay with "Waiting on us". */
  missed: ClaimPromise[];
  finished: ClaimPromise[];
}

/** Open promises by who owes them, earliest due first. Our missed ones, then the rest, are history, newest first. */
export function groupPromises(promises: ClaimPromise[]): PromiseGroups {
  const open = promises
    .filter((p) => p.outcome === 'OPEN')
    .sort((a, b) => Date.parse(a.dueAt) - Date.parse(b.dueAt));
  const closedAt = (p: ClaimPromise) => Date.parse(p.closedAt ?? p.dueAt);
  const closed = promises.filter((p) => p.outcome !== 'OPEN').sort((a, b) => closedAt(b) - closedAt(a));
  const ourMiss = (p: ClaimPromise) => p.owedBy === 'INSURER' && p.outcome === 'MISSED';
  return {
    insurer: open.filter((p) => p.owedBy === 'INSURER'),
    claimant: open.filter((p) => p.owedBy === 'CLAIMANT'),
    missed: closed.filter(ourMiss),
    finished: closed.filter((p) => !ourMiss(p)),
  };
}
