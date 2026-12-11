package com.agileflow.task;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByBoardColumnIdOrderByPosition(Long columnId);

    @Query("select t from Task t where t.boardColumn.board.id = :boardId order by t.position")
    List<Task> findByBoardId(Long boardId);

    /** Reads only the id, so nothing is cached before the board lock is taken. */
    @Query("select t.boardColumn.board.id from Task t where t.id = :taskId")
    Optional<Long> findBoardId(Long taskId);
}
