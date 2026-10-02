package edu.arizona.sfwe510.order.config;

import java.math.BigDecimal;
import java.util.Arrays;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import edu.arizona.sfwe510.order.dto.OrderItemRequest;
import edu.arizona.sfwe510.order.dto.OrderRequest;
import edu.arizona.sfwe510.order.model.OrderStatus;
import edu.arizona.sfwe510.order.repository.OrderRepository;
import edu.arizona.sfwe510.order.service.OrderService;

/**
 * Inserts sample orders when app.seed-data is true and the table is empty.
 * Product ids and snapshots match the product-service seed data.
 */
@Component
@ConditionalOnProperty(name = "app.seed-data", havingValue = "true")
public class SeedDataRunner implements CommandLineRunner {

	private static final Logger log = LoggerFactory.getLogger(SeedDataRunner.class);

	private final OrderRepository repository;
	private final OrderService service;

	public SeedDataRunner(OrderRepository repository, OrderService service) {
		this.repository = repository;
		this.service = service;
	}

	@Override
	public void run(String... args) {
		if (repository.count() > 0) {
			log.info("Orders already present, skipping seed data");
			return;
		}
		service.create(order("alice.nguyen@example.com", OrderStatus.CONFIRMED,
				item(1L, "ELEC-1001", "Wireless Noise-Cancelling Headphones", "199.99", 1),
				item(6L, "BOOK-4001", "Building Microservices, 2nd Edition", "49.99", 2)));
		service.create(order("marcus.reed@example.com", OrderStatus.SHIPPED,
				item(3L, "APP-2001", "Merino Wool Crew Sweater", "89.50", 1),
				item(4L, "APP-2002", "Waterproof Rain Jacket", "129.95", 1),
				item(8L, "SPRT-5001", "Adjustable Dumbbell Set", "349.00", 1)));
		service.create(order("alice.nguyen@example.com", OrderStatus.PENDING,
				item(5L, "HOME-3001", "Cast Iron Dutch Oven 6 qt", "74.99", 1)));
		log.info("Seeded 3 orders");
	}

	private static OrderRequest order(String email, OrderStatus status, OrderItemRequest... items) {
		OrderRequest request = new OrderRequest();
		request.setCustomerEmail(email);
		request.setStatus(status);
		request.setItems(Arrays.asList(items));
		return request;
	}

	private static OrderItemRequest item(Long productId, String sku, String name, String price, int quantity) {
		return new OrderItemRequest(productId, sku, name, new BigDecimal(price), quantity);
	}
}
