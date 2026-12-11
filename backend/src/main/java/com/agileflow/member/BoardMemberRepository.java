package com.agileflow.member;

import com.agileflow.board.Board;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BoardMemberRepository extends JpaRepository<BoardMember, Long> {

    Optional<BoardMember> findByBoardIdAndUserId(Long boardId, Long userId);

    boolean existsByBoardIdAndUserId(Long boardId, Long userId);

    /**
     * Reads only the role. Loading the membership entity here would break deleting a
     * board, because Hibernate would see it still pointing at the removed board.
     */
    @Query("select m.role from BoardMember m where m.board.id = :boardId and m.user.id = :userId")
    Optional<Role> findRole(Long boardId, Long userId);

    @Query("select m from BoardMember m join fetch m.user where m.board.id = :boardId order by m.id")
    List<BoardMember> findByBoardIdWithUsers(Long boardId);

    @Query("select m.board from BoardMember m where m.user.id = :userId order by m.board.id")
    List<Board> findBoardsOf(Long userId);
}
