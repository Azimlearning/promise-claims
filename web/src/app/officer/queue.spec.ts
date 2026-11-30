import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { QueueItem, QueueKind } from '../core/api-types';
import { claimPromise, section, text } from '../testing';
import { Queue } from './queue';

describe('officer queue', () => {
  const item = (claimNumber: string, kind: QueueKind, change: Partial<QueueItem> = {}): QueueItem => ({
    claimId: claimNumber, claimNumber, version: 1, status: 'REPORTED', line: 'MOTOR', kind, reasons: [], nextPromise: null, ...change,
  });

  it('shows three parts, keeps the order of the API and gives the reasons', async () => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    const fixture = TestBed.createComponent(Queue);
    const host: HTMLElement = fixture.nativeElement;
    TestBed.inject(HttpTestingController).expectOne('/api/queue').flush([
      item('C-3', 'OPEN', { nextPromise: claimPromise({ overdue: true }) }),
      item('C-9', 'SUGGESTED', { reasons: ['Handles motor claims', 'Lowest workload'] }),
      item('C-1', 'OPEN'),
    ]);
    await fixture.whenStable();
    const links = [...section(host, 'Open').querySelectorAll('a')].map((a) => text(a));
    expect(links).toEqual(['C-3', 'C-1']);
    expect(text(section(host, 'Open'))).toContain('Overdue');
    expect(text(section(host, 'Suggested'))).toContain('Handles motor claims; Lowest workload');
    expect(text(section(host, 'Mine'))).toContain('You have no claims');
  });
});
