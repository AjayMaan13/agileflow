import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { BoardApi } from '../core/board-api.service';
import { errorMessage } from '../core/error-message';
import { Board } from '../core/models';

@Component({
  selector: 'app-board-list-page',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './board-list-page.html',
})
export class BoardListPage {
  private readonly api = inject(BoardApi);
  private readonly router = inject(Router);

  /** null while loading. */
  protected readonly boards = signal<Board[] | null>(null);
  protected readonly error = signal('');

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    description: ['', Validators.maxLength(1000)],
  });

  constructor() {
    this.api.listBoards().subscribe({
      next: (boards) => this.boards.set(boards),
      error: (error) => this.error.set(errorMessage(error)),
    });
  }

  protected create(): void {
    const { name, description } = this.form.getRawValue();
    if (!name.trim()) {
      this.error.set('Give the board a name.');
      return;
    }
    this.api.createBoard(name.trim(), description.trim() || null).subscribe({
      next: (board) => this.router.navigate(['/boards', board.id]),
      error: (error) => this.error.set(errorMessage(error)),
    });
  }
}
