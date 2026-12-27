package com.tomato.delay;

import com.tomato.delay.DelayService.LateOrders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DelayController {

    private final DelayService delayService;

    public DelayController(DelayService delayService) {
        this.delayService = delayService;
    }

    /** For the operations team: which orders are late right now, and why. */
    @GetMapping("/api/ops/delays")
    @PreAuthorize("hasRole('ADMIN')")
    public LateOrders lateOrders() {
        return delayService.findLateOrders();
    }
}
