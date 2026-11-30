import { TestBed } from '@angular/core/testing';
import { claimPromise, section, text } from '../testing';
import { PromiseGroupsView } from './promise-groups';

describe('promise groups', () => {
  it.each(['CLAIMANT', 'STAFF'] as const)('shows a missed deadline under "Waiting on us" in words, for %s', async (viewer) => {
    const fixture = TestBed.createComponent(PromiseGroupsView);
    fixture.componentRef.setInput('viewer', viewer);
    fixture.componentRef.setInput('promises', [
      claimPromise({ promiseId: 'a', type: 'ASSESS', outcome: 'MISSED', overdue: true, dueAt: '2026-12-15T10:00:00Z', closedAt: '2026-12-22T10:00:00Z' }),
      claimPromise({ promiseId: 'b', type: 'STATUS_UPDATE' }),
    ]);
    await fixture.whenStable();
    const host: HTMLElement = fixture.nativeElement;

    const us = section(host, 'Waiting on us');
    const missed = us.querySelector('.missed-list');
    expect(text(missed)).toContain('Missed deadlines');
    expect(text(missed)).toContain('Assess the damage');
    expect(text(missed)).toContain('Missed');
    expect(text(missed)).toContain('15 Dec 2026');
    // The word is there, so colour is never the only signal.
    expect(text(missed?.querySelector('.tag') ?? null)).toBe('Missed');
    expect(host.querySelectorAll('section h2').length).toBe(2);
  });

  it('says nothing about missed deadlines when there are none', async () => {
    const fixture = TestBed.createComponent(PromiseGroupsView);
    fixture.componentRef.setInput('viewer', 'CLAIMANT');
    fixture.componentRef.setInput('promises', [claimPromise()]);
    await fixture.whenStable();
    expect(text(fixture.nativeElement)).not.toContain('Missed');
  });
});
