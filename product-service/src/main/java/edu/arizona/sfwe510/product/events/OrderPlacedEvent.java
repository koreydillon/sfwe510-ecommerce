package edu.arizona.sfwe510.product.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Message published on the orderEvents Kafka topic when a customer places an order.
 * The order service publishes it; the product service consumes it and reserves stock.
 * Both services keep their own copy of this class, so neither depends on the other's code.
 */
public class OrderPlacedEvent {

	public static final String TYPE = "ORDER_PLACED";

	private String type = TYPE;
	private Long orderId;
	private String customerEmail;
	private BigDecimal totalAmount;
	private Instant placedAt;
	private List<Line> items = new ArrayList<>();

	public static class Line {
		private Long productId;
		private Integer quantity;

		public Line() {
		}

		public Line(Long productId, Integer quantity) {
			this.productId = productId;
			this.quantity = quantity;
		}

		public Long getProductId() { return productId; }
		public void setProductId(Long productId) { this.productId = productId; }
		public Integer getQuantity() { return quantity; }
		public void setQuantity(Integer quantity) { this.quantity = quantity; }
	}

	public String getType() { return type; }
	public void setType(String type) { this.type = type; }
	public Long getOrderId() { return orderId; }
	public void setOrderId(Long orderId) { this.orderId = orderId; }
	public String getCustomerEmail() { return customerEmail; }
	public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
	public BigDecimal getTotalAmount() { return totalAmount; }
	public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
	public Instant getPlacedAt() { return placedAt; }
	public void setPlacedAt(Instant placedAt) { this.placedAt = placedAt; }
	public List<Line> getItems() { return items; }
	public void setItems(List<Line> items) { this.items = items; }
}
