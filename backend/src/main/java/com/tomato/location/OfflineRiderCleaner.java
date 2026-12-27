package com.tomato.location;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OfflineRiderCleaner {

    private final LocationStore locations;

    public OfflineRiderCleaner(LocationStore locations) {
        this.locations = locations;
    }

    @Scheduled(fixedDelayString = "10s")
    public void clean() {
        locations.removeOffline();
    }
}
