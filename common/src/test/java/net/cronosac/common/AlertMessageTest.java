package net.cronosac.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class AlertMessageTest {
    @Test
    void roundTripsAlertFields() throws IOException {
        AlertMessage original = new AlertMessage("Player", "Flight", "VL=3 TPS=19.8", "survival-1");

        assertEquals(original, AlertMessage.decode(original.encode()));
    }

    @Test
    void rejectsUnknownProtocolVersions() {
        assertThrows(IOException.class, () -> AlertMessage.decode(new byte[]{2}));
    }
}
