import { ClaimStatus, Line, PromiseOutcome, PromiseType } from './api-types';

/** Plain words for the codes in the contract. */
export const STATUS_LABELS: Record<ClaimStatus, string> = {
  REPORTED: 'Reported',
  UNDER_REVIEW: 'Under review',
  INFO_REQUESTED: 'Information requested',
  PENDING_APPROVAL: 'Waiting for a manager', // staff only: the server shows claimants UNDER_REVIEW (D-28)
  OFFERED: 'Offer made',
  ACCEPTED: 'Offer accepted',
  SETTLED: 'Paid',
  REJECTED: 'Rejected',
  WITHDRAWN: 'Withdrawn',
};

export const LINE_LABELS: Record<Line, string> = { MOTOR: 'Motor', PROPERTY: 'Property' };

export const PROMISE_LABELS: Record<PromiseType, string> = {
  ACKNOWLEDGE: 'Confirm that the claim was received',
  CHASE_INFO: 'Follow up on the requested information',
  ASSIGN_ASSESSOR: 'Assign someone to assess the damage',
  ASSESS: 'Assess the damage',
  STATUS_UPDATE: 'Give an update on progress',
  DECIDE: 'Decide: make an offer or reject the claim',
  PAY: 'Pay the accepted amount',
  PROVIDE_INFO: 'Send the requested information',
};

export const OUTCOME_LABELS: Record<PromiseOutcome, string> = {
  OPEN: 'Open',
  KEPT: 'Kept on time',
  KEPT_LATE: 'Kept late',
  MISSED: 'Missed',
  CANCELLED: 'No longer needed',
};

/** Timeline actions that need different words from the code. The rest are read from the code itself. */
export const ACTION_LABELS: Partial<Record<string, string>> = {
  OFFER_READY: 'Your offer is ready',
};

/** Looks up a label, and falls back to readable words if the server sends a code this app does not know. */
export function label(labels: Partial<Record<string, string>>, code: string): string {
  return labels[code] ?? words(code);
}

/** CLAIM_REPORTED becomes "Claim reported". */
export function words(code: string): string {
  const text = code.replaceAll('_', ' ').toLowerCase();
  return text.charAt(0).toUpperCase() + text.slice(1);
}
