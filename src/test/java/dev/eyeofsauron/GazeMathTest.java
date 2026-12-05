package dev.eyeofsauron;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GazeMathTest {
    /** Looking along +Z from the origin; eye placed at the given yaw offset (degrees) and distance. */
    private static double scoreAt(double distance, double offsetDeg) {
        double rad = Math.toRadians(offsetDeg);
        return GazeMath.score(0, 0, 0, 0, 0, 1, distance * Math.sin(rad), 0, distance * Math.cos(rad));
    }

    @Test
    void lookingStraightAtEyeIsGazing() {
        assertEquals(0.0, scoreAt(10, 0), 1e-9);
    }

    @Test
    void lookingAwayIsNot() {
        assertTrue(scoreAt(10, 90) > 1.0);
    }

    @Test
    void farEyeUsesMinimumCone() {
        assertTrue(scoreAt(1000, 1.0) <= 1.0, "1.0 deg off at 1000 blocks should still count");
        assertTrue(scoreAt(1000, 1.5) > 1.0, "1.5 deg off at 1000 blocks should not count");
    }

    @Test
    void tooCloseIsIgnored() {
        assertEquals(Double.POSITIVE_INFINITY, scoreAt(0.5, 0));
    }
}
