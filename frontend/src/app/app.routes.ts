import { Routes } from '@angular/router';
import { signedIn, signedOut } from './core/auth.guards';

export const routes: Routes = [
  {
    path: 'login',
    title: 'Sign in · AgileFlow',
    canActivate: [signedOut],
    data: { mode: 'login' },
    loadComponent: () => import('./auth/auth-page').then((m) => m.AuthPage),
  },
  {
    path: 'register',
    title: 'Create account · AgileFlow',
    canActivate: [signedOut],
    data: { mode: 'register' },
    loadComponent: () => import('./auth/auth-page').then((m) => m.AuthPage),
  },
  {
    path: 'boards',
    title: 'Boards · AgileFlow',
    canActivate: [signedIn],
    loadComponent: () => import('./boards/board-list-page').then((m) => m.BoardListPage),
  },
  {
    path: 'boards/:boardId',
    title: 'Board · AgileFlow',
    canActivate: [signedIn],
    loadComponent: () => import('./board/board-page').then((m) => m.BoardPage),
  },
  { path: '**', redirectTo: 'boards' },
];
