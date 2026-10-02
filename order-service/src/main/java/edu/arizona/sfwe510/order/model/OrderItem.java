package edu.arizona.sfwe510.order.model;

import java.math.BigDecimal;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

import com.fasterxml.jackson.annotation.JsonBackReference;

// productSku, productName, and unitPrice are a snapshot taken at purchase time so later catalog changes never rewrite historical orders.
@Entity
@Table(name = "order_items")
public class OrderItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	@JsonBackReference
	private Order order;

	@Column(nullable = false)
	private Long productId;

	@Column(nullable = false, length = 64)
	private String productSku;

	@Column(nullable = false)
	private String productName;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal unitPrice;

	@Column(nullable = false)
	private Integer quantity;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }

	public Order getOrder() { return order; }
	public void setOrder(Order order) { this.order = order; }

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
