package ch.admin.bit.jeap.reaction.observer.reporter.http;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The single thread the {@link HttpReactionReporter} runs on: all its state is changed by tasks of this executor
 * only, one after the other. The thread is never one that observes reactions.
 */
interface ReporterExecutor {

    /** Runs the task as soon as the tasks before it are done. */
    void execute(Runnable task);

    /** Runs the task after the delay; the task can be cancelled until then. */
    Cancellable schedule(Runnable task, Duration delay);

    /**
     * Runs the tasks submitted so far, then stops; scheduled tasks are dropped. Returns once it has stopped, or
     * after the timeout: then the running task is interrupted.
     */
    void shutdown(Duration timeout);

    interface Cancellable {
        void cancel();
    }

    static ReporterExecutor singleThread() {
        return new SingleThread();
    }

    @Slf4j
    final class SingleThread implements ReporterExecutor {

        private final ScheduledThreadPoolExecutor executor;

        private SingleThread() {
            executor = new ScheduledThreadPoolExecutor(1, runnable -> {
                Thread thread = new Thread(runnable, "jeap-reaction-observer-http-reporter");
                thread.setDaemon(true);
                return thread;
            });
            executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
            executor.setRemoveOnCancelPolicy(true);
        }

        @Override
        public void execute(Runnable task) {
            executor.execute(logged(task));
        }

        @Override
        public Cancellable schedule(Runnable task, Duration delay) {
            ScheduledFuture<?> future = executor.schedule(logged(task), Math.max(0, delay.toNanos()), TimeUnit.NANOSECONDS);
            return () -> future.cancel(false);
        }

        @Override
        public void shutdown(Duration timeout) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(timeout.toNanos(), TimeUnit.NANOSECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        private static Runnable logged(Runnable task) {
            return () -> {
                try {
                    task.run();
                } catch (RuntimeException e) {
                    log.warn("The reporter of the reactions failed", e);
                }
            };
        }
    }
}
