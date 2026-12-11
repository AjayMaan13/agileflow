import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { BoardListPage } from './board-list-page';

describe('BoardListPage', () => {
  let fixture: ComponentFixture<BoardListPage>;
  let page: HTMLElement;
  let server: HttpTestingController;

  async function open(boards: unknown[]): Promise<void> {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(BoardListPage);
    server = TestBed.inject(HttpTestingController);
    page = fixture.nativeElement;
    fixture.detectChanges();
    server.expectOne('/api/boards').flush(boards);
    await fixture.whenStable();
  }

  function fill(name: string, value: string): void {
    const field = page.querySelector<HTMLInputElement>(`[formControlName="${name}"]`)!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
  }

  afterEach(() => server.verify());

  it('lists the boards you belong to', async () => {
    await open([
      { id: 1, name: 'Roadmap', description: 'Q1 plans' },
      { id: 2, name: 'Bugs', description: null },
    ]);

    const names = [...page.querySelectorAll('.board-link strong')].map((el) => el.textContent);
    expect(names).toEqual(['Roadmap', 'Bugs']);
    expect(page.textContent).toContain('Q1 plans');
  });

  it('invites you to create the first board', async () => {
    await open([]);

    expect(page.textContent).toContain('No boards yet');
  });

  it('creates a board and opens it', async () => {
    await open([]);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    fill('name', '  Sprint 1 ');
    fill('description', '');
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    const request = server.expectOne('/api/boards');
    expect(request.request.body).toEqual({ name: 'Sprint 1', description: null });
    request.flush({ id: 7, name: 'Sprint 1', description: null });

    expect(navigate).toHaveBeenCalledWith(['/boards', 7]);
  });

  it('does not call the server for a blank name', async () => {
    await open([]);

    fill('name', '   ');
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    server.expectNone('/api/boards');
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('name');
  });

  it('shows why loading failed', async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(BoardListPage);
    server = TestBed.inject(HttpTestingController);
    fixture.detectChanges();

    server.expectOne('/api/boards').flush(null, { status: 0, statusText: 'Unknown' });
    await fixture.whenStable();

    expect(fixture.nativeElement.textContent).toContain('Cannot reach the server');
  });
});
