import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Claim, QueueItem, QueueKind } from '../core/api-types';
import { claim, section, summary, text, type } from '../testing';
import { Workspace } from './workspace';

describe('officer workspace', () => {
  let fixture: ComponentFixture<Workspace>;
  let host: HTMLElement;
  let backend: HttpTestingController;

  async function show(shown: Claim, kind: QueueKind | null) {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Workspace);
    fixture.componentRef.setInput('claimId', 'claim-1');
    host = fixture.nativeElement;
    await fixture.whenStable();
    backend.expectOne('/api/claims/claim-1').flush(shown);
    await flushQueue(shown, kind);
  }

  async function flushQueue(shown: Claim, kind: QueueKind | null) {
    const item = { claimId: 'claim-1', claimNumber: shown.claimNumber, version: shown.version, status: shown.status, line: shown.line, kind: kind!, reasons: ['Handles motor claims'], nextPromise: null } satisfies QueueItem;
    backend.expectOne('/api/queue').flush(kind ? [item] : []);
    await fixture.whenStable();
    backend.match('/api/claims/claim-1/timeline').forEach((r) => r.flush([]));
    await fixture.whenStable();
  }

  const titles = () => [...host.querySelectorAll('summary')].map((s) => s.textContent!.trim());
  const formOf = (title: string) => summary(host, title).parentElement!.querySelector('form')!;

  it('offers accept and decline, with the reasons, for a suggested claim', async () => {
    await show(claim({ status: 'REPORTED', officerName: null }), 'SUGGESTED');
    expect(titles()).toEqual(['Accept this claim', 'Decline this claim']);
    expect(text(host)).toContain('Handles motor claims');
  });

  it('offers only the actions allowed under review', async () => {
    await show(claim({ status: 'UNDER_REVIEW' }), 'MINE');
    expect(titles()).toEqual([
      'Ask the claimant for information', 'Confirm the documents are complete', 'Record the assessment', 'Make an offer',
      'Change the reserve', 'Send a status update', 'Reject the claim',
    ]);
  });

  it('offers payment after acceptance', async () => {
    await show(claim({ status: 'ACCEPTED' }), 'MINE');
    expect(titles()).toEqual(['Record the payment', 'Send a status update']);
  });

  it('is read only for a claim held by someone else', async () => {
    await show(claim({ status: 'UNDER_REVIEW' }), null);
    expect(titles()).toEqual([]);
    expect(text(host)).toContain('not in your queue');
  });

  it('sends the reserve with the version on the screen', async () => {
    await show(claim({ version: 5 }), 'MINE');
    const form = formOf('Change the reserve');
    type(form, 'input', '7000');
    type(form, 'textarea', 'Second quote');
    form.dispatchEvent(new Event('submit'));
    const request = backend.expectOne('/api/claims/claim-1/reserve');
    expect(request.request.body).toEqual({ expectedVersion: 5, amount: '7000.00', reason: 'Second quote' });
  });

  it('shows the claim as own, with its actions, once the queue says so after accepting', async () => {
    await show(claim({ status: 'REPORTED', version: 1 }), 'SUGGESTED');
    formOf('Accept this claim').dispatchEvent(new Event('submit'));
    const after = claim({ status: 'UNDER_REVIEW', version: 2 });
    const request = backend.expectOne('/api/claims/claim-1/assignment/acceptance');
    expect(request.request.body).toEqual({ expectedVersion: 1 });
    request.flush(after);
    await fixture.whenStable();
    await flushQueue(after, 'MINE');
    expect(titles()).toContain('Make an offer');
  });

  it('returns to the queue after declining', async () => {
    await show(claim({ status: 'REPORTED', version: 1 }), 'SUGGESTED');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const form = formOf('Decline this claim');
    type(form, 'textarea', 'On leave tomorrow');
    form.dispatchEvent(new Event('submit'));
    backend.expectOne('/api/claims/claim-1/assignment/decline').flush(claim({ status: 'REPORTED' }));
    expect(navigate).toHaveBeenCalledWith(['/queue']);
  });

  it('asks for information with a reason and every item explained', async () => {
    await show(claim({ version: 5 }), 'MINE');
    const form = formOf('Ask the claimant for information');
    type(form, 'textarea', 'Need more detail');
    const inputs = form.querySelectorAll('input');
    type(inputs[0], null, 'Police report');
    type(inputs[1], null, 'Shows who was involved');
    form.dispatchEvent(new Event('submit'));
    const request = backend.expectOne('/api/claims/claim-1/info-requests');
    expect(request.request.body).toEqual({
      expectedVersion: 5, reason: 'Need more detail', items: [{ label: 'Police report', whyNeeded: 'Shows who was involved' }],
    });
  });

  it('keeps the claim on screen when the queue cannot be read', async () => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Workspace);
    fixture.componentRef.setInput('claimId', 'claim-1');
    host = fixture.nativeElement;
    await fixture.whenStable();
    backend.expectOne('/api/claims/claim-1').flush(claim());
    backend.expectOne('/api/queue').flush(null, { status: 503, statusText: 'x' });
    await fixture.whenStable();
    expect(text(host)).toContain('CLM-MY-000001');
    expect(titles()).toEqual([]);
    expect(section(host, 'Actions').querySelector('[role=alert]')).not.toBeNull();
  });
});
