package app.geelimiter;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ThresholdTest {
    private final Threshold threshold = new Threshold();

    @Before public void configure() {
        threshold.configure(new int[]{80, 120, 150});
    }

    @Test public void allThresholdsFireIndependentlyOnAscentOnly() {
        for (int v = 0; v <= 200; v++) {
            int expected = v == 80 || v == 120 || v == 150 ? v : 0;
            assertEquals("Ascent at " + v, expected, threshold.accept(v, v * 1000L));
        }
        for (int v = 199; v >= 0; v--) {
            assertEquals("Descent at " + v, 0, threshold.accept(v, (400 - v) * 1000L));
        }
    }

    @Test public void crossingSeveralThresholdsInOneSampleReportsOnlyHighest() {
        assertEquals(0, threshold.accept(75, 0));
        threshold.lostFix();
        assertEquals(120, threshold.accept(125, 10000));
        assertEquals(0, threshold.accept(125, 11000));
        assertEquals(0, threshold.accept(90, 12000));
        assertEquals(150, threshold.accept(150, 13000));
    }

    @Test public void rearmNeedsThreeSecondsAtLeastThreeKmhBelow() {
        assertEquals(80, threshold.accept(81, 0));
        assertEquals(0, threshold.accept(78, 1000));
        assertEquals(0, threshold.accept(78, 5000));
        assertEquals(0, threshold.accept(81, 6000));
        assertEquals(0, threshold.accept(77, 7000));
        assertEquals(0, threshold.accept(77, 9999));
        assertEquals(0, threshold.accept(80, 10000));
        assertEquals(0, threshold.accept(77, 11000));
        assertEquals(0, threshold.accept(77, 14000));
        assertEquals(80, threshold.accept(80, 15000));
    }

    @Test public void gpsGapDoesNotRearmButNextThresholdStillWorks() {
        assertEquals(80, threshold.accept(80, 0));
        assertEquals(0, threshold.accept(75, 1000));
        threshold.lostFix();
        assertEquals(0, threshold.accept(75, 12000));
        assertEquals(0, threshold.accept(81, 13000));
        assertEquals(120, threshold.accept(120, 14000));
    }

    @Test public void settingsKeepLatchesOfUnchangedThresholds() {
        assertEquals(120, threshold.accept(120, 0));
        threshold.configure(new int[]{100, 120, 160});
        assertEquals(100, threshold.accept(121, 1000));
        assertEquals(0, threshold.accept(121, 2000));
        assertEquals(160, threshold.accept(161, 3000));
    }

    @Test public void highestThresholdCanRearmWithoutDroppingBelowTheOthers() {
        assertEquals(150, threshold.accept(151, 0));
        assertEquals(0, threshold.accept(147, 1000));
        assertEquals(0, threshold.accept(147, 4000));
        assertEquals(150, threshold.accept(150, 5000));
        assertEquals(0, threshold.accept(140, 6000));
    }
}
