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

  it('does not change the list it was given', () => {
    const given = [claimPromise({ dueAt: '2026-12-20T00:00:00Z' }), claimPromise({ dueAt: '2026-12-01T00:00:00Z' })];
    const copy = [...given];
    groupPromises(given);
    expect(given).toEqual(copy);
  });
});
