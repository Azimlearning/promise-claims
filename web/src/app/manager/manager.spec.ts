import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Type } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Approval, Officer } from '../core/api-types';
import { button, claim, section, text, type } from '../testing';
import { Approvals } from './approvals';
import { Figures } from './figures';
import { ManagerClaim } from './manager-claim';

let host: HTMLElement;
let backend: HttpTestingController;

async function create<T>(component: Type<T>, inputs: Record<string, unknown> = {}): Promise<ComponentFixture<T>> {
  TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
  backend = TestBed.inject(HttpTestingController);
  const fixture = TestBed.createComponent(component);
  for (const [name, value] of Object.entries(inputs)) {
    fixture.componentRef.setInput(name, value);
  }
  host = fixture.nativeElement;
  await fixture.whenStable();
  return fixture;
}

describe('figures', () => {
  const exposure = {
    asOf: '2026-12-01T02:00:00Z',
    rows: [
      { market: 'MY', line: 'MOTOR', currency: 'MYR', openClaims: 2, exposure: '9200.00' },
      { market: 'MY', line: 'MOTOR', currency: 'SGD', openClaims: 1, exposure: '1000.00' },
    ],
  };

  it('shows one row per line and currency, when it was true, and no total across currencies', async () => {
    const fixture = await create(Figures);
    backend.expectOne('/api/insights/exposure').flush(exposure);
    await fixture.whenStable();
    const shown = text(section(host, 'Exposure'));
    expect(shown).toContain('9,200.00');
    expect(shown).toContain('1,000.00');
    expect(shown).toContain('As of 1 Dec 2026');
    expect(section(host, 'Exposure').querySelectorAll('tbody tr').length).toBe(2);
    expect(shown.toLowerCase()).not.toContain('total');
    expect(shown).not.toContain('10,200');
  });

  it('says clearly that Insights is unavailable and that claims still work', async () => {
    const fixture = await create(Figures);
    backend.expectOne('/api/insights/exposure').error(new ProgressEvent('error'));
    backend.expectOne('/api/insights/workload').flush('proxy error', { status: 500, statusText: 'x' });
    backend.expectOne('/api/insights/promises-at-risk?withinDays=3').flush({ asOf: null, rows: [] });
    await fixture.whenStable();
    for (const title of ['Exposure', 'Workload']) {
      expect(text(section(host, title))).toContain('unavailable');
      expect(text(section(host, title))).toContain('still work');
    }
    expect(text(section(host, 'Promises at risk'))).not.toContain('unavailable');
    expect(text(section(host, 'Promises at risk'))).toContain('No events received yet');
    button(section(host, 'Exposure'), 'Try again').click();
    backend.expectOne('/api/insights/exposure').flush(exposure);
    await fixture.whenStable();
    expect(text(section(host, 'Exposure'))).toContain('9,200.00');
  });

  it('shows the problem detail, not "unavailable", when Insights refuses', async () => {
    const fixture = await create(Figures);
    backend.expectOne('/api/insights/exposure').flush({ title: 'Your role may not do this', status: 403 }, { status: 403, statusText: 'x' });
    await fixture.whenStable();
    expect(text(section(host, 'Exposure'))).toContain('Your role may not do this');
    expect(text(section(host, 'Exposure'))).not.toContain('unavailable');
  });

  it('shows the missed promises for each officer next to the overdue ones (D-24)', async () => {
    const fixture = await create(Figures);
    backend.expectOne('/api/insights/workload').flush({
      asOf: '2026-12-01T02:00:00Z',
      rows: [{ officerId: 'officer-1', openClaims: 4, overduePromises: 1, missedPromises: 7, stageRestarts: 2 }],
    });
    await fixture.whenStable();
    const workload = section(host, 'Workload');
    const headings = [...workload.querySelectorAll('thead th')].map((th) => text(th));
    expect(headings).toContain('Missed promises');
    const cells = [...workload.querySelectorAll('tbody tr td')].map((td) => text(td));
    expect(cells[headings.indexOf('Missed promises') - 1]).toBe('7');
  });

  it('asks for promises at risk within the chosen days, and refuses more than 60', async () => {
    const fixture = await create(Figures);
    backend.expectOne('/api/insights/promises-at-risk?withinDays=3');
    const risk = section(host, 'Promises at risk');
    type(risk, 'input', '7');
    risk.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    backend.expectOne('/api/insights/promises-at-risk?withinDays=7');
    for (const bad of ['61', '-1', '2.5', '']) {
      type(risk, 'input', bad);
      risk.querySelector('form')!.dispatchEvent(new Event('submit'));
    }
    await fixture.whenStable();
    backend.expectNone((r) => r.url.includes('promises-at-risk'));
    expect(text(risk)).toContain('0 to 60');
  });
});

describe('approvals', () => {
  const approval: Approval = {
    approvalId: 'a1', claimId: 'claim-1', claimNumber: 'CLM-MY-000001', claimVersion: 6, subject: 'SETTLEMENT',
    amount: { amount: '25000.00', currency: 'MYR' }, requestedBy: 'Omar', requestedAt: '2026-12-01T02:00:00Z', reason: 'Total loss',
  };
  const form = (title: string) =>
    [...host.querySelectorAll('summary')].find((s) => s.textContent!.includes(title))!.parentElement!.querySelector('form')!;

  it('refuses with a reason and the version on the screen', async () => {
    const fixture = await create(Approvals);
    backend.expectOne('/api/approvals').flush([approval]);
    await fixture.whenStable();
    expect(text(host)).toContain('MYR 25,000.00');
    form('Refuse').dispatchEvent(new Event('submit'));
    backend.expectNone('/api/approvals/a1/decision');
    type(form('Refuse'), 'textarea', 'Quote is missing');
    form('Refuse').dispatchEvent(new Event('submit'));
    const request = backend.expectOne('/api/approvals/a1/decision');
    expect(request.request.body).toEqual({ expectedVersion: 6, approved: false, reason: 'Quote is missing' });
    request.flush(claim());
    await fixture.whenStable();
    backend.expectOne('/api/approvals').flush([]);
    await fixture.whenStable();
    expect(text(host)).toContain('Nothing is waiting');
  });

  it('after a 409 keeps the text even if another manager already decided', async () => {
    const fixture = await create(Approvals);
    backend.expectOne('/api/approvals').flush([approval]);
    await fixture.whenStable();
    type(form('Refuse'), 'textarea', 'Quote is missing');
    form('Refuse').dispatchEvent(new Event('submit'));
    backend.expectOne('/api/approvals/a1/decision').flush({ title: 'Conflict', status: 409 }, { status: 409, statusText: 'x' });
    await fixture.whenStable();
    button(host, 'Load the latest version').click();
    backend.expectOne('/api/approvals').flush([]);
    await fixture.whenStable();
    expect(form('Refuse').querySelector('textarea')!.value).toBe('Quote is missing');
    expect(button(form('Refuse'), 'Refuse').disabled).toBe(true);
  });
});

describe('reassignment', () => {
  const officers: Officer[] = [
    { officerId: '00000000-0000-0000-0000-000000000002', displayName: 'Omar', lines: ['MOTOR'], authorityLimit: { amount: '20000.00', currency: 'MYR' } },
    { officerId: '00000000-0000-0000-0000-000000000003', displayName: 'Siti', lines: ['MOTOR', 'PROPERTY'], authorityLimit: { amount: '50000.00', currency: 'MYR' } },
  ];

  async function open() {
    const fixture = await create(ManagerClaim, { claimId: 'claim-1' });
    backend.expectOne('/api/claims/claim-1').flush(claim({ version: 4 }));
    await fixture.whenStable();
    return fixture;
  }

  it('picks an officer by name, lines and limit from the officer list, not by typing an id', async () => {
    const fixture = await open();
    backend.expectOne('/api/officers').flush(officers);
    await fixture.whenStable();
    backend.expectNone('/api/insights/workload');
    const part = section(host, 'Reassign');
    expect(part.querySelector('input')).toBeNull();
    const choices = [...part.querySelectorAll('option')].map((o) => text(o));
    expect(choices).toContain('Siti: Motor and Property, limit MYR 50,000.00');
    expect(text(part.querySelector('label[for=officer]'))).toBe('New officer');

    part.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    backend.expectNone('/api/claims/claim-1/reassignment');
    expect(text(part)).toContain('Choose an officer.');

    type(part, 'select', officers[1].officerId);
    type(part, 'textarea', 'On leave');
    part.querySelector('form')!.dispatchEvent(new Event('submit'));
    expect(backend.expectOne('/api/claims/claim-1/reassignment').request.body).toEqual({
      expectedVersion: 4, officerId: officers[1].officerId, reason: 'On leave',
    });
  });

  it('says when the officer list cannot be loaded, and loads it again on request', async () => {
    const fixture = await open();
    backend.expectOne('/api/officers').error(new ProgressEvent('error'));
    await fixture.whenStable();
    const part = section(host, 'Reassign');
    expect(text(part)).toContain('cannot be reached');
    expect(button(part, 'Reassign').disabled).toBe(true);
    button(part, 'Try again').click();
    backend.expectOne('/api/officers').flush(officers);
    await fixture.whenStable();
    expect(button(part, 'Reassign').disabled).toBe(false);
  });

  it('says so when the market has no officers', async () => {
    const fixture = await open();
    backend.expectOne('/api/officers').flush([]);
    await fixture.whenStable();
    expect(text(section(host, 'Reassign'))).toContain('No officers in your market');
  });

  it('is not offered on a closed claim', async () => {
    const fixture = await create(ManagerClaim, { claimId: 'claim-1' });
    backend.expectOne('/api/claims/claim-1').flush(claim({ status: 'REJECTED' }));
    await fixture.whenStable();
    expect(host.querySelector('form')).toBeNull();
  });
});
