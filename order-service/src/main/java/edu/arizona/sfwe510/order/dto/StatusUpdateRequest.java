package edu.arizona.sfwe510.order.dto;

import javax.validation.constraints.NotNull;

import edu.arizona.sfwe510.order.model.OrderStatus;

public class StatusUpdateRequest {

	@NotNull
	private OrderStatus status;

	public OrderStatus getStatus() { return status; }
	public void setStatus(OrderStatus status) { this.status = status; }
}
