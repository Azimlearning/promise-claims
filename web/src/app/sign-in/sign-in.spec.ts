import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Session } from '../core/session';
import { login, text, type } from '../testing';
import { SignIn } from './sign-in';

describe('SignIn', () => {
  let fixture: ComponentFixture<SignIn>;
  let host: HTMLElement;
  let backend: HttpTestingController;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  async function signIn(returnUrl?: string) {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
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
});
