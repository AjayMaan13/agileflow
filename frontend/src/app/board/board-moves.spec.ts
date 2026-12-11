import { testColumns } from '../testing';
import { moveColumn, moveTask } from './board-moves';

describe('board moves', () => {
  const titles = (columns: ReturnType<typeof testColumns>) =>
    columns.map((column) => column.tasks.map((task) => task.id));

  it('reorders a task within its column', () => {
    expect(titles(moveTask(testColumns(), 101, 10, 0))).toEqual([[101, 100], [102]]);
  });

  it('moves a task to another column', () => {
    const result = moveTask(testColumns(), 100, 11, 1);

    expect(titles(result)).toEqual([[101], [102, 100]]);
    expect(result[1].tasks[1].columnId).toBe(11);
  });

  it('leaves the input untouched', () => {
    const columns = testColumns();

    moveTask(columns, 100, 11, 0);
    moveColumn(columns, 0, 1);

    expect(columns).toEqual(testColumns());
  });

  it('reorders columns', () => {
    expect(moveColumn(testColumns(), 1, 0).map((column) => column.id)).toEqual([11, 10]);
  });
});
