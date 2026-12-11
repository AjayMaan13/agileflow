import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot, provideRouter } from '@angular/router';
import { testSession } from '../testing';
import { signedIn, signedOut } from './auth.guards';
import { SESSION_KEY } from './auth.service';

describe('auth guards', () => {
  const route = {} as ActivatedRouteSnapshot;
  const state = {} as RouterStateSnapshot;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideRouter([])] });
  });

  const run = (guard: typeof signedIn) =>
    String(TestBed.runInInjectionContext(() => guard(route, state)));

  it('sends visitors to login', () => {
    expect(run(signedIn)).toBe('/login');
    expect(run(signedOut)).toBe('true');
  });

  it('sends signed-in users to their boards', () => {
    localStorage.setItem(SESSION_KEY, JSON.stringify(testSession()));

    expect(run(signedIn)).toBe('true');
    expect(run(signedOut)).toBe('/boards');
  });
});
