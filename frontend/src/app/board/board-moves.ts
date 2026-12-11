import { moveItemInArray } from '@angular/cdk/drag-drop';
import { Column } from '../core/models';

/** Returns new columns with the task at `index` in the target column. Inputs are not changed. */
export function moveTask(
  columns: Column[],
  taskId: number,
  toColumnId: number,
  index: number,
): Column[] {
  const task = columns
    .flatMap((column) => column.tasks)
    .find((candidate) => candidate.id === taskId);
  if (!task) {
    return columns;
  }
  return columns.map((column) => {
    const tasks = column.tasks.filter((candidate) => candidate.id !== taskId);
    if (column.id === toColumnId) {
      tasks.splice(index, 0, { ...task, columnId: toColumnId });
    }
    return { ...column, tasks };
  });
}

export function moveColumn(columns: Column[], from: number, to: number): Column[] {
  const reordered = [...columns];
  moveItemInArray(reordered, from, to);
  return reordered;
}
