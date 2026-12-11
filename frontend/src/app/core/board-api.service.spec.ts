import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Observable } from 'rxjs';
import { BoardApi } from './board-api.service';

/** Each call must hit the URL and method the backend serves. */
describe('BoardApi', () => {
  const task = { title: 'T', description: null, priority: 'LOW' as const, dueDate: null };

  const calls: [string, (api: BoardApi) => Observable<unknown>, string, string, unknown?][] = [
    ['listBoards', (a) => a.listBoards(), 'GET', '/api/boards'],
    [
      'createBoard',
      (a) => a.createBoard('B', null),
      'POST',
      '/api/boards',
      { name: 'B', description: null },
    ],
    ['getBoard', (a) => a.getBoard(5), 'GET', '/api/boards/5'],
    [
      'updateBoard',
      (a) => a.updateBoard(5, 'B', 'D'),
      'PUT',
      '/api/boards/5',
      { name: 'B', description: 'D' },
    ],
    ['deleteBoard', (a) => a.deleteBoard(5), 'DELETE', '/api/boards/5'],
    ['createColumn', (a) => a.createColumn(5, 'C'), 'POST', '/api/boards/5/columns', { name: 'C' }],
    ['renameColumn', (a) => a.renameColumn(6, 'C'), 'PUT', '/api/columns/6', { name: 'C' }],
    ['moveColumn', (a) => a.moveColumn(6, 2), 'PUT', '/api/columns/6/position', { position: 2 }],
    ['deleteColumn', (a) => a.deleteColumn(6), 'DELETE', '/api/columns/6'],
    ['createTask', (a) => a.createTask(6, 'T'), 'POST', '/api/columns/6/tasks', { title: 'T' }],
    ['updateTask', (a) => a.updateTask(7, task), 'PUT', '/api/tasks/7', task],
    [
      'moveTask',
      (a) => a.moveTask(7, 6, 1),
      'PUT',
      '/api/tasks/7/position',
      { columnId: 6, position: 1 },
    ],
    ['deleteTask', (a) => a.deleteTask(7), 'DELETE', '/api/tasks/7'],
    ['listMembers', (a) => a.listMembers(5), 'GET', '/api/boards/5/members'],
    [
      'addMember',
      (a) => a.addMember(5, 'a@b.c'),
      'POST',
      '/api/boards/5/members',
      { email: 'a@b.c' },
    ],
    ['removeMember', (a) => a.removeMember(5, 9), 'DELETE', '/api/boards/5/members/9'],
    ['listComments', (a) => a.listComments(7), 'GET', '/api/tasks/7/comments'],
    ['addComment', (a) => a.addComment(7, 'Hi'), 'POST', '/api/tasks/7/comments', { body: 'Hi' }],
    ['deleteComment', (a) => a.deleteComment(8), 'DELETE', '/api/comments/8'],
  ];

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
  });

  it.each(calls)('%s', (_name, call, method, url, body) => {
    call(TestBed.inject(BoardApi)).subscribe();

    const request = TestBed.inject(HttpTestingController).expectOne(url);
    expect(request.request.method).toBe(method);
    if (body !== undefined) {
      expect(request.request.body).toEqual(body);
    }
  });
});
