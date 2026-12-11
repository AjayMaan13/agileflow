import { CdkDragDrop, CdkDropList } from '@angular/cdk/drag-drop';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { Router, provideRouter } from '@angular/router';
import { SESSION_KEY } from '../core/auth.service';
import { BoardDetail, Column, Member, Task } from '../core/models';
import { testColumns, testSession } from '../testing';
import { BoardPage } from './board-page';

describe('BoardPage', () => {
  let fixture: ComponentFixture<BoardPage>;
  let page: HTMLElement;
  let server: HttpTestingController;

  const board = (): BoardDetail => ({
    id: 5,
    name: 'Roadmap',
    description: null,
    columns: testColumns(),
  });

  async function open(role: Member['role'] = 'OWNER'): Promise<void> {
    localStorage.setItem(SESSION_KEY, JSON.stringify(testSession()));
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(BoardPage);
    fixture.componentRef.setInput('boardId', '5');
    server = TestBed.inject(HttpTestingController);
    page = fixture.nativeElement;
    fixture.detectChanges();
    server.expectOne('/api/boards/5').flush(board());
    server
      .expectOne('/api/boards/5/members')
      .flush([{ userId: 1, email: 'ada@example.com', name: 'Ada', role }]);
    await fixture.whenStable();
  }

  /** Raises the same event the CDK raises when a card is dropped. */
  async function drop(taskId: number, fromColumn: number, toColumn: number, index: number) {
    const lists = fixture.debugElement.queryAll(By.css('ul.tasks'));
    const columns = testColumns();
    const from = columns.findIndex((column) => column.id === fromColumn);
    const to = columns.findIndex((column) => column.id === toColumn);
    const containers = lists.map((list) => list.injector.get(CdkDropList));
    lists[to].triggerEventHandler('cdkDropListDropped', {
      previousContainer: containers[from],
      container: containers[to],
      previousIndex: columns[from].tasks.findIndex((task) => task.id === taskId),
      currentIndex: index,
      item: { data: columns[from].tasks.find((task) => task.id === taskId) },
    } as unknown as CdkDragDrop<Column, Column, Task>);
    await fixture.whenStable();
  }

  const cards = (column: number) =>
    [
      ...page
        .querySelectorAll('ul.tasks')
        [column].querySelectorAll('.task-card > span:first-child'),
    ].map((card) => card.textContent?.trim());

  afterEach(() => {
    server.verify();
    localStorage.clear();
  });

  it('renders each column with its tasks', async () => {
    await open();

    expect(cards(0)).toEqual(['Task 100', 'Task 101']);
    expect(cards(1)).toEqual(['Task 102']);
  });

  it('moves a dropped card at once and saves the new place', async () => {
    await open();

    await drop(100, 10, 11, 0);

    expect(cards(1)).toEqual(['Task 100', 'Task 102']);
    const request = server.expectOne('/api/tasks/100/position');
    expect(request.request.body).toEqual({ columnId: 11, position: 0 });
    request.flush({});
    server.expectOne('/api/boards/5').flush(board());
  });

  it('sends quick moves one at a time, then reloads once', async () => {
    await open();

    await drop(100, 10, 11, 0);
    await drop(101, 10, 11, 0);

    const first = server.expectOne('/api/tasks/100/position');
    server.expectNone('/api/tasks/101/position');
    first.flush({});
    server.expectNone('/api/boards/5');
    server.expectOne('/api/tasks/101/position').flush({});
    server.expectOne('/api/boards/5').flush(board());
  });

  it('puts the card back and explains when saving fails', async () => {
    await open();

    await drop(100, 10, 11, 0);
    server
      .expectOne('/api/tasks/100/position')
      .flush({ detail: 'Task 100 not found' }, { status: 404, statusText: 'Not Found' });
    server.expectOne('/api/boards/5').flush(board());
    await fixture.whenStable();

    expect(cards(0)).toEqual(['Task 100', 'Task 101']);
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Task 100 not found');
  });

  it('hides owner controls from members', async () => {
    await open('MEMBER');

    expect(page.querySelector('.title-input')).toBeNull();
    expect(page.textContent).not.toContain('Delete board');
    expect(page.querySelector('h1')?.textContent).toContain('Roadmap');
  });

  // ---- helpers for changes that are saved and then re-read ----------------

  async function saved(url: string, method: string, body?: unknown): Promise<void> {
    const request = server.expectOne(url);
    expect(request.request.method).toBe(method);
    if (body !== undefined) {
      expect(request.request.body).toEqual(body);
    }
    request.flush({});
    server.expectOne('/api/boards/5').flush(board());
    await fixture.whenStable();
  }

  const column = (index: number) => page.querySelectorAll('section.column')[index] as HTMLElement;

  function submitText(form: HTMLFormElement, value: string): void {
    form.querySelector('input')!.value = value;
    form.dispatchEvent(new Event('submit', { cancelable: true }));
  }

  function changeText(input: HTMLInputElement, value: string): void {
    input.value = value;
    input.dispatchEvent(new Event('change'));
  }

  async function twoClicks(button: HTMLElement): Promise<void> {
    button.click();
    await fixture.whenStable();
    button.click();
    await fixture.whenStable();
  }

  async function openTask(): Promise<HTMLElement> {
    (page.querySelector('.task-card') as HTMLButtonElement).click();
    await fixture.whenStable();
    server.expectOne('/api/tasks/100/comments').flush([]);
    await fixture.whenStable();
    return page.querySelector<HTMLElement>('app-task-dialog')!;
  }

  // ---- adding and editing ---------------------------------------------------

  it('adds a task to the bottom of a column', async () => {
    await open();

    submitText(column(0).querySelector('form')!, '  Write tests ');

    await saved('/api/columns/10/tasks', 'POST', { title: 'Write tests' });
  });

  it('ignores an empty new task', async () => {
    await open();

    submitText(column(0).querySelector('form')!, '   ');

    server.expectNone('/api/columns/10/tasks');
  });

  it('adds a column', async () => {
    await open();

    submitText(page.querySelector('form.new-column') as HTMLFormElement, 'Review');

    await saved('/api/boards/5/columns', 'POST', { name: 'Review' });
  });

  it('renames a column, but puts the old name back if it is blanked', async () => {
    await open();
    const name = column(0).querySelector<HTMLInputElement>('.column-name')!;

    changeText(name, '   ');
    expect(name.value).toBe('To Do');
    server.expectNone('/api/columns/10');

    changeText(name, ' Backlog ');
    await saved('/api/columns/10', 'PUT', { name: 'Backlog' });
  });

  it('deletes a column after a second click', async () => {
    await open();

    await twoClicks(column(0).querySelector('.column-header app-confirm-button button')!);

    await saved('/api/columns/10', 'DELETE');
  });

  it('renames the board when you own it', async () => {
    await open();

    changeText(page.querySelector('.title-input')!, 'Launch plan');

    await saved('/api/boards/5', 'PUT', { name: 'Launch plan', description: null });
  });

  it('saves a reordered column where it was dropped', async () => {
    await open();
    const list = fixture.debugElement.query(By.css('.columns'));
    const container = list.injector.get(CdkDropList);

    list.triggerEventHandler('cdkDropListDropped', {
      previousContainer: container,
      container,
      previousIndex: 0,
      currentIndex: 1,
      item: { data: null },
    });
    await fixture.whenStable();

    expect(
      [...page.querySelectorAll<HTMLInputElement>('.column-name')].map((i) => i.value),
    ).toEqual(['Done', 'To Do']);
    await saved('/api/columns/10/position', 'PUT', { position: 1 });
  });

  // ---- the task dialog --------------------------------------------------------

  it('saves task edits and moves the task to the bottom of another column', async () => {
    await open();
    const dialog = await openTask();

    const title = dialog.querySelector<HTMLInputElement>('[formControlName="title"]')!;
    title.value = 'Renamed';
    title.dispatchEvent(new Event('input'));
    const select = dialog.querySelector<HTMLSelectElement>('[formControlName="columnId"]')!;
    select.value = [...select.options].find((option) => option.text === 'Done')!.value;
    select.dispatchEvent(new Event('change'));
    dialog.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(page.querySelector('app-task-dialog')).toBeNull();
    const update = server.expectOne('/api/tasks/100');
    expect(update.request.body).toMatchObject({ title: 'Renamed' });
    update.flush({});
    const move = server.expectOne('/api/tasks/100/position');
    expect(move.request.body).toEqual({ columnId: 11, position: 1 });
    move.flush({});
    server.expectOne('/api/boards/5').flush(board());
  });

  it('deletes a task from its dialog', async () => {
    await open();
    const dialog = await openTask();

    await twoClicks(dialog.querySelector('.actions app-confirm-button button')!);

    expect(page.querySelector('app-task-dialog')).toBeNull();
    await saved('/api/tasks/100', 'DELETE');
  });

  // ---- the board itself -------------------------------------------------------

  it('deletes the board and goes back to the list', async () => {
    await open();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    await twoClicks(page.querySelector('.board-header app-confirm-button button')!);

    const request = server.expectOne('/api/boards/5');
    expect(request.request.method).toBe('DELETE');
    request.flush(null);
    expect(navigate).toHaveBeenCalledWith('/boards');
  });

  it('adds a member by email and refreshes the list', async () => {
    await open();
    (page.querySelector('.board-header button.secondary') as HTMLButtonElement).click();
    await fixture.whenStable();

    submitText(page.querySelector('app-members-panel form') as HTMLFormElement, 'bob@example.com');

    const request = server.expectOne('/api/boards/5/members');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ email: 'bob@example.com' });
    request.flush({});
    server.expectOne('/api/boards/5/members').flush([]);
  });

  it('leaves the board when a member removes themselves', async () => {
    await open('MEMBER');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    (page.querySelector('.board-header button.secondary') as HTMLButtonElement).click();
    await fixture.whenStable();

    await twoClicks(page.querySelector('app-members-panel app-confirm-button button')!);

    const request = server.expectOne('/api/boards/5/members/1');
    expect(request.request.method).toBe('DELETE');
    request.flush(null);
    expect(navigate).toHaveBeenCalledWith('/boards');
  });

  it('shows an error instead of a board that cannot be loaded', async () => {
    localStorage.setItem(SESSION_KEY, JSON.stringify(testSession()));
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(BoardPage);
    fixture.componentRef.setInput('boardId', '5');
    server = TestBed.inject(HttpTestingController);
    fixture.detectChanges();

    server
      .expectOne('/api/boards/5')
      .flush({ detail: 'Board 5 not found' }, { status: 404, statusText: 'Not Found' });
    server
      .expectOne('/api/boards/5/members')
      .flush({ detail: 'Board 5 not found' }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('.lanes')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Board 5 not found');
  });
});
