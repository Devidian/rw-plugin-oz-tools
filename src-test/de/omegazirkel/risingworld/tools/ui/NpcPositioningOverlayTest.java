package de.omegazirkel.risingworld.tools.ui;

import static org.junit.Assert.*;
import net.risingworld.api.utils.Quaternion;
import org.junit.Test;

public class NpcPositioningOverlayTest {
    @Test public void acceptsDecimalStepsAndRejectsUnsafeInput() {
        for (String invalid : new String[]{null, "", "0", "-1", "0.0001", "NaN", "Infinity", "361", "1f"}) {
            assertTrue(Float.isNaN(NpcPositioningOverlay.parse(invalid, false)));
        }
        assertEquals(.125f, NpcPositioningOverlay.parse("0,125", true), 0);
        assertEquals(360f, NpcPositioningOverlay.parse("360", false), 0);
        assertTrue(Float.isNaN(NpcPositioningOverlay.parse("101", true)));
    }

    @Test public void rotatesAroundWorldYWithoutDiscardingPitchOrMutatingSnapshot() {
        Quaternion pitch = new Quaternion(.6f, 0, 0, .8f);
        Quaternion turned = NpcPositioningOverlay.yaw(pitch, 180);
        assertEquals(-.6f, turned.z, .00001);
        assertEquals(.8f, turned.y, .00001);
        assertEquals(.6f, pitch.x, 0);
        Quaternion back = NpcPositioningOverlay.yaw(turned, -180);
        assertEquals(pitch.x, back.x, .00001);
        assertEquals(pitch.w, back.w, .00001);
    }
}
