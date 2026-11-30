import { ClaimPromise } from './api-types';

export interface PromiseGroups {
  insurer: ClaimPromise[];
  claimant: ClaimPromise[];
  finished: ClaimPromise[];
}

/** Open promises by who owes them, earliest due first; the rest are history, newest first. */
export function groupPromises(promises: ClaimPromise[]): PromiseGroups {
  const open = promises
    .filter((p) => p.outcome === 'OPEN')
    .sort((a, b) => Date.parse(a.dueAt) - Date.parse(b.dueAt));
  const closedAt = (p: ClaimPromise) => Date.parse(p.closedAt ?? p.dueAt);
  return {
    insurer: open.filter((p) => p.owedBy === 'INSURER'),
    claimant: open.filter((p) => p.owedBy === 'CLAIMANT'),
    finished: promises.filter((p) => p.outcome !== 'OPEN').sort((a, b) => closedAt(b) - closedAt(a)),
  };
}
