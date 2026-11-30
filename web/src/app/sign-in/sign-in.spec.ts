import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { CLOCK, formatInstant } from '../core/clock';
import { Session } from '../core/session';
import { login, text, type } from '../testing';
import { SignIn } from './sign-in';

describe('SignIn', () => {
  let fixture: ComponentFixture<SignIn>;
  let host: HTMLElement;
  let backend: HttpTestingController;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  async function signIn(returnUrl?: string) {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: CLOCK, useValue: () => new Date('2026-12-01T02:00:00Z') },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    navigateByUrl = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture = TestBed.createComponent(SignIn);
    fixture.componentRef.setInput('returnUrl', returnUrl);
    host = fixture.nativeElement;
    await fixture.whenStable();
    type(host, '#username', 'omar');
    type(host, '#password', 'secret');
    host.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    return backend.expectOne('/api/auth/login');
  }

  it('starts the session and opens the home of the role', async () => {
    const request = await signIn();
    expect(request.request.body).toEqual({ username: 'omar', password: 'secret' });
    request.flush(login('OFFICER'));
    expect(TestBed.inject(Session).user()?.role).toBe('OFFICER');
    expect(navigateByUrl).toHaveBeenCalledWith('/queue');
  });

  it('returns to the page that was asked for', async () => {
    (await signIn('/queue/claim-1')).flush(login('OFFICER'));
    expect(navigateByUrl).toHaveBeenCalledWith('/queue/claim-1');
  });

  it.each(['https://elsewhere.test', '//elsewhere.test', '/sign-in?returnUrl=/sign-in'])('never follows %s', async (url) => {
    (await signIn(url)).flush(login('OFFICER'));
    expect(navigateByUrl).toHaveBeenCalledWith('/queue');
  });

  it('shows why sign-in failed', async () => {
    (await signIn()).flush({ title: 'Unauthorized', status: 401, detail: 'Wrong username or password' }, { status: 401, statusText: 'x' });
    await fixture.whenStable();
    expect(text(host.querySelector('[role=alert]'))).toContain('Wrong username or password');
    expect(TestBed.inject(Session).user()).toBeNull();
  });

  it('after too many failed attempts says from when to try again, in seconds (429, Retry-After)', async () => {
    (await signIn()).flush(
      { title: 'Too many sign-in attempts', status: 429, detail: 'Wait before trying again' },
      { status: 429, statusText: 'x', headers: { 'Retry-After': '120' } },
    );
    await fixture.whenStable();
    expect(text(host.querySelector('[role=alert]'))).toContain('Wait before trying again');
    expect(text(host)).toContain(`Try again after ${formatInstant('2026-12-01T02:02:00Z')}`);
    expect(TestBed.inject(Session).user()).toBeNull();
  });

  it('also reads Retry-After as a date', async () => {
    (await signIn()).flush(
      { title: 'Too many sign-in attempts', status: 429 },
      { status: 429, statusText: 'x', headers: { 'Retry-After': 'Tue, 01 Dec 2026 02:05:00 GMT' } },
    );
    await fixture.whenStable();
    expect(text(host)).toContain(`Try again after ${formatInstant('2026-12-01T02:05:00Z')}`);
  });

  it('forgets the wait once a later attempt gets a different answer', async () => {
    (await signIn()).flush({ title: 'Too many', status: 429 }, { status: 429, statusText: 'x', headers: { 'Retry-After': '60' } });
    await fixture.whenStable();
    host.querySelector('form')!.dispatchEvent(new Event('submit'));
    backend.expectOne('/api/auth/login').flush({ title: 'Unauthorized', status: 401 }, { status: 401, statusText: 'x' });
    await fixture.whenStable();
    expect(text(host)).not.toContain('Try again after');
  });
});
