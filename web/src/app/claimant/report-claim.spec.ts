import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { button, claim, text, type } from '../testing';
import { ReportClaimPage } from './report-claim';

describe('ReportClaimPage', () => {
  let fixture: ComponentFixture<ReportClaimPage>;
  let host: HTMLElement;
  let backend: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    backend = TestBed.inject(HttpTestingController);
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(ReportClaimPage);
    host = fixture.nativeElement;
    backend.expectOne('/api/policies').flush([
      { policyId: 'policy-1', policyNumber: 'POL-MY-0001', line: 'MOTOR', market: 'MY', coverFrom: '2026-01-01', coverTo: '2027-12-31', limit: { amount: '80000.00', currency: 'MYR' } },
    ]);
    await fixture.whenStable();
    type(host, 'select', 'policy-1');
    type(host, 'input[type=date]', '2026-11-29');
    type(host, 'input[type=text]', 'Main road');
    type(host, 'textarea', 'A car hit the back of mine');
  });

  async function send(): Promise<TestRequest> {
    host.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    return backend.expectOne('/api/claims');
  }

  async function fail(request: TestRequest, status: number, code?: string) {
    if (status === 0) {
      request.error(new ProgressEvent('error'));
    } else {
      request.flush({ title: 'Problem', status, code }, { status, statusText: 'x' });
    }
    await fixture.whenStable();
  }

  const key = (request: TestRequest) => request.request.headers.get('Idempotency-Key')!;

  it('sends the report with a key of the length the contract asks for', async () => {
    const request = await send();
    expect(request.request.body).toEqual({
      policyId: 'policy-1', incidentDate: '2026-11-29', location: 'Main road', description: 'A car hit the back of mine',
    });
    expect(key(request).length).toBeGreaterThanOrEqual(8);
    expect(key(request).length).toBeLessThanOrEqual(64);
  });

  it.each([0, 500, 422])('keeps the same key when the first try ended with %s', async (status) => {
    const first = await send();
    await fail(first, status);
    const second = await send();
    expect(key(second)).toBe(key(first));
  });

  it('keeps the key when the text is edited after a lost answer, so one incident cannot become two claims', async () => {
    const first = await send();
    await fail(first, 0);
    type(host, 'textarea', 'A car hit the back of mine at a light');
    expect(key(await send())).toBe(key(first));
  });

  it('explains a key already used for an earlier version, and uses a new key only when asked', async () => {
    const first = await send();
    await fail(first, 422, 'IDEMPOTENCY_KEY_REUSED');
    expect(text(host)).toContain('already received');
    button(host, 'Report this as a separate claim').click();
    await fixture.whenStable();
    expect(key(await send())).not.toBe(key(first));
  });

  it('does not send twice while a report is running', async () => {
    await send();
    expect(button(host, 'Report').disabled).toBe(true);
    host.querySelector('form')!.dispatchEvent(new Event('submit'));
    backend.expectNone('/api/claims');
  });

  it('uses a different key on a new page', async () => {
    const first = key(await send());
    fixture.destroy();
    const other = TestBed.createComponent(ReportClaimPage);
    expect(other.componentInstance['idempotencyKey']).not.toBe(first);
  });

  it('opens the new claim', async () => {
    (await send()).flush(claim({ claimId: 'new-claim', status: 'REPORTED' }));
    expect(TestBed.inject(Router).navigate).toHaveBeenCalledWith(['/claims', 'new-claim']);
  });
});
