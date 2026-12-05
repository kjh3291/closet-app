package kr.ac.chungbuk.closet.home;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LocationLookupGateTest {
    @Test public void allowsOnlyOneLookupWhileItRuns() {
        LocationLookupGate gate = new LocationLookupGate();
        assertTrue(gate.tryStart());
        assertTrue(gate.running());
        // onResume or the retry hint while the first lookup is still running
        assertFalse(gate.tryStart());
    }

    @Test public void failedLookupLetsTheNextVisitAskAgain() {
        LocationLookupGate gate = new LocationLookupGate();
        assertTrue(gate.tryStart());
        gate.finish(); // requestCurrent called back with null (timeout or no provider)
        assertFalse(gate.running());
        // Coming back to the home screen must start a new lookup.
        assertTrue(gate.tryStart());
    }

    @Test public void permissionResultReopensTheGate() {
        LocationLookupGate gate = new LocationLookupGate();
        gate.tryStart();
        gate.finish(); // onRequestPermissionsResult
        assertTrue(gate.tryStart());
    }
}
