package kr.ac.chungbuk.closet.home;

/**
 * Lets the home screen run one location lookup at a time. A finished lookup, failed or not,
 * opens the gate again so the next visit to the screen can ask for the location again.
 */
final class LocationLookupGate {
    private boolean running;

    /** True when a new lookup may start now; the gate stays closed until {@link #finish()}. */
    boolean tryStart() {
        if (running) {
            return false;
        }
        running = true;
        return true;
    }

    void finish() {
        running = false;
    }

    boolean running() {
        return running;
    }
}
