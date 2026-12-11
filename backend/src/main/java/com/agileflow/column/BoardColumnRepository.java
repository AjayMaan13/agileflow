package com.agileflow.column;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BoardColumnRepository extends JpaRepository<BoardColumn, Long> {

    List<BoardColumn> findByBoardIdOrderByPosition(Long boardId);

    /** Reads only the id, so nothing is cached before the board lock is taken. */
    @Query("select c.board.id from BoardColumn c where c.id = :columnId")
    Optional<Long> findBoardId(Long columnId);
}
