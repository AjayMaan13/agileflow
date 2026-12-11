import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { testSession } from '../testing';
import { authInterceptor } from './auth.interceptor';
import { SESSION_KEY } from './auth.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let server: HttpTestingController;

  beforeEach(() => {
    localStorage.setItem(SESSION_KEY, JSON.stringify(testSession()));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    server = TestBed.inject(HttpTestingController);
  });

  afterEach(() => localStorage.clear());

  it('adds the token to API calls', () => {
    http.get('/api/boards').subscribe();

    const request = server.expectOne('/api/boards').request;
    expect(request.headers.get('Authorization')).toBe('Bearer test-token');
  });

  it('never sends the token to other hosts', () => {
    http.get('https://example.com/api/boards').subscribe();

    const request = server.expectOne('https://example.com/api/boards').request;
    expect(request.headers.has('Authorization')).toBe(false);
  });

  it('signs out and goes to login on 401', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    http.get('/api/boards').subscribe({ error: () => {} });

    server.expectOne('/api/boards').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(localStorage.getItem(SESSION_KEY)).toBeNull();
    expect(navigate).toHaveBeenCalledWith('/login');
  });

  it('leaves a failed login to the form', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl');
    http.post('/api/auth/login', {}).subscribe({ error: () => {} });

    server.expectOne('/api/auth/login').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(navigate).not.toHaveBeenCalled();
  });
});
