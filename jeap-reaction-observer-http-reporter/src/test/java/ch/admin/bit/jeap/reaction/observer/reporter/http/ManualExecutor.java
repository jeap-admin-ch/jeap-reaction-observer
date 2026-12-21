package ch.admin.bit.jeap.reaction.observer.reporter.http;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.concurrent.RejectedExecutionException;

/**
 * A {@link ReporterExecutor} that runs its tasks only when the test lets the time pass, on the thread of the test.
 * It also is the clock of the reporter, so that the tasks run at the time they are scheduled for.
 */
final class ManualExecutor extends Clock implements ReporterExecutor {

    private record Task(Instant due, long sequence, Runnable runnable) {
    }

    private final PriorityQueue<Task> tasks = new PriorityQueue<>(
            Comparator.comparing(Task::due).thenComparingLong(Task::sequence));
    private Instant now;
    private long sequence;
    private boolean shutDown;

    ManualExecutor(Instant now) {
        this.now = now;
    }

    @Override
    public void execute(Runnable task) {
        if (!shutDown) {
            tasks.add(new Task(now, sequence++, task));
        }
    }

    @Override
    public Cancellable schedule(Runnable runnable, Duration delay) {
        if (shutDown) {
            throw new RejectedExecutionException("Executor is shutting down");
        }
        Task task = new Task(now.plus(delay), sequence++, runnable);
        tasks.add(task);
        return () -> tasks.remove(task);
    }

    /** Runs the tasks that are due now, then drops the scheduled ones. */
    @Override
    public void shutdown(Duration timeout) {
        shutDown = true;
        runDue();
        tasks.clear();
    }

    /** Runs the tasks that are due now, also those they submit for now. */
    void runDue() {
        while (!tasks.isEmpty() && !tasks.peek().due().isAfter(now)) {
            tasks.poll().runnable().run();
        }
    }

    /** Lets the time pass, running each task at the time it is due. */
    void advance(Duration duration) {
        Instant target = now.plus(duration);
        runDue();
        while (!tasks.isEmpty() && !tasks.peek().due().isAfter(target)) {
            Task task = tasks.poll();
            if (task.due().isAfter(now)) {
                now = task.due();
            }
            task.runnable().run();
        }
        if (target.isAfter(now)) {
            now = target;
        }
    }

    /** The time passes without running tasks, e.g. while a request is sent. */
    void elapse(Duration duration) {
        now = now.plus(duration);
    }

    boolean hasScheduledTasks() {
        return !tasks.isEmpty();
    }

    int pendingTaskCount() {
        return tasks.size();
    }

    @Override
    public Instant instant() {
        return now;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
