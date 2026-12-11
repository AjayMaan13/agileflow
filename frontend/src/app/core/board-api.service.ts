import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Board, BoardDetail, Member, Task, TaskComment, TaskInput } from './models';

@Injectable({ providedIn: 'root' })
export class BoardApi {
  private readonly http = inject(HttpClient);

  listBoards() {
    return this.http.get<Board[]>('/api/boards');
  }

  createBoard(name: string, description: string | null) {
    return this.http.post<Board>('/api/boards', { name, description });
  }

  getBoard(boardId: number) {
    return this.http.get<BoardDetail>(`/api/boards/${boardId}`);
  }

  updateBoard(boardId: number, name: string, description: string | null) {
    return this.http.put<Board>(`/api/boards/${boardId}`, { name, description });
  }

  deleteBoard(boardId: number) {
    return this.http.delete<void>(`/api/boards/${boardId}`);
  }

  createColumn(boardId: number, name: string) {
    return this.http.post(`/api/boards/${boardId}/columns`, { name });
  }

  renameColumn(columnId: number, name: string) {
    return this.http.put(`/api/columns/${columnId}`, { name });
  }

  moveColumn(columnId: number, position: number) {
    return this.http.put(`/api/columns/${columnId}/position`, { position });
  }

  deleteColumn(columnId: number) {
    return this.http.delete<void>(`/api/columns/${columnId}`);
  }

  createTask(columnId: number, title: string) {
    return this.http.post<Task>(`/api/columns/${columnId}/tasks`, { title });
  }

  updateTask(taskId: number, task: TaskInput) {
    return this.http.put<Task>(`/api/tasks/${taskId}`, task);
  }

  moveTask(taskId: number, columnId: number, position: number) {
    return this.http.put<Task>(`/api/tasks/${taskId}/position`, { columnId, position });
  }

  deleteTask(taskId: number) {
    return this.http.delete<void>(`/api/tasks/${taskId}`);
  }

  listMembers(boardId: number) {
    return this.http.get<Member[]>(`/api/boards/${boardId}/members`);
  }

  addMember(boardId: number, email: string) {
    return this.http.post<Member>(`/api/boards/${boardId}/members`, { email });
  }

  removeMember(boardId: number, userId: number) {
    return this.http.delete<void>(`/api/boards/${boardId}/members/${userId}`);
  }

  listComments(taskId: number) {
    return this.http.get<TaskComment[]>(`/api/tasks/${taskId}/comments`);
  }

  addComment(taskId: number, body: string) {
    return this.http.post<TaskComment>(`/api/tasks/${taskId}/comments`, { body });
  }

  deleteComment(commentId: number) {
    return this.http.delete<void>(`/api/comments/${commentId}`);
  }
}
