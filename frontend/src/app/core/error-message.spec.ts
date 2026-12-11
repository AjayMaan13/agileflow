import { HttpErrorResponse } from '@angular/common/http';
import { errorMessage } from './error-message';

describe('errorMessage', () => {
  const failure = (status: number, error: unknown) =>
    new HttpErrorResponse({ status, error, statusText: 'x' });

  it('uses the detail the API sent', () => {
    expect(errorMessage(failure(404, { detail: 'Board 9 not found' }))).toBe('Board 9 not found');
  });

  it('lists every invalid field', () => {
    const error = failure(400, {
      detail: 'Validation failed',
      errors: { name: 'must not be blank', email: 'bad' },
    });

    expect(errorMessage(error)).toBe('name: must not be blank, email: bad');
  });

  it('says so when the server cannot be reached', () => {
    expect(errorMessage(failure(0, null))).toBe('Cannot reach the server.');
  });

  it('falls back to a general message', () => {
    expect(errorMessage(failure(500, null))).toContain('Something went wrong');
    expect(errorMessage(new Error('boom'))).toContain('Something went wrong');
  });
});
