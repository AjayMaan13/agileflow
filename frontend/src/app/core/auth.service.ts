import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { Session } from './models';

export const SESSION_KEY = 'agileflow.session';

/**
 * Keeps the signed-in session. It lives in localStorage so a reload stays signed in;
 * the trade-off is that any script running on the page could read the token.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly session = signal<Session | null>(readStoredSession());

  readonly user = computed(() => this.session()?.user ?? null);

  /** The token, or null when signed out or expired. */
  token(): string | null {
    const session = this.session();
    return session && !isExpired(session) ? session.token : null;
  }

  login(email: string, password: string): Observable<Session> {
    return this.http
      .post<Session>('/api/auth/login', { email, password })
      .pipe(tap((session) => this.store(session)));
  }

  register(name: string, email: string, password: string): Observable<Session> {
    return this.http
      .post<Session>('/api/auth/register', { name, email, password })
      .pipe(tap((session) => this.store(session)));
  }

  logout(): void {
    localStorage.removeItem(SESSION_KEY);
    this.session.set(null);
  }

  private store(session: Session): void {
    localStorage.setItem(SESSION_KEY, JSON.stringify(session));
    this.session.set(session);
  }
}

function isExpired(session: Session): boolean {
  return Date.parse(session.expiresAt) <= Date.now();
}

function readStoredSession(): Session | null {
  try {
    const session: Session | null = JSON.parse(localStorage.getItem(SESSION_KEY) ?? 'null');
    return session && !isExpired(session) ? session : null;
  } catch {
    return null;
  }
}
