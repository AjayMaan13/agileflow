import { Component, input, output, signal } from '@angular/core';

/** A delete button that needs a second click. */
@Component({
  selector: 'app-confirm-button',
  template: `
    <button
      type="button"
      class="danger"
      [attr.aria-label]="armed() ? confirmLabel() : (ariaLabel() ?? label())"
      (click)="press()"
      (blur)="armed.set(false)"
      (mouseleave)="armed.set(false)"
    >
      {{ armed() ? confirmLabel() : label() }}
    </button>
  `,
})
export class ConfirmButton {
  readonly label = input.required<string>();
  readonly confirmLabel = input('Confirm?');
  readonly ariaLabel = input<string>();
  readonly confirmed = output<void>();
  protected readonly armed = signal(false);

  protected press(): void {
    if (this.armed()) {
      this.confirmed.emit();
    }
    this.armed.update((armed) => !armed);
  }
}
