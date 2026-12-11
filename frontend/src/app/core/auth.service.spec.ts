import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { testSession } from '../testing';
import { AuthService, SESSION_KEY } from './auth.service';

describe('AuthService', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
  });

  it('keeps the session after logging in', () => {
    const auth = TestBed.inject(AuthService);

    auth.login('ada@example.com', 'test-password-1').subscribe();
    TestBed.inject(HttpTestingController).expectOne('/api/auth/login').flush(testSession());

    expect(auth.token()).toBe('test-token');
    expect(auth.user()?.name).toBe('Ada');
    expect(localStorage.getItem(SESSION_KEY)).toContain('test-token');
  });

  it('ignores a stored session that has expired', () => {
    localStorage.setItem(SESSION_KEY, JSON.stringify(testSession(-1000)));

    expect(TestBed.inject(AuthService).token()).toBeNull();
  });

  it('ignores stored data that is not a session', () => {
    localStorage.setItem(SESSION_KEY, '{broken');

    expect(TestBed.inject(AuthService).token()).toBeNull();
  });

  it('forgets everything on logout', () => {
    localStorage.setItem(SESSION_KEY, JSON.stringify(testSession()));
    const auth = TestBed.inject(AuthService);

    auth.logout();

    expect(auth.token()).toBeNull();
    expect(localStorage.getItem(SESSION_KEY)).toBeNull();
  });
});
