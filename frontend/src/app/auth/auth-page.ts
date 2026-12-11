import { Component, computed, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { errorMessage } from '../core/error-message';

/** Sign-in and registration share one form; the route says which. */
@Component({
  selector: 'app-auth-page',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './auth-page.html',
})
export class AuthPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly mode = input<'login' | 'register'>('login');
  protected readonly registering = computed(() => this.mode() === 'register');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', Validators.maxLength(100)],
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  protected submit(): void {
    const { name, email, password } = this.form.getRawValue();
    const problem = this.problemWith(name, password);
    if (problem) {
      this.error.set(problem);
      return;
    }

    this.busy.set(true);
    this.error.set('');
    const request = this.registering()
      ? this.auth.register(name.trim(), email, password)
      : this.auth.login(email, password);
    request.subscribe({
      next: () => this.router.navigateByUrl('/boards'),
      error: (error) => {
        this.busy.set(false);
        this.error.set(errorMessage(error));
      },
    });
  }

  private problemWith(name: string, password: string): string {
    if (this.form.controls.email.invalid) {
      return 'Enter a valid email address.';
    }
    if (!password) {
      return 'Enter your password.';
    }
    if (this.registering() && !name.trim()) {
      return 'Enter your name.';
    }
    if (this.registering() && password.length < 8) {
      return 'Use at least 8 characters for the password.';
    }
    return '';
  }
}
