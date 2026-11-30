import { ClaimStatus, QueueKind } from './api-types';

// Which forms to show, following the state table in the PRD (section 3.2).
// This only keeps the screen tidy. The server decides what is allowed.

export type ClaimantAction = 'ANSWER' | 'ACCEPT_OFFER' | 'DECLINE_OFFER' | 'WITHDRAW';

export type OfficerAction =
  | 'ACCEPT'
  | 'DECLINE'
  | 'REQUEST_INFO'
  | 'DOCUMENTS_COMPLETE'
  | 'ASSESS'
  | 'OFFER'
  | 'RESERVE'
  | 'STATUS_UPDATE'
  | 'REJECT'
  | 'PAY';

const CLAIMANT: Record<ClaimStatus, ClaimantAction[]> = {
  REPORTED: ['WITHDRAW'],
  UNDER_REVIEW: ['WITHDRAW'],
  INFO_REQUESTED: ['ANSWER', 'WITHDRAW'],
  PENDING_APPROVAL: ['WITHDRAW'], // never sent to a claimant (D-28), but the type needs every status
  OFFERED: ['ACCEPT_OFFER', 'DECLINE_OFFER', 'WITHDRAW'],
  ACCEPTED: [],
  SETTLED: [],
  REJECTED: [],
  WITHDRAWN: [],
};

const OFFICER_OWN: Record<ClaimStatus, OfficerAction[]> = {
  REPORTED: [],
  UNDER_REVIEW: ['REQUEST_INFO', 'DOCUMENTS_COMPLETE', 'ASSESS', 'OFFER', 'RESERVE', 'STATUS_UPDATE', 'REJECT'],
  INFO_REQUESTED: ['RESERVE', 'STATUS_UPDATE'],
  PENDING_APPROVAL: ['STATUS_UPDATE'],
  OFFERED: ['STATUS_UPDATE'],
  ACCEPTED: ['PAY', 'STATUS_UPDATE'],
  SETTLED: [],
  REJECTED: [],
  WITHDRAWN: [],
};

export function claimantActions(status: ClaimStatus): ClaimantAction[] {
  return CLAIMANT[status];
}

/** kind says how the claim appears in the officer's queue; null means it is not there. */
export function officerActions(status: ClaimStatus, kind: QueueKind | null): OfficerAction[] {
  if (kind === 'MINE') {
    return OFFICER_OWN[status];
  }
  if (status !== 'REPORTED' || kind === null) {
    return [];
  }
  return kind === 'SUGGESTED' ? ['ACCEPT', 'DECLINE'] : ['ACCEPT'];
}

export function isClosed(status: ClaimStatus): boolean {
  return status === 'SETTLED' || status === 'REJECTED' || status === 'WITHDRAWN';
}

export function canReassign(status: ClaimStatus): boolean {
  return !isClosed(status);
}

/** The allowed actions, plus one that stays on screen so that its typed text is not lost after a reload. */
export function withHeld<A>(allowed: A[], held: A | null): A[] {
  return held === null || allowed.includes(held) ? allowed : [...allowed, held];
}
