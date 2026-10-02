package edu.arizona.sfwe510.product.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.arizona.sfwe510.product.model.Category;
import edu.arizona.sfwe510.product.model.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

	Optional<Product> findBySku(String sku);

	List<Product> findByCategory(Category category);
}
