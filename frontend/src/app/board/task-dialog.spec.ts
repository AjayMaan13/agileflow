import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { TaskComment } from '../core/models';
import { testColumns, testTask } from '../testing';
import { TaskChange, TaskDialog } from './task-dialog';

describe('TaskDialog', () => {
  let fixture: ComponentFixture<TaskDialog>;
  let page: HTMLElement;
  let server: HttpTestingController;
  let saved: TaskChange[];

  const comment = (id: number, authorId: number): TaskComment => ({
    id,
    taskId: 100,
    authorId,
    authorName: `Author ${authorId}`,
    body: `Comment ${id}`,
    createdAt: '2026-12-10T12:00:00Z',
  });

  async function open(currentUserId = 1, isOwner = false): Promise<void> {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(TaskDialog);
    fixture.componentRef.setInput('task', {
      ...testTask(100, 10, 'Write docs'),
      description: 'Explain it',
    });
    fixture.componentRef.setInput('columns', testColumns());
    fixture.componentRef.setInput('currentUserId', currentUserId);
    fixture.componentRef.setInput('isOwner', isOwner);
    server = TestBed.inject(HttpTestingController);
    saved = [];
    fixture.componentInstance.saved.subscribe((change) => saved.push(change));
    page = fixture.nativeElement;
    fixture.detectChanges();
    server.expectOne('/api/tasks/100/comments').flush([comment(1, 1), comment(2, 2)]);
    await fixture.whenStable();
  }

  const field = (name: string) =>
    page.querySelector<HTMLInputElement>(`[formControlName="${name}"]`)!;

  function type(name: string, value: string): void {
    const control = field(name);
    control.value = value;
    control.dispatchEvent(new Event(control.tagName === 'SELECT' ? 'change' : 'input'));
  }

  async function submit(): Promise<void> {
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  afterEach(() => server.verify());

  it('starts with the task as it is', async () => {
    await open();

    expect(field('title').value).toBe('Write docs');
    expect(field('description').value).toBe('Explain it');
    expect(field('priority').value).toBe('MEDIUM');
  });

  it('saves trimmed text, a priority and a due date', async () => {
    await open();

    type('title', '  Write better docs ');
    type('priority', 'HIGH');
    type('dueDate', '2026-12-24');
    type('description', '   ');
    await submit();

    expect(saved).toEqual([
      {
        task: {
          title: 'Write better docs',
          description: null,
          priority: 'HIGH',
          dueDate: '2026-12-24',
        },
        columnId: 10,
      },
    ]);
  });

  it('refuses an empty title', async () => {
    await open();

    type('title', '   ');
    await submit();

    expect(saved).toEqual([]);
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('needs a title');
  });

  it('lets people delete only their own comments', async () => {
    await open(1, false);

    const deletable = page.querySelectorAll('.comments app-confirm-button');
    expect(deletable).toHaveLength(1);
  });

  it('lets the owner delete any comment', async () => {
    await open(1, true);

    expect(page.querySelectorAll('.comments app-confirm-button')).toHaveLength(2);
  });

  it('posts a comment and shows it', async () => {
    await open();
    const box = page.querySelector<HTMLTextAreaElement>('textarea[name="body"]')!;
    box.value = '  Ship it ';

    box.form!.dispatchEvent(new Event('submit', { cancelable: true }));
    const request = server.expectOne('/api/tasks/100/comments');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ body: 'Ship it' });
    request.flush(comment(3, 1));
    server
      .expectOne('/api/tasks/100/comments')
      .flush([comment(1, 1), comment(2, 2), comment(3, 1)]);
    await fixture.whenStable();

    expect(page.querySelectorAll('.comments li')).toHaveLength(3);
  });
});
