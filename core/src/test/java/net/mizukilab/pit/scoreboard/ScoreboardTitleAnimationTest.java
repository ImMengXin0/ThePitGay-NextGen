package net.mizukilab.pit.scoreboard;

import java.util.List;
import org.junit.Test;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static org.junit.Assert.assertEquals;

public class ScoreboardTitleAnimationTest {
    @Test public void viewersShareAFrameAndLagNeverSkipsOne() {
        ScoreboardTitleAnimation animation = new ScoreboardTitleAnimation(0);
        List<String> frames = List.of("first", "second", "third", "fourth");
        assertEquals("first", animation.advance(frames, MILLISECONDS.toNanos(125) - 1, 125));
        assertEquals("second", animation.advance(frames, MILLISECONDS.toNanos(125), 125));
        for (int viewer = 0; viewer < 100; viewer++) assertEquals("second", animation.current(frames));
        assertEquals("third", animation.advance(frames, MILLISECONDS.toNanos(2000), 125));
        assertEquals("third", animation.advance(frames, MILLISECONDS.toNanos(2124), 125));
        assertEquals("fourth", animation.advance(frames, MILLISECONDS.toNanos(2125), 125));
        assertEquals("first", animation.advance(frames, MILLISECONDS.toNanos(2250), 125));
        // A custom interval takes effect without rebuilding the scoreboard.
        assertEquals("first", animation.advance(frames, MILLISECONDS.toNanos(2375), 250));
        assertEquals("second", animation.advance(frames, MILLISECONDS.toNanos(2500), 250));
    }
}
