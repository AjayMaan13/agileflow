export interface User {
  id: number;
  email: string;
  name: string;
}

export interface Session {
  token: string;
  expiresAt: string;
  user: User;
}

export interface Board {
  id: number;
  name: string;
  description: string | null;
}

export type Priority = 'LOW' | 'MEDIUM' | 'HIGH';

export interface Task {
  id: number;
  columnId: number;
  title: string;
  description: string | null;
  priority: Priority;
  dueDate: string | null;
  position: number;
}

export interface TaskInput {
  title: string;
  description: string | null;
  priority: Priority;
  dueDate: string | null;
}

export interface Column {
  id: number;
  name: string;
  position: number;
  tasks: Task[];
}

export interface BoardDetail extends Board {
  columns: Column[];
}

export interface Member {
  userId: number;
  email: string;
  name: string;
  role: 'OWNER' | 'MEMBER';
}

export interface TaskComment {
  id: number;
  taskId: number;
  authorId: number;
  authorName: string;
  body: string;
  createdAt: string;
}
