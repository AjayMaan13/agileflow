import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { SESSION_KEY } from './core/auth.service';
import { testSession } from './testing';

describe('App', () => {
  afterEach(() => localStorage.clear());

  async function render(): Promise<HTMLElement> {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideRouter([])],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    return fixture.nativeElement;
  }

  it('shows no sign-out button when signed out', async () => {
    const page = await render();

    expect(page.textContent).toContain('AgileFlow');
    expect(page.querySelector('button')).toBeNull();
  });

  it('shows who is signed in', async () => {
    localStorage.setItem(SESSION_KEY, JSON.stringify(testSession()));

    const page = await render();

    expect(page.textContent).toContain('Ada');
    expect(page.querySelector('button')?.textContent).toContain('Sign out');
  });
});
