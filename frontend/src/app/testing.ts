import { Column, Session, Task } from './core/models';

export function testSession(expiresInMs = 60_000): Session {
  return {
    token: 'test-token',
    expiresAt: new Date(Date.now() + expiresInMs).toISOString(),
    user: { id: 1, email: 'ada@example.com', name: 'Ada' },
  };
}

export function testTask(id: number, columnId: number, title = `Task ${id}`): Task {
  return {
    id,
    columnId,
    title,
    description: null,
    priority: 'MEDIUM',
    dueDate: null,
    position: 0,
  };
}

export function testColumns(): Column[] {
  return [
    { id: 10, name: 'To Do', position: 0, tasks: [testTask(100, 10), testTask(101, 10)] },
    { id: 11, name: 'Done', position: 1, tasks: [testTask(102, 11)] },
  ];
}
