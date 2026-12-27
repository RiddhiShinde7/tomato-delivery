package com.tomato.dispatch;

import com.tomato.Race;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;

/** Making an order READY queues it, so every test here starts with jobs that are due. */
class DispatchQueueTest extends DispatchTestBase {

    @Autowired
    private DispatchQueue queue;

    @Test
    void theJobThatHasWaitedLongestComesFirst() throws Exception {
        Long first = newReadyOrder();
        Long second = newReadyOrder();

        assertThat(queue.claimNext()).contains(first);
        assertThat(queue.claimNext()).contains(second);
        assertThat(queue.claimNext()).isEmpty();
    }

    @Test
    void aClaimedJobComesBackIfItsWorkerDies() throws Exception {
        Long orderId = newReadyOrder();
        assertThat(queue.claimNext()).contains(orderId);
        assertThat(queue.claimNext()).isEmpty(); // hidden while the first worker holds it

        makeAllJobsDue(); // the lease runs out

        assertThat(queue.claimNext()).contains(orderId);
    }

    @Test
    void aJobPlannedForLaterIsNotTakenYet() throws Exception {
        Long orderId = newReadyOrder();

        queue.schedule(orderId, Duration.ofMinutes(1));

        assertThat(queue.claimNext()).isEmpty();
    }

    @Test
    void schedulingAgainMovesTheJobInsteadOfAddingOne() throws Exception {
        Long orderId = newReadyOrder();

        queue.schedule(orderId, Duration.ofMinutes(1));
        queue.schedule(orderId, Duration.ZERO);

        assertThat(jobCount()).isEqualTo(1);
        queue.remove(orderId);
        assertThat(jobCount()).isZero();
    }

    @Test
    void parallelWorkersNeverTakeTheSameJob() throws Exception {
        List<Long> orderIds = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            orderIds.add(newReadyOrder());
        }
        Callable<List<Long>> takeEverything = () -> {
            List<Long> taken = new ArrayList<>();
            Optional<Long> job = queue.claimNext();
            while (job.isPresent() && taken.size() <= orderIds.size()) { // a broken queue would never end
                taken.add(job.get());
                job = queue.claimNext();
            }
            return taken;
        };

        List<Long> allTaken = Race.run(Collections.nCopies(6, takeEverything)).stream().flatMap(List::stream).toList();

        assertThat(allTaken).containsExactlyInAnyOrderElementsOf(orderIds);
    }

    private int jobCount() {
        return jdbc.sql("SELECT COUNT(*) FROM dispatch_jobs").query(Integer.class).single();
    }
}
