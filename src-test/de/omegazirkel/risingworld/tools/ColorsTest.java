package de.omegazirkel.risingworld.tools;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class ColorsTest {
    @Test public void onlyHeaderAndSeparatorUseChannelColor() {
        assertEquals("<color=#112233>📡 [dev] [de] Ada:</color> <color=#FFFFFF>Hallo: <b>Welt</b></color>",
                Colors.chatLine("<color=#112233>", "📡 [dev] [de] Ada", "Hallo: <color=#123456><b>Welt</b></color>"));
    }

    @Test public void defaultHeaderStillHasWhiteBody() {
        assertEquals("Ada: <color=#FFFFFF>Text</color>", Colors.chatLine("", "Ada", "<#F00>Text</color>"));
    }
}
