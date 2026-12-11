import { CdkDrag, CdkDragDrop, CdkDragHandle, CdkDropList } from '@angular/cdk/drag-drop';
import { DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { EMPTY, Observable, Subject, catchError, concatMap, of, switchMap, tap } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { BoardApi } from '../core/board-api.service';
import { errorMessage } from '../core/error-message';
import { BoardDetail, Column, Member, Task } from '../core/models';
import { ConfirmButton } from '../shared/confirm-button';
import { moveColumn, moveTask } from './board-moves';
import { MembersPanel } from './members-panel';
import { TaskChange, TaskDialog } from './task-dialog';

@Component({
  selector: 'app-board-page',
  imports: [
    CdkDropList,
    CdkDrag,
    CdkDragHandle,
    DatePipe,
    RouterLink,
    ConfirmButton,
    MembersPanel,
    TaskDialog,
  ],
  templateUrl: './board-page.html',
  styleUrl: './board-page.css',
})
export class BoardPage implements OnInit, OnDestroy {
  private readonly api = inject(BoardApi);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);

  readonly boardId = input.required<string>();

  protected readonly board = signal<BoardDetail | null>(null);
  protected readonly members = signal<Member[]>([]);
  protected readonly error = signal('');
  protected readonly showMembers = signal(false);
  protected readonly selectedTaskId = signal<number | null>(null);

  protected readonly userId = computed(() => this.auth.user()?.id ?? 0);
  protected readonly isOwner = computed(() =>
    this.members().some((m) => m.userId === this.userId() && m.role === 'OWNER'),
  );
  protected readonly taskListIds = computed(
    () => this.board()?.columns.map((column) => `column-${column.id}`) ?? [],
  );
  protected readonly selectedTask = computed(() =>
    this.board()
      ?.columns.flatMap((column) => column.tasks)
      .find((task) => task.id === this.selectedTaskId()),
  );

  // Changes are sent one at a time, in the order they were made. The board is
  // re-read once the queue is empty, so the screen ends up matching the server.
  private readonly changes = new Subject<Observable<unknown>>();
  private readonly reloads = new Subject<boolean>();
  private pending = 0;

  constructor() {
    this.reloads
      .pipe(switchMap((wanted) => (wanted ? this.fetchBoard() : EMPTY)))
      .subscribe((board) => this.board.set(board));

    this.changes
      .pipe(
        concatMap((change) =>
          change.pipe(
            catchError((error) => {
              this.error.set(errorMessage(error));
              return of(null);
            }),
          ),
        ),
      )
      .subscribe(() => {
        if (--this.pending === 0) {
          this.reloads.next(true);
        }
      });
  }

  ngOnInit(): void {
    this.reloads.next(true);
    this.loadMembers();
  }

  ngOnDestroy(): void {
    // Lets queued changes finish, but stops reading the board.
    this.changes.complete();
    this.reloads.complete();
  }

  protected dropTask(event: CdkDragDrop<Column, Column, Task>): void {
    const from = event.previousContainer.data;
    const to = event.container.data;
    if (from.id === to.id && event.previousIndex === event.currentIndex) {
      return;
    }
    const task = event.item.data;
    this.show((columns) => moveTask(columns, task.id, to.id, event.currentIndex));
    this.send(this.api.moveTask(task.id, to.id, event.currentIndex));
  }

  protected dropColumn(event: CdkDragDrop<Column[]>): void {
    const column = this.board()?.columns[event.previousIndex];
    if (!column || event.previousIndex === event.currentIndex) {
      return;
    }
    this.show((columns) => moveColumn(columns, event.previousIndex, event.currentIndex));
    this.send(this.api.moveColumn(column.id, event.currentIndex));
  }

  protected addTask(event: Event, column: Column): void {
    const title = takeFormValue(event, 'title');
    if (title) {
      this.send(this.api.createTask(column.id, title));
    }
  }

  protected addColumn(event: Event, board: BoardDetail): void {
    const name = takeFormValue(event, 'name');
    if (name) {
      this.send(this.api.createColumn(board.id, name));
    }
  }

  protected renameColumn(event: Event, column: Column): void {
    const name = editedName(event, column.name);
    if (name) {
      this.send(this.api.renameColumn(column.id, name));
    }
  }

  protected deleteColumn(column: Column): void {
    this.send(this.api.deleteColumn(column.id));
  }

  protected renameBoard(event: Event, board: BoardDetail): void {
    const name = editedName(event, board.name);
    if (name) {
      this.send(this.api.updateBoard(board.id, name, board.description));
    }
  }

  protected deleteBoard(board: BoardDetail): void {
    this.api.deleteBoard(board.id).subscribe({
      next: () => this.router.navigateByUrl('/boards'),
      error: (error) => this.error.set(errorMessage(error)),
    });
  }

  protected saveTask(task: Task, change: TaskChange): void {
    this.selectedTaskId.set(null);
    this.send(this.api.updateTask(task.id, change.task));
    if (change.columnId !== task.columnId) {
      const target = this.board()?.columns.find((column) => column.id === change.columnId);
      this.send(this.api.moveTask(task.id, change.columnId, target?.tasks.length ?? 0));
    }
  }

  protected deleteTask(task: Task): void {
    this.selectedTaskId.set(null);
    this.send(this.api.deleteTask(task.id));
  }

  protected addMember(email: string): void {
    this.api.addMember(Number(this.boardId()), email).subscribe({
      next: () => this.loadMembers(),
      error: (error) => this.error.set(errorMessage(error)),
    });
  }

  protected removeMember(userId: number): void {
    this.api.removeMember(Number(this.boardId()), userId).subscribe({
      next: () => {
        if (userId === this.userId()) {
          this.router.navigateByUrl('/boards');
        } else {
          this.loadMembers();
        }
      },
      error: (error) => this.error.set(errorMessage(error)),
    });
  }

  private send(change: Observable<unknown>): void {
    this.error.set('');
    this.pending++;
    this.reloads.next(false);
    this.changes.next(change);
  }

  /** Applies a move on screen straight away, before the server confirms it. */
  private show(update: (columns: Column[]) => Column[]): void {
    this.board.update((board) => board && { ...board, columns: update(board.columns) });
  }

  private fetchBoard(): Observable<BoardDetail> {
    return this.api.getBoard(Number(this.boardId())).pipe(
      tap({
        error: (error) => {
          this.board.set(null);
          this.error.set(errorMessage(error));
        },
      }),
      catchError(() => EMPTY),
    );
  }

  private loadMembers(): void {
    this.api.listMembers(Number(this.boardId())).subscribe({
      next: (members) => this.members.set(members),
      error: (error) => this.error.set(errorMessage(error)),
    });
  }
}

/** Reads one field from a submitted form and clears the form. */
function takeFormValue(event: Event, field: string): string {
  event.preventDefault();
  const form = event.target as HTMLFormElement;
  const value = (form.elements.namedItem(field) as HTMLInputElement).value.trim();
  form.reset();
  return value;
}

/** The new name from an inline input, or '' if there is nothing to save. */
function editedName(event: Event, current: string): string {
  const input = event.target as HTMLInputElement;
  const name = input.value.trim();
  if (!name) {
    input.value = current;
  }
  return name === current ? '' : name;
}
