package com.krikbuzz.commentary;

import java.time.LocalDateTime;

public record CommentaryResponse(Long ballId, Long matchId, String text, LocalDateTime createdAt) {
    static CommentaryResponse from(BallCommentary commentary) {
        return new CommentaryResponse(commentary.getBall().getId(), commentary.getMatch().getId(),
                commentary.getText(), commentary.getCreatedAt());
    }
}
