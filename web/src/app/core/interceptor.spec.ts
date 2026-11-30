import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { login } from '../testing';
import { apiInterceptor } from './interceptor';
import { Session } from './session';

describe('apiInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let session: Session;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    session = TestBed.inject(Session);
  });

  afterEach(() => backend.verify());

  it('adds the token and a correlation id in the format the server accepts', () => {
    session.start(login('OFFICER', { accessToken: 'abc' }));
    http.get('/api/queue').subscribe();
    const headers = backend.expectOne('/api/queue').request.headers;
    expect(headers.get('Authorization')).toBe('Bearer abc');
    expect(headers.get('X-Correlation-Id')).toMatch(/^[A-Za-z0-9-]{8,64}$/);
  });

  it('uses a new correlation id for each request', () => {
    http.get('/api/a').subscribe();
    http.get('/api/b').subscribe();
    const id = (url: string) => backend.expectOne(url).request.headers.get('X-Correlation-Id');
    expect(id('/api/a')).not.toBe(id('/api/b'));
  });

  it('never sends the token to another address, or to sign-in', () => {
    session.start(login('OFFICER'));
    http.get('https://elsewhere.test/api/x').subscribe();
    http.post('/api/auth/login', {}).subscribe();
    const outside = backend.expectOne('https://elsewhere.test/api/x').request.headers;
    expect(outside.has('Authorization')).toBe(false);
    expect(outside.has('X-Correlation-Id')).toBe(false);
    expect(backend.expectOne('/api/auth/login').request.headers.has('Authorization')).toBe(false);
  });

  it('signs out and opens sign-in on 401, and still reports the error', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    session.start(login('OFFICER'));
    let status = 0;
    http.get('/api/queue').subscribe({ error: (e) => (status = e.status) });
    backend.expectOne('/api/queue').flush({ title: 'Not signed in', status: 401 }, { status: 401, statusText: 'x' });
    expect(session.user()).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/sign-in'], { queryParams: { returnUrl: '/', expired: true } });
    expect(status).toBe(401);
  });

  it('ignores a 401 that belongs to an earlier session', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    session.start(login('OFFICER', { accessToken: 'old' }));
    http.get('/api/queue').subscribe({ error: () => undefined });
    session.start(login('MANAGER', { accessToken: 'new' }));
    backend.expectOne('/api/queue').flush(null, { status: 401, statusText: 'x' });
    expect(session.user()?.role).toBe('MANAGER');
    expect(navigate).not.toHaveBeenCalled();
  });

  it('leaves a wrong password to the sign-in page', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    http.post('/api/auth/login', {}).subscribe({ error: () => undefined });
    backend.expectOne('/api/auth/login').flush(null, { status: 401, statusText: 'x' });
    expect(navigate).not.toHaveBeenCalled();
  });

  it('does not sign out on 403', () => {
    session.start(login('OFFICER'));
    http.get('/api/approvals').subscribe({ error: () => undefined });
    backend.expectOne('/api/approvals').flush(null, { status: 403, statusText: 'x' });
    expect(session.user()).not.toBeNull();
  });
});
