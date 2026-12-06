package kr.ac.chungbuk.closet.ble;

import org.junit.Test;

import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LabUploadTest {
    private final SensorPacket packet = new SensorPacket("S12", null, 3.12, 612, Instant.EPOCH, -67);

    @Test public void succeedsOnRetry() throws InterruptedException {
        AtomicInteger attempts = new AtomicInteger();
        LabUpload.Result result = LabUpload.send((value, timeout) -> {
            assertTrue(timeout > 0 && timeout <= 3000);
            if (attempts.incrementAndGet() == 1) {
                throw new IOException("temporary");
            }
            return true;
        }, packet);
        assertEquals(LabUpload.Status.SENT, result.status);
        assertEquals(1, result.retries);
    }

    @Test public void failedLabUploadAllowsThreeRetries() throws InterruptedException {
        AtomicInteger attempts = new AtomicInteger();
        LabUpload.Result result = LabUpload.send((value, timeout) -> {
            attempts.incrementAndGet();
            return false;
        }, packet);
        assertEquals(4, attempts.get());
        assertEquals(3, result.retries);
        assertEquals(LabUpload.Status.FAILED, result.status);
    }

    @Test public void returnsAfterSharedDeadline() throws InterruptedException {
        LabUpload.Result result = LabUpload.send((value, timeout) -> {
            try {
                Thread.sleep(10_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return true;
        }, packet);
        assertEquals(LabUpload.Status.FAILED, result.status);
        assertEquals(0, result.retries);
    }

    @Test public void distinguishesMissingConfiguration() throws InterruptedException {
        LabUpload.Result result = LabUpload.send(null, packet);
        assertEquals(LabUpload.Status.UNCONFIGURED, result.status);
        assertEquals(0, result.retries);
    }
}
