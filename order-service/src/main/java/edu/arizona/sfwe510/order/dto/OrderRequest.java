package edu.arizona.sfwe510.order.dto;

import java.util.ArrayList;
import java.util.List;

import javax.validation.Valid;
import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;

import edu.arizona.sfwe510.order.model.OrderStatus;

/**
 * Client payload for creating or replacing an order. Server-managed fields
 * (id, totalAmount, createdAt, updatedAt) are intentionally absent.
 * A null status means PENDING on create and "keep current" on update.
 */
public class OrderRequest {

	@NotBlank
	@Email
	private String customerEmail;

	private OrderStatus status;

	@NotEmpty
	@Valid
	private List<OrderItemRequest> items = new ArrayList<>();

	public String getCustomerEmail() { return customerEmail; }
	public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }

	public OrderStatus getStatus() { return status; }
	public void setStatus(OrderStatus status) { this.status = status; }

	public List<OrderItemRequest> getItems() { return items; }
	public void setItems(List<OrderItemRequest> items) { this.items = items; }
}
