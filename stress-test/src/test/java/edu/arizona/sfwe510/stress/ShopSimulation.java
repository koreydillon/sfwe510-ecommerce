package edu.arizona.sfwe510.stress;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

import java.time.Duration;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;

/**
 * Stress test for the secured system. Every virtual user:
 *   1. logs in to Keycloak with the password grant and keeps the access token,
 *   2. then, for the length of the test, loops through a shopping session, all through the gateway:
 *      list products, view one product, place an order (the order service calls the product
 *      service with the same token), and view the order details (again across services).
 *
 * Settings (pass with -D): users (default 50), rampSeconds (20), durationSeconds (90),
 * gateway (http://gateway-server:8072), keycloak (http://keycloak:8080).
 * The defaults use the Docker network names, so run it with stress-test/run.sh.
 */
public class ShopSimulation extends Simulation {

	private static final String GATEWAY = System.getProperty("gateway", "http://gateway-server:8072");
	private static final String KEYCLOAK = System.getProperty("keycloak", "http://keycloak:8080");
	private static final int USERS = Integer.getInteger("users", 50);
	private static final int RAMP_SECONDS = Integer.getInteger("rampSeconds", 20);
	private static final int DURATION_SECONDS = Integer.getInteger("durationSeconds", 90);

	private static final String CLIENT_ID = "ecommerce-app";
	private static final String CLIENT_SECRET = "3f6c2b8e-9d41-4a7e-b5c0-7e2a91d4f863";

	private final HttpProtocolBuilder httpProtocol = http
			.baseUrl(GATEWAY)
			.acceptHeader("application/json")
			.userAgentHeader("sfwe510-gatling");

	private final ChainBuilder login = exec(
			http("Keycloak: get token (password grant)")
					.post(KEYCLOAK + "/auth/realms/ecommerce/protocol/openid-connect/token")
					.basicAuth(CLIENT_ID, CLIENT_SECRET)
					.formParam("grant_type", "password")
					.formParam("username", "shop.customer")
					.formParam("password", "Password1!")
					.check(status().is(200))
					.check(jsonPath("$.access_token").saveAs("token")));

	private final ChainBuilder shop = exec(
			http("GET /api/products")
					.get("/api/products")
					.header("Authorization", "Bearer #{token}")
					.check(status().is(200))
					.check(jsonPath("$[?(@.active == true)].id").findRandom().saveAs("productId")))
			.exec(http("GET /api/products/{id}")
					.get("/api/products/#{productId}")
					.header("Authorization", "Bearer #{token}")
					.check(status().is(200)))
			.exec(http("POST /api/orders (order -> product, token propagated)")
					.post("/api/orders")
					.header("Authorization", "Bearer #{token}")
					.header("Content-Type", "application/json")
					.body(StringBody("{\"customerEmail\":\"alice.nguyen@example.com\","
							+ "\"items\":[{\"productId\":#{productId},\"quantity\":1}]}"))
					.check(status().is(201))
					.check(jsonPath("$.id").saveAs("orderId")))
			.exec(http("GET /api/orders/{id}/details (order -> product)")
					.get("/api/orders/#{orderId}/details")
					.header("Authorization", "Bearer #{token}")
					.check(status().is(200)));

	private final ScenarioBuilder shopper = scenario("Authenticated shopper")
			.exec(login)
			.during(Duration.ofSeconds(DURATION_SECONDS)).on(
					exec(shop).pause(Duration.ofMillis(200), Duration.ofMillis(800)));

	{
		setUp(shopper.injectOpen(rampUsers(USERS).during(Duration.ofSeconds(RAMP_SECONDS))))
				.protocols(httpProtocol)
				.assertions(
						global().successfulRequests().percent().gt(95.0),
						global().responseTime().percentile3().lt(2000));
	}
}
