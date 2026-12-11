import { CdkDragDrop, CdkDropList } from '@angular/cdk/drag-drop';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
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
});
