package com.tomato;

import com.jayway.jsonpath.JsonPath;
import com.tomato.auth.Role;
import com.tomato.auth.TokenService;
import com.tomato.auth.User;
import com.tomato.auth.UserRepository;
import com.tomato.common.GeoPoint;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.mysql.MySQLContainer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Base class for tests that call the real API backed by a real MySQL and Redis, shared by all test
 * classes. Background dispatch workers are off, so tests decide exactly when jobs run.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=a-secret-only-used-by-the-automated-tests",
        "app.eval.enabled=true",
        "app.demo.enabled=true",
        "app.payment.webhook-secret=" + ApiTest.WEBHOOK_SECRET,
        "app.dispatch.workers=0",
        "app.dispatch.surge-refresh=1h", // tests call refresh() themselves
        "app.support.api-key=" // never call the real AI from tests
})
@AutoConfigureMockMvc
public abstract class ApiTest {

    protected static final String WEBHOOK_SECRET = "webhook-secret-for-tests";

    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    static {
        Startables.deepStart(MYSQL, REDIS).join();
    }

    /** A user together with a token they can call the API with. */
    public record Actor(Long id, String token) {
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected UserRepository users;
    @Autowired
    protected RestaurantRepository restaurants;
    @Autowired
    protected TokenService tokenService;

    protected Actor newUser(Role role) {
        User user = users.save(User.withoutLogin("Test " + role, role));
        return new Actor(user.getId(), tokenService.createToken(user));
    }

    protected Actor newRestaurant() {
        Actor restaurant = newUser(Role.RESTAURANT);
        restaurants.save(new Restaurant(restaurant.id(), "Test restaurant", new GeoPoint(12.97, 77.59)));
        return restaurant;
    }

    protected ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions postJsonAs(Actor actor, String url, String body) throws Exception {
        return mvc.perform(post(url).header("Authorization", "Bearer " + actor.token())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions getAs(Actor actor, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + actor.token()));
    }

    protected static <T> T read(ResultActions result, String jsonPath) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), jsonPath);
    }
}
