import { Component, computed, input, output } from '@angular/core';
import { Member } from '../core/models';
import { ConfirmButton } from '../shared/confirm-button';

@Component({
  selector: 'app-members-panel',
  imports: [ConfirmButton],
  template: `
    <section class="card members" aria-label="Board members">
      <ul>
        @for (member of members(); track member.userId) {
          <li>
            <span>
              <strong>{{ member.name }}</strong>
              <span class="muted">{{ member.email }}</span>
            </span>
            @if (member.role === 'OWNER') {
              <span class="badge">Owner</span>
            } @else if (member.userId === currentUserId()) {
              <app-confirm-button label="Leave board" (confirmed)="removed.emit(member.userId)" />
            } @else if (isOwner()) {
              <app-confirm-button label="Remove" (confirmed)="removed.emit(member.userId)" />
            }
          </li>
        }
      </ul>

      @if (isOwner()) {
        <form class="inline-form" (submit)="add($event)">
          <input name="email" type="email" placeholder="Add by email" aria-label="Member email" />
          <button type="submit">Add</button>
        </form>
      }
    </section>
  `,
})
export class MembersPanel {
  readonly members = input.required<Member[]>();
  readonly currentUserId = input.required<number>();
  readonly added = output<string>();
  readonly removed = output<number>();

  protected readonly isOwner = computed(() =>
    this.members().some((m) => m.userId === this.currentUserId() && m.role === 'OWNER'),
  );

  protected add(event: Event): void {
    event.preventDefault();
    const form = event.target as HTMLFormElement;
    const email = (form.elements.namedItem('email') as HTMLInputElement).value.trim();
    if (email) {
      this.added.emit(email);
      form.reset();
    }
  }
}
