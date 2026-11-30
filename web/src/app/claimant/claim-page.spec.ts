import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Claim, TimelineEntry } from '../core/api-types';
import { CLOCK } from '../core/clock';
import { button, claim, claimPromise, section, summary, text, type } from '../testing';
import { ClaimPageComponent } from './claim-page';

describe('claimant claim page', () => {
  let fixture: ComponentFixture<ClaimPageComponent>;
  let host: HTMLElement;
  let backend: HttpTestingController;
  let timeline: TimelineEntry[];

  beforeEach(() => {
    timeline = [{ at: '2026-11-30T02:00:00Z', action: 'CLAIM_REPORTED', actorName: 'Aina', fromStatus: null, toStatus: 'REPORTED', reason: null }];
  });

  async function show(shown: Claim) {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: CLOCK, useValue: () => new Date('2026-12-05T02:00:00Z') },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ClaimPageComponent);
    fixture.componentRef.setInput('claimId', shown.claimId);
    host = fixture.nativeElement;
    await fixture.whenStable();
    await answer(shown);
  }

  async function answer(shown: Claim) {
    backend.expectOne('/api/claims/claim-1').flush(shown);
    await fixture.whenStable();
    flushTimeline();
    await fixture.whenStable();
  }

  function flushTimeline() {
    backend.match('/api/claims/claim-1/timeline').forEach((r) => r.flush(timeline));
  }

  it('shows what each side owes, when, and under which rule', async () => {
    await show(claim({
      status: 'INFO_REQUESTED',
      promises: [
        claimPromise({ promiseId: 'a', type: 'CHASE_INFO', ruleSource: 'BNM policy document 10.9 (demonstration)' }),
        claimPromise({ promiseId: 'b', type: 'PROVIDE_INFO', owedBy: 'CLAIMANT', overdue: true }),
      ],
    }));
    const us = text(section(host, 'Waiting on us'));
    expect(us).toContain('Follow up on the requested information');
    expect(us).toContain('3 Dec 2026');
    expect(us).toContain('BNM policy document 10.9 (demonstration)');
    expect(us).not.toContain('Overdue');
    const you = text(section(host, 'Waiting on you'));
    expect(you).toContain('Send the requested information');
    expect(you).toContain('Overdue');
  });

  it('shows both clocks, the restarts and the reason', async () => {
    await show(claim({
      clocks: { notifiedAt: '2026-11-30T02:00:00Z', stageStartedAt: '2026-12-03T02:00:00Z', stageRestarts: 1, lastRestartReason: 'Your documents arrived' },
    }));
    const clocks = text(section(host, 'Time so far'));
    expect(clocks).toContain('5 days');
    expect(clocks).toContain('2 days');
    expect(clocks).toContain('Restarted once');
    expect(clocks).toContain('Your documents arrived');
  });

  it('shows the approval step as "Your offer is ready", with no name (D-28)', async () => {
    timeline = [{ at: '2026-12-04T02:00:00Z', action: 'OFFER_READY', fromStatus: 'PENDING_APPROVAL', toStatus: 'OFFERED', reason: null }];
    await show(claim({ status: 'OFFERED', offer: { amount: '4200.00', currency: 'MYR' } }));
    const shown = text(section(host, 'Timeline'));
    expect(shown).toContain('Your offer is ready');
    expect(shown).not.toContain('Offer ready');
  });

  it('offers nothing to do on a closed claim', async () => {
    await show(claim({ status: 'SETTLED' }));
    expect(host.querySelector('form')).toBeNull();
  });

  it('accepts an offer with the version on the screen, after confirmation', async () => {
    await show(claim({ status: 'OFFERED', version: 7, offer: { amount: '4200.00', currency: 'MYR' } }));
    expect(text(host)).toContain('MYR 4,200.00');
    const form = summary(host, 'Accept the offer').parentElement!.querySelector('form')!;
    form.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    backend.expectNone('/api/claims/claim-1/offer-decision');
    form.dispatchEvent(new Event('submit'));
    const request = backend.expectOne('/api/claims/claim-1/offer-decision');
    expect(request.request.body).toEqual({ expectedVersion: 7, accepted: true, reason: null });
  });

  it('sends only the answers that were typed', async () => {
    await show(claim({
      status: 'INFO_REQUESTED', version: 4,
      infoItems: [
        { itemId: 'i1', label: 'Police report', whyNeeded: 'Shows who was involved', answer: null },
        { itemId: 'i2', label: 'Photos', whyNeeded: 'Shows the damage', answer: null },
        { itemId: 'i3', label: 'Licence', whyNeeded: 'Confirms the driver', answer: 'D1234' },
      ],
    }));
    expect(text(host)).toContain('Shows who was involved');
    expect(text(host)).toContain('D1234');
    const form = section(host, 'Information we asked for').querySelector('form')!;
    expect(form.querySelectorAll('textarea').length).toBe(2);
    type(form, 'textarea', 'Report 99');
    form.dispatchEvent(new Event('submit'));
    const request = backend.expectOne('/api/claims/claim-1/info-responses');
    expect(request.request.body).toEqual({ expectedVersion: 4, answers: [{ itemId: 'i1', answer: 'Report 99' }] });
  });

  it('after a 409 and a reload keeps the text and uses the new version', async () => {
    await show(claim({ status: 'UNDER_REVIEW', version: 3 }));
    const details = () => summary(host, 'Withdraw this claim').parentElement!;
    const submit = async () => {
      details().querySelector('form')!.dispatchEvent(new Event('submit'));
      await fixture.whenStable();
    };
    type(details(), 'textarea', 'Repaired it myself');
    await submit();
    await submit();
    backend.expectOne('/api/claims/claim-1/withdrawal').flush({ title: 'Conflict', status: 409 }, { status: 409, statusText: 'x' });
    await fixture.whenStable();
    button(details(), 'Load the latest version').click();
    await answer(claim({ status: 'INFO_REQUESTED', version: 4 }));
    expect(details().querySelector('textarea')!.value).toBe('Repaired it myself');
    await submit();
    await submit();
    expect(backend.expectOne('/api/claims/claim-1/withdrawal').request.body).toEqual({ expectedVersion: 4, reason: 'Repaired it myself' });
  });

  it('keeps the text on screen when the reload shows the action is no longer possible', async () => {
    await show(claim({ status: 'OFFERED', version: 3, offer: { amount: '4200.00', currency: 'MYR' } }));
    const details = () => summary(host, 'Decline the offer').parentElement!;
    type(details(), 'textarea', 'Too low for the repair');
    details().querySelector('form')!.dispatchEvent(new Event('submit'));
    backend.expectOne('/api/claims/claim-1/offer-decision').flush({ title: 'Conflict', status: 409 }, { status: 409, statusText: 'x' });
    await fixture.whenStable();
    button(details(), 'Load the latest version').click();
    await answer(claim({ status: 'WITHDRAWN', version: 4 }));
    expect(details().querySelector('textarea')!.value).toBe('Too low for the repair');
    expect(button(details(), 'Decline').disabled).toBe(true);
  });

  it('says so when the claim cannot be found', async () => {
    await show(claim());
    fixture.componentRef.setInput('claimId', 'missing');
    await fixture.whenStable();
    backend.expectOne('/api/claims/missing').flush({ title: 'Not Found', status: 404, detail: 'Not found' }, { status: 404, statusText: 'x' });
    await fixture.whenStable();
    expect(text(host.querySelector('[role=alert]'))).toContain('Not found');
    expect(text(host)).not.toContain('CLM-MY-000001');
  });
});
