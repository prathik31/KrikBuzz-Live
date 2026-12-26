package com.krikbuzz.chat;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    @Query("""
            select c from ChatMessage c
            join fetch c.sender
            where c.match.id = :matchId
            order by c.createdAt desc, c.id desc
            """)
    List<ChatMessage> latestForMatch(@Param("matchId") Long matchId, Pageable pageable);
}
