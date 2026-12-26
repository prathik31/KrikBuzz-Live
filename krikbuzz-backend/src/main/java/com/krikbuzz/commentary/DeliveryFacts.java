package com.krikbuzz.commentary;

public record DeliveryFacts(
        String batter,
        String bowler,
        int batterRuns,
        int extraRuns,
        int totalRuns,
        String extraType,
        String wicketType,
        int over,
        int ball
) {
}
