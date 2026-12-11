import { DatePipe } from '@angular/common';
import {
  AfterViewInit,
  Component,
  ElementRef,
  OnInit,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { BoardApi } from '../core/board-api.service';
import { errorMessage } from '../core/error-message';
import { Column, Priority, Task, TaskComment, TaskInput } from '../core/models';
import { ConfirmButton } from '../shared/confirm-button';

export interface TaskChange {
  task: TaskInput;
  columnId: number;
}

/**
 * Edit a task and discuss it. The column picker is also the keyboard-friendly way to
 * move a task, since drag and drop needs a pointer.
 */
@Component({
  selector: 'app-task-dialog',
  imports: [ReactiveFormsModule, DatePipe, ConfirmButton],
  templateUrl: './task-dialog.html',
})
export class TaskDialog implements OnInit, AfterViewInit {
  private readonly api = inject(BoardApi);

  readonly task = input.required<Task>();
  readonly columns = input.required<Column[]>();
  readonly currentUserId = input.required<number>();
  readonly isOwner = input(false);

  readonly saved = output<TaskChange>();
  readonly deleted = output<void>();
  readonly closed = output<void>();

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  protected readonly comments = signal<TaskComment[]>([]);
  protected readonly error = signal('');
  protected readonly priorities: Priority[] = ['LOW', 'MEDIUM', 'HIGH'];

  protected readonly form = inject(FormBuilder).nonNullable.group({
    title: [''],
    description: [''],
    priority: ['MEDIUM' as Priority],
    dueDate: [''],
    columnId: [0],
  });

  ngOnInit(): void {
    const task = this.task();
    this.form.setValue({
      title: task.title,
      description: task.description ?? '',
      priority: task.priority,
      dueDate: task.dueDate ?? '',
      columnId: task.columnId,
    });
    this.loadComments();
  }

  ngAfterViewInit(): void {
    const dialog = this.dialog().nativeElement;
    // jsdom has no showModal.
    if (dialog.showModal) {
      dialog.showModal();
    } else {
      dialog.setAttribute('open', '');
    }
  }

  protected save(): void {
    const { title, description, priority, dueDate, columnId } = this.form.getRawValue();
    if (!title.trim()) {
      this.error.set('A task needs a title.');
      return;
    }
    this.saved.emit({
      task: {
        title: title.trim(),
        description: description.trim() || null,
        priority,
        dueDate: dueDate || null,
      },
      columnId,
    });
  }

  protected addComment(event: Event): void {
    event.preventDefault();
    const form = event.target as HTMLFormElement;
    const body = (form.elements.namedItem('body') as HTMLTextAreaElement).value.trim();
    if (!body) {
      return;
    }
    this.api.addComment(this.task().id, body).subscribe({
      next: () => {
        form.reset();
        this.loadComments();
      },
      error: (error) => this.error.set(errorMessage(error)),
    });
  }

  protected deleteComment(commentId: number): void {
    this.api.deleteComment(commentId).subscribe({
      next: () => this.loadComments(),
      error: (error) => this.error.set(errorMessage(error)),
    });
  }

  private loadComments(): void {
    this.api.listComments(this.task().id).subscribe({
      next: (comments) => this.comments.set(comments),
      error: (error) => this.error.set(errorMessage(error)),
    });
  }
}
