package edu.arizona.sfwe510.product.config;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import edu.arizona.sfwe510.product.model.Category;
import edu.arizona.sfwe510.product.model.Product;
import edu.arizona.sfwe510.product.repository.ProductRepository;

/**
 * Inserts sample products when app.seed-data is true and the table is empty,
 * so restarts never duplicate rows.
 */
@Component
@ConditionalOnProperty(name = "app.seed-data", havingValue = "true")
public class SeedDataRunner implements CommandLineRunner {

	private static final Logger log = LoggerFactory.getLogger(SeedDataRunner.class);

	private final ProductRepository repository;

	public SeedDataRunner(ProductRepository repository) {
		this.repository = repository;
	}

	@Override
	public void run(String... args) {
		if (repository.count() > 0) {
			log.info("Products already present, skipping seed data");
			return;
		}
		List<Product> products = Arrays.asList(
				product("ELEC-1001", "Wireless Noise-Cancelling Headphones", "Over-ear Bluetooth headphones with 30 hour battery", "199.99", Category.ELECTRONICS, 45),
				product("ELEC-1002", "27-inch 4K Monitor", "IPS panel with USB-C power delivery", "329.00", Category.ELECTRONICS, 20),
				product("APP-2001", "Merino Wool Crew Sweater", "Midweight sweater in charcoal", "89.50", Category.APPAREL, 60),
				product("APP-2002", "Waterproof Rain Jacket", "Packable shell with sealed seams", "129.95", Category.APPAREL, 35),
				product("HOME-3001", "Cast Iron Dutch Oven 6 qt", "Enameled cast iron for braising and baking", "74.99", Category.HOME, 25),
				product("BOOK-4001", "Building Microservices, 2nd Edition", "Designing fine-grained systems", "49.99", Category.BOOKS, 80),
				product("BOOK-4002", "Domain-Driven Design Distilled", "A concise introduction to DDD", "34.99", Category.BOOKS, 50),
				product("SPRT-5001", "Adjustable Dumbbell Set", "5 to 52.5 lb per dumbbell", "349.00", Category.SPORTS, 10));
		repository.saveAll(products);
		log.info("Seeded {} products", products.size());
	}

	private static Product product(String sku, String name, String description, String price, Category category, int stock) {
		Product p = new Product();
		p.setSku(sku);
		p.setName(name);
		p.setDescription(description);
		p.setPrice(new BigDecimal(price));
		p.setCategory(category);
		p.setStockQuantity(stock);
		p.setActive(true);
		return p;
	}
}
