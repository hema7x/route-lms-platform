import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Session, bearer } from './session';

const KEY = 'route-lms-session';
const settle = () => new Promise((resolve) => setTimeout(resolve));

describe('bearer', () => {
  let http: HttpClient;
  let server: HttpTestingController;

  beforeEach(() => {
    localStorage.setItem(KEY, JSON.stringify({ access: 'old', refresh: 'r' }));
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([bearer])), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpClient);
    server = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    server.verify();
    localStorage.clear();
  });

  const unauthorized = { status: 401, statusText: 'Unauthorized' };

  it('renews the token once for several requests and repeats them', async () => {
    const seen: unknown[] = [];
    http.get('/api/v1/a').subscribe((value) => seen.push(value));
    http.get('/api/v1/b').subscribe((value) => seen.push(value));
    for (const path of ['a', 'b']) {
      const request = server.expectOne('/api/v1/' + path);
      expect(request.request.headers.get('Authorization')).toBe('Bearer old');
      request.flush(null, unauthorized);
    }
    server.expectOne('/api/v1/auth/refresh').flush({ accessToken: 'new', expiresIn: 900 });
    await settle();
    for (const path of ['a', 'b']) {
      const request = server.expectOne('/api/v1/' + path);
      expect(request.request.headers.get('Authorization')).toBe('Bearer new');
      request.flush(path);
    }
    expect(seen).toEqual(['a', 'b']);
  });

  it('ends the session when the refresh token is refused', async () => {
    let status = 0;
    http.get('/api/v1/a').subscribe({ error: (error) => (status = error.status) });
    server.expectOne('/api/v1/a').flush(null, unauthorized);
    server.expectOne('/api/v1/auth/refresh').flush(null, unauthorized);
    await settle();
    expect(status).toBe(401);
    expect(TestBed.inject(Session).token).toBeUndefined();
    expect(localStorage.getItem(KEY)).toBeNull();
  });
});
