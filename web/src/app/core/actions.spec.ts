import { canReassign, claimantActions, officerActions } from './actions';
import { ClaimStatus } from './api-types';

const ALL: ClaimStatus[] = [
  'REPORTED', 'UNDER_REVIEW', 'INFO_REQUESTED', 'PENDING_APPROVAL', 'OFFERED', 'ACCEPTED', 'SETTLED', 'REJECTED', 'WITHDRAWN',
];

describe('claimant actions', () => {
  const expected: Record<ClaimStatus, string[]> = {
    REPORTED: ['WITHDRAW'],
    UNDER_REVIEW: ['WITHDRAW'],
    INFO_REQUESTED: ['ANSWER', 'WITHDRAW'],
    PENDING_APPROVAL: ['WITHDRAW'],
    OFFERED: ['ACCEPT_OFFER', 'DECLINE_OFFER', 'WITHDRAW'],
    ACCEPTED: [],
    SETTLED: [],
    REJECTED: [],
    WITHDRAWN: [],
  };
  it.each(ALL)('%s', (status) => expect(claimantActions(status)).toEqual(expected[status]));
});

describe("actions on an officer's own claim", () => {
  const expected: Record<ClaimStatus, string[]> = {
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
  it.each(ALL)('%s', (status) => expect(officerActions(status, 'MINE')).toEqual(expected[status]));
});

describe('actions on a claim the officer does not hold', () => {
  it('a suggested claim can be accepted or declined', () => {
    expect(officerActions('REPORTED', 'SUGGESTED')).toEqual(['ACCEPT', 'DECLINE']);
  });

  it('an open claim can only be accepted', () => {
    expect(officerActions('REPORTED', 'OPEN')).toEqual(['ACCEPT']);
  });

  it.each(ALL.filter((s) => s !== 'REPORTED'))("%s offers nothing unless it is the officer's own", (status) => {
    expect(officerActions(status, 'SUGGESTED')).toEqual([]);
    expect(officerActions(status, 'OPEN')).toEqual([]);
  });

  it.each(ALL)("%s outside the officer's queue offers nothing", (status) => {
    expect(officerActions(status, null)).toEqual([]);
  });
});

describe('reassignment', () => {
  it.each(ALL)('%s', (status) => {
    expect(canReassign(status)).toBe(!['SETTLED', 'REJECTED', 'WITHDRAWN'].includes(status));
  });
});
