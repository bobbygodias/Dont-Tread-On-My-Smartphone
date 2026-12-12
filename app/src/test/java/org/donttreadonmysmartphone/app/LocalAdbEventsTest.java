package org.donttreadonmysmartphone.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class LocalAdbEventsTest {
    @Test public void diagnosticsAcceptOnlyRecognizedFailureCodes() {
        LocalAdbEvents.clear();
        LocalAdbEvents.add(LocalAdbEvents.Event.INSTALL_REFUSED,"INSTALL_FAILED_UPDATE_INCOMPATIBLE");
        LocalAdbEvents.add(LocalAdbEvents.Event.PAIR_FAILED,"private code 123456");
        String text=LocalAdbEvents.snapshot();
        assertTrue(text.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE"));
        assertFalse(text.contains("123456"));
    }
    @Test public void boundedAndClearable() {
        LocalAdbEvents.clear();
        for(int i=0;i<200;i++) LocalAdbEvents.add(LocalAdbEvents.Event.PAIR_STARTED);
        assertEquals(128,LocalAdbEvents.snapshot().split("\n").length);
        LocalAdbEvents.clear();
        assertEquals("",LocalAdbEvents.snapshot());
    }
}
