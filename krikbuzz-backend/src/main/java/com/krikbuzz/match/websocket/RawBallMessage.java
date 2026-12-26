package com.krikbuzz.match.websocket;

import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.match.dto.MatchBallReplayResponse;
import com.krikbuzz.match.dto.MatchDeliveryEvent;

public record RawBallMessage(
        String type,
        Long seq,
        Long matchId,
        Integer innings,
        Integer over,
        Integer ball,
        Integer runs,
        Integer wickets,
        String striker,
        String bowler,
        String commentary
) {
    public static RawBallMessage fromReplay(Long matchId, MatchBallReplayResponse replay) {
        return new RawBallMessage("ball", replay.seq(), matchId, replay.innings(), replay.over(),
                replay.ball(), replay.runs(), replay.wickets(), replay.striker(), replay.bowler(),
                replay.commentary());
    }

    public static RawBallMessage fromEvent(MatchDeliveryEvent event) {
        var delivery = event.delivery();
        int wickets = delivery.wicketType() == WicketType.NONE ? 0 : 1;
        return new RawBallMessage("ball", event.sequenceNumber(), event.matchId(),
                event.inningsNumber(), event.overNumber(), event.ballNumber(), event.runs(),
                wickets, event.striker().fullName(), event.bowler().fullName(),
                delivery.commentary());
    }
}
