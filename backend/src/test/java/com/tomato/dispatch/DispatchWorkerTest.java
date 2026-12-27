package com.tomato.dispatch;

import com.tomato.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DispatchWorkerTest {

    @Test
    void oneFailingOrderDoesNotStopTheOthers() {
        DispatchQueue queue = mock(DispatchQueue.class);
        DispatchService service = mock(DispatchService.class);
        when(queue.claimNext()).thenReturn(Optional.of(1L), Optional.of(2L), Optional.empty());
        doThrow(new IllegalStateException("database hiccup")).when(service).process(1L);

        new DispatchWorker(queue, service, settings()).processDueJobs();

        verify(service).process(2L);
    }

    private AppProperties settings() {
        var dispatch = new AppProperties.Dispatch(5, 1.5, Duration.ofSeconds(30), Duration.ofSeconds(2), 1,
                Duration.ofSeconds(5));
        return new AppProperties(null, null, null, null, dispatch, null, null);
    }
}
