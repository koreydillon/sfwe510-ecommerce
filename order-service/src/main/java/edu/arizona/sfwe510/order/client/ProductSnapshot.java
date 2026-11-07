package edu.arizona.sfwe510.order.client;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The fields the ordering context needs from the catalog context. Only these are
 * read from the product service's JSON; anything else in its response is ignored,
 * so the two bounded contexts stay loosely coupled.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductSnapshot {

	private Long id;
	private String sku;
	private String name;
	private BigDecimal price;
	private boolean active;
	private Integer stockQuantity;

	// False when the catalog could not be reached and the circuit breaker fallback answered.
	private boolean fromCatalog = true;

	public static ProductSnapshot unavailable(Long id) {
		ProductSnapshot s = new ProductSnapshot();
		s.id = id;
		s.fromCatalog = false;
		return s;
	}

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }

	public String getSku() { return sku; }
	public void setSku(String sku) { this.sku = sku; }

	public String getName() { return name; }
	public void setName(String name) { this.name = name; }

	public BigDecimal getPrice() { return price; }
	public void setPrice(BigDecimal price) { this.price = price; }

	public boolean isActive() { return active; }
	public void setActive(boolean active) { this.active = active; }

	public Integer getStockQuantity() { return stockQuantity; }
	public void setStockQuantity(Integer stockQuantity) { this.stockQuantity = stockQuantity; }

	public boolean isFromCatalog() { return fromCatalog; }
	public void setFromCatalog(boolean fromCatalog) { this.fromCatalog = fromCatalog; }
}
