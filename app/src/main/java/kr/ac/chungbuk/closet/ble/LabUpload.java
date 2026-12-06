package kr.ac.chungbuk.closet.ble;

import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

public final class LabUpload {
    static final int MAX_RETRIES = 3;
    static final int TIMEOUT_MILLIS = 3000;

    public interface Transport {
        // Implementations send mode=mobile with the confirmed lab schema and honor the timeout.
        boolean send(SensorPacket packet, int timeoutMillis) throws IOException;
    }

    public enum Status { SENT, FAILED, UNCONFIGURED, UNKNOWN }

    public static final class Result {
        public final Status status;
        public final int retries;

        private Result(Status status, int retries) {
            this.status = status;
            this.retries = retries;
        }
    }

    public static Result send(Transport transport, SensorPacket packet) throws InterruptedException {
        if (transport == null) {
            return new Result(Status.UNCONFIGURED, 0);
        }

        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(TIMEOUT_MILLIS);
        AtomicInteger retries = new AtomicInteger();
        FutureTask<Result> task = new FutureTask<>(() -> {
            for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0 || Thread.currentThread().isInterrupted()) {
                    break;
                }
                retries.set(attempt);
                try {
                    int timeout = (int) Math.max(1, TimeUnit.NANOSECONDS.toMillis(remaining));
                    if (transport.send(packet, timeout) && System.nanoTime() <= deadline) {
                        return new Result(Status.SENT, attempt);
                    }
                } catch (IOException ignored) {
                    // Retry within the same time budget.
                }
            }
            return new Result(Status.FAILED, retries.get());
        });
        Thread worker = new Thread(task, "closet-lab-upload");
        worker.setDaemon(true);
        worker.start();

        try {
            return task.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        } catch (TimeoutException | ExecutionException e) {
            return new Result(Status.FAILED, retries.get());
        } finally {
            task.cancel(true);
        }
    }
}
