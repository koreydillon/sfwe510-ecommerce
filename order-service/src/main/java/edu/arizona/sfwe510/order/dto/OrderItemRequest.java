package edu.arizona.sfwe510.order.dto;

import java.math.BigDecimal;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/**
 * One order line as submitted by the client. productId and quantity are required.
 */
public class OrderItemRequest {

	@NotNull
	private Long productId;

	// Optional since Phase 2: the order service fills sku, name and price from the
	// catalog. A client-supplied snapshot is only used if the catalog is unavailable.
	@Size(max = 64)
	private String productSku;

	@Size(max = 255)
	private String productName;

	@DecimalMin(value = "0.00", inclusive = false, message = "must be greater than 0")
	@Digits(integer = 10, fraction = 2)
	private BigDecimal unitPrice;

	@NotNull
	@Min(1)
	private Integer quantity;

	public OrderItemRequest() {
	}

	public OrderItemRequest(Long productId, String productSku, String productName, BigDecimal unitPrice, Integer quantity) {
		this.productId = productId;
		this.productSku = productSku;
		this.productName = productName;
		this.unitPrice = unitPrice;
		this.quantity = quantity;
	}

	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }

	public String getProductSku() { return productSku; }
	public void setProductSku(String productSku) { this.productSku = productSku; }

	public String getProductName() { return productName; }
	public void setProductName(String productName) { this.productName = productName; }

	public BigDecimal getUnitPrice() { return unitPrice; }
	public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

	public Integer getQuantity() { return quantity; }
	public void setQuantity(Integer quantity) { this.quantity = quantity; }
}
