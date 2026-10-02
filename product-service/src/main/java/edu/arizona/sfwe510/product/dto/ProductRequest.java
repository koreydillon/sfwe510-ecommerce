package edu.arizona.sfwe510.product.dto;

import java.math.BigDecimal;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

import edu.arizona.sfwe510.product.model.Category;

/**
 * Client payload for creating or replacing a product. Server-managed fields
 * (id, createdAt, updatedAt) are intentionally absent.
 */
public class ProductRequest {

	@NotBlank
	@Size(max = 64)
	private String sku;

	@NotBlank
	@Size(max = 255)
	private String name;

	@Size(max = 2000)
	private String description;

	@NotNull
	@DecimalMin(value = "0.00", inclusive = false, message = "must be greater than 0")
	@Digits(integer = 10, fraction = 2)
	private BigDecimal price;

	@NotNull
	private Category category;

	@NotNull
	@Min(0)
	private Integer stockQuantity;

	private Boolean active;

	public String getSku() { return sku; }
	public void setSku(String sku) { this.sku = sku; }

	public String getName() { return name; }
	public void setName(String name) { this.name = name; }

	public String getDescription() { return description; }
	public void setDescription(String description) { this.description = description; }

	public BigDecimal getPrice() { return price; }
	public void setPrice(BigDecimal price) { this.price = price; }

	public Category getCategory() { return category; }
	public void setCategory(Category category) { this.category = category; }

	public Integer getStockQuantity() { return stockQuantity; }
	public void setStockQuantity(Integer stockQuantity) { this.stockQuantity = stockQuantity; }

	public Boolean getActive() { return active; }
	public void setActive(Boolean active) { this.active = active; }
}
