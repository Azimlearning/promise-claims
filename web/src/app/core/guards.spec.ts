import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { login } from '../testing';
import { homeFor, roleGuard } from './guards';
import { Session } from './session';

@Component({ template: '' })
class Page {}

describe('roleGuard', () => {
  let router: Router;
  let session: Session;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'sign-in', component: Page },
          { path: 'claims', component: Page, canActivate: [roleGuard('CLAIMANT')] },
          { path: 'queue', component: Page, canActivate: [roleGuard('OFFICER')] },
          { path: 'approvals', component: Page, canActivate: [roleGuard('MANAGER')] },
        ]),
      ],
    });
    router = TestBed.inject(Router);
    session = TestBed.inject(Session);
  });

  it('sends a visitor to sign-in and remembers the page', async () => {
    await router.navigateByUrl('/queue?x=1');
    expect(router.parseUrl(router.url).queryParams['returnUrl']).toBe('/queue?x=1');
    expect(router.url.startsWith('/sign-in')).toBe(true);
  });

  it('lets the right role in', async () => {
    session.start(login('OFFICER'));
    await router.navigateByUrl('/queue');
    expect(router.url).toBe('/queue');
  });

  it.each([
    ['CLAIMANT', '/approvals', '/claims'],
    ['OFFICER', '/claims', '/queue'],
    ['MANAGER', '/queue', '/approvals'],
  ] as const)('sends a %s away from %s to their own home', async (role, asked, home) => {
    session.start(login(role));
    await router.navigateByUrl(asked);
    expect(router.url).toBe(home);
    expect(homeFor(role)).toBe(home);
  });

  it('closes again after sign-out', async () => {
    session.start(login('OFFICER'));
    session.end();
    await router.navigateByUrl('/queue');
    expect(router.url).toContain('/sign-in');
  });
});

describe('Session', () => {
  it('keeps the token in memory only', () => {
    const session = TestBed.inject(Session);
    session.start(login('OFFICER', { accessToken: 'secret-token' }));
    expect(session.token()).toBe('secret-token');
    expect(localStorage.length + sessionStorage.length).toBe(0);
    expect(document.cookie).toBe('');
  });
});
