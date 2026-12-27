package com.tomato.order;

import com.tomato.TestOrders;
import com.tomato.auth.CurrentUser;
import com.tomato.auth.Role;
import com.tomato.common.ApiException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/** The order in these tests belongs to customer 1, restaurant 2 and rider 3. */
class OrderAccessTest {

    private final OrderAccess access = new OrderAccess();

    @ParameterizedTest(name = "{0} {1} can view: {2}")
    @CsvSource({
            "CUSTOMER, 1, true", "CUSTOMER, 9, false",
            "RESTAURANT, 2, true", "RESTAURANT, 9, false",
            "RIDER, 3, true", "RIDER, 9, false",
            "ADMIN, 9, true",
            "CUSTOMER, 2, false", // the right number, but for another role
    })
    void onlyPeopleOnTheOrderCanViewIt(Role role, Long id, boolean expected) {
        assertThat(isAllowed(() -> access.checkCanView(new CurrentUser(id, role), orderIn(OrderStatus.READY))))
                .isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} moves {1} to {2}: {3}")
    @CsvSource({
            "CUSTOMER, PLACED, CANCELLED, true",
            "CUSTOMER, ACCEPTED, CANCELLED, false",
            "CUSTOMER, PLACED, ACCEPTED, false",
            "RESTAURANT, PLACED, ACCEPTED, true",
            "RESTAURANT, ACCEPTED, READY, true",
            "RESTAURANT, PLACED, CANCELLED, true",
            "RESTAURANT, ACCEPTED, CANCELLED, true",
            "RESTAURANT, READY, CANCELLED, false",
            "RESTAURANT, READY, PICKED_UP, false",
            "RIDER, READY, PICKED_UP, true",
            "RIDER, PICKED_UP, DELIVERED, true",
            "RIDER, READY, CANCELLED, false",
            "RIDER, PLACED, ACCEPTED, false",
            "ADMIN, READY, CANCELLED, true",
            "ADMIN, PICKED_UP, DELIVERED, true",
    })
    void eachRoleHasItsOwnSteps(Role role, OrderStatus from, OrderStatus to, boolean expected) {
        assertThat(isAllowed(() -> access.checkCanMoveTo(new CurrentUser(1L, role), orderIn(from), to)))
                .isEqualTo(expected);
    }

    private Order orderIn(OrderStatus status) {
        Order order = TestOrders.placed(1L, 2L);
        ReflectionTestUtils.setField(order, "status", status);
        ReflectionTestUtils.setField(order, "riderId", 3L);
        return order;
    }

    private boolean isAllowed(Runnable check) {
        try {
            check.run();
            return true;
        } catch (ApiException e) {
            assertThat(e.getCode()).isEqualTo("FORBIDDEN");
            return false;
        }
    }
}
