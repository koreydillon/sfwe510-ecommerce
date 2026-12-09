package edu.arizona.sfwe510.product.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.arizona.sfwe510.product.dto.ProductRequest;
import edu.arizona.sfwe510.product.exception.DuplicateResourceException;
import edu.arizona.sfwe510.product.exception.ResourceNotFoundException;
import edu.arizona.sfwe510.product.model.Category;
import edu.arizona.sfwe510.product.model.Product;
import edu.arizona.sfwe510.product.repository.ProductRepository;

@Service
@Transactional
public class ProductService {

	private static final Logger log = LoggerFactory.getLogger(ProductService.class);

	private final ProductRepository repository;

	public ProductService(ProductRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public List<Product> getAll() {
		return repository.findAll();
	}

	@Transactional(readOnly = true)
	public List<Product> findByCategory(Category category) {
		return repository.findByCategory(category);
	}

	@Transactional(readOnly = true)
	public Product getById(Long id) {
		return repository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Product " + id + " not found"));
	}

	public Product create(ProductRequest request) {
		repository.findBySku(request.getSku()).ifPresent(existing -> {
			throw new DuplicateResourceException("Product with SKU " + request.getSku() + " already exists");
		});
		Product product = new Product();
		apply(request, product);
		Product saved = repository.save(product);
		log.debug("Created product {} with SKU {}", saved.getId(), saved.getSku());
		return saved;
	}

	public Product update(Long id, ProductRequest request) {
		Product product = getById(id);
		repository.findBySku(request.getSku())
				.filter(other -> !other.getId().equals(id))
				.ifPresent(other -> {
					throw new DuplicateResourceException("Product with SKU " + request.getSku() + " already exists");
				});
		apply(request, product);
		log.debug("Updated product {}", id);
		return repository.saveAndFlush(product);
	}

	public void delete(Long id) {
		Product product = getById(id);
		repository.delete(product);
		log.debug("Deleted product {}", id);
	}

	private void apply(ProductRequest request, Product product) {
		product.setSku(request.getSku());
		product.setName(request.getName());
		product.setDescription(request.getDescription());
		product.setPrice(request.getPrice());
		product.setCategory(request.getCategory());
		product.setStockQuantity(request.getStockQuantity());
		product.setActive(request.getActive() == null || request.getActive());
	}

	/**
	 * Phase 3: reserves stock for an order placed in the order service (consumed from Kafka).
	 * Stock never goes below zero. Returns the new quantity, or null if the product is gone.
	 */
	public Integer reserveStock(Long productId, int quantity) {
		Product product = repository.findById(productId).orElse(null);
		if (product == null) {
			log.warn("Order referenced product {}, which no longer exists; nothing to reserve", productId);
			return null;
		}
		int before = product.getStockQuantity() == null ? 0 : product.getStockQuantity();
		int after = Math.max(0, before - quantity);
		product.setStockQuantity(after);
		repository.save(product);
		log.info("Stock for product {} ({}) reserved: {} -> {}", productId, product.getSku(), before, after);
		return after;
	}
}
