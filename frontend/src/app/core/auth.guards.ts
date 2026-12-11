import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

export const signedIn: CanActivateFn = () =>
  inject(AuthService).token() ? true : inject(Router).parseUrl('/login');

export const signedOut: CanActivateFn = () =>
  inject(AuthService).token() ? inject(Router).parseUrl('/boards') : true;
