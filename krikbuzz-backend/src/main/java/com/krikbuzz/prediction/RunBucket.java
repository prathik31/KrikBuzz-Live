package com.krikbuzz.prediction;

public enum RunBucket {
    ZERO_TO_FIVE("0-5"),
    SIX_TO_TEN("6-10"),
    ELEVEN_PLUS("11+");

    private final String label;

    RunBucket(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static RunBucket fromLabel(String label) {
        for (RunBucket bucket : values()) {
            if (bucket.label.equals(label)) return bucket;
        }
        throw new IllegalArgumentException("Bucket must be one of 0-5, 6-10, or 11+");
    }

    public static RunBucket forRuns(long runs) {
        if (runs <= 5) return ZERO_TO_FIVE;
        if (runs <= 10) return SIX_TO_TEN;
        return ELEVEN_PLUS;
    }
}
