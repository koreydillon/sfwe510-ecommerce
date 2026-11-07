package edu.arizona.sfwe510.order.dto;

import java.util.Map;

import edu.arizona.sfwe510.order.client.ProductSnapshot;
import edu.arizona.sfwe510.order.model.Order;

/**
 * An order together with the current catalog entry for each of its products.
 * requestedBy is the user from the bearer token; the product service saw the same token.
 */
public class OrderDetails {

	private final String requestedBy;
	private final Order order;
	private final Map<Long, ProductSnapshot> currentCatalog;

	public OrderDetails(String requestedBy, Order order, Map<Long, ProductSnapshot> currentCatalog) {
		this.requestedBy = requestedBy;
		this.order = order;
		this.currentCatalog = currentCatalog;
	}

	public String getRequestedBy() { return requestedBy; }
	public Order getOrder() { return order; }
	public Map<Long, ProductSnapshot> getCurrentCatalog() { return currentCatalog; }
}
