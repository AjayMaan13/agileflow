import { HttpErrorResponse } from '@angular/common/http';

/** Turns an API problem detail into one sentence for the user. */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'Cannot reach the server.';
    }
    const fields: Record<string, string> | undefined = error.error?.errors;
    if (fields) {
      return Object.entries(fields)
        .map(([field, message]) => `${field}: ${message}`)
        .join(', ');
    }
    if (typeof error.error?.detail === 'string') {
      return error.error.detail;
    }
  }
  return 'Something went wrong. Please try again.';
}
