import { claimPromise } from '../testing';
import { groupPromises } from './promises';

describe('groupPromises', () => {
  it('puts each open promise with the side that owes it, earliest due first', () => {
    const groups = groupPromises([
      claimPromise({ promiseId: 'late', type: 'STATUS_UPDATE', dueAt: '2026-12-20T15:59:59Z' }),
      claimPromise({ promiseId: 'early', type: 'ASSESS', dueAt: '2026-12-05T15:59:59Z' }),
      claimPromise({ promiseId: 'mine', type: 'PROVIDE_INFO', owedBy: 'CLAIMANT' }),
    ]);
    expect(groups.insurer.map((p) => p.promiseId)).toEqual(['early', 'late']);
    expect(groups.claimant.map((p) => p.promiseId)).toEqual(['mine']);
    expect(groups.missed).toEqual([]);
    expect(groups.finished).toEqual([]);
  });

  it('compares times, not text, so a fractional second does not change the order', () => {
    const groups = groupPromises([
      claimPromise({ promiseId: 'second', dueAt: '2026-12-05T00:00:00.500Z' }),
      claimPromise({ promiseId: 'first', dueAt: '2026-12-05T00:00:00Z' }),
    ]);
    expect(groups.insurer.map((p) => p.promiseId)).toEqual(['first', 'second']);
  });

  it('moves every promise that is no longer open to finished, newest first', () => {
    const groups = groupPromises([
      claimPromise({ promiseId: 'kept', outcome: 'KEPT', closedAt: '2026-12-01T00:00:00Z' }),
      claimPromise({ promiseId: 'late', outcome: 'KEPT_LATE', closedAt: '2026-12-03T00:00:00Z' }),
      claimPromise({ promiseId: 'cancelled', outcome: 'CANCELLED', closedAt: '2026-12-02T00:00:00Z', owedBy: 'CLAIMANT' }),
    ]);
    expect(groups.insurer).toEqual([]);
    expect(groups.claimant).toEqual([]);
    expect(groups.finished.map((p) => p.promiseId)).toEqual(['late', 'cancelled', 'kept']);
  });

  it('keeps the deadlines we missed with "Waiting on us", newest first, and out of finished (D-24)', () => {
    const groups = groupPromises([
      claimPromise({ promiseId: 'older', type: 'ASSESS', outcome: 'MISSED', closedAt: '2026-12-10T00:00:00Z', overdue: true }),
      claimPromise({ promiseId: 'newer', type: 'DECIDE', outcome: 'MISSED', closedAt: '2026-12-12T00:00:00Z', overdue: true }),
      claimPromise({ promiseId: 'theirs', type: 'PROVIDE_INFO', owedBy: 'CLAIMANT', outcome: 'MISSED', closedAt: '2026-12-11T00:00:00Z' }),
      claimPromise({ promiseId: 'kept', outcome: 'KEPT', closedAt: '2026-12-01T00:00:00Z' }),
    ]);
    expect(groups.missed.map((p) => p.promiseId)).toEqual(['newer', 'older']);
    expect(groups.finished.map((p) => p.promiseId)).toEqual(['theirs', 'kept']);
    expect(groups.insurer).toEqual([]);
  });

  it('does not change the list it was given', () => {
    const given = [claimPromise({ dueAt: '2026-12-20T00:00:00Z' }), claimPromise({ dueAt: '2026-12-01T00:00:00Z' })];
    const copy = [...given];
    groupPromises(given);
    expect(given).toEqual(copy);
  });
});
