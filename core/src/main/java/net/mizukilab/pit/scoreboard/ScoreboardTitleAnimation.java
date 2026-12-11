package net.mizukilab.pit.scoreboard;

import java.util.List;
import java.util.concurrent.TimeUnit;

/** The scoreboard update advances the animation once; individual viewers only read it. */
final class ScoreboardTitleAnimation {
    private long lastAdvance;
    private int index;

    ScoreboardTitleAnimation(long now) {
        lastAdvance = now;
    }

    String advance(List<String> frames, long now, int intervalMillis) {
        if (now - lastAdvance >= TimeUnit.MILLISECONDS.toNanos(intervalMillis)) {
            index = frames == null || frames.isEmpty() ? 0 : (index + 1) % frames.size();
            lastAdvance = now;
        }
        return current(frames);
    }

    String current(List<String> frames) {
        return frames == null || frames.isEmpty() ? "&e&lTHE PIT" : frames.get(index % frames.size());
    }
}
