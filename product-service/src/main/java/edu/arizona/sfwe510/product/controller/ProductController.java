package edu.arizona.sfwe510.product.controller;

import java.net.URI;
import java.util.List;

import javax.annotation.security.RolesAllowed;
import javax.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import edu.arizona.sfwe510.product.dto.ProductRequest;
import edu.arizona.sfwe510.product.model.Category;
import edu.arizona.sfwe510.product.model.Product;
import edu.arizona.sfwe510.product.service.ProductService;

@RestController
@RequestMapping("/api/products")
public class ProductController {

	private final ProductService service;

	public ProductController(ProductService service) {
		this.service = service;
	}

	@RolesAllowed({"ADMIN", "USER"})
	@GetMapping
	public List<Product> list(@RequestParam(required = false) Category category) {
		return category == null ? service.getAll() : service.findByCategory(category);
	}

	@RolesAllowed({"ADMIN", "USER"})
	@GetMapping("/{id}")
	public Product get(@PathVariable Long id) {
		return service.getById(id);
	}

	// Catalog changes are admin-only.
	@RolesAllowed("ADMIN")
	@PostMapping
	public ResponseEntity<Product> create(@Valid @RequestBody ProductRequest request) {
		Product created = service.create(request);
		URI location = ServletUriComponentsBuilder.fromCurrentRequest()
				.path("/{id}").buildAndExpand(created.getId()).toUri();
		return ResponseEntity.created(location).body(created);
	}

	@RolesAllowed("ADMIN")
	@PutMapping("/{id}")
	public Product update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
		return service.update(id, request);
	}

	@RolesAllowed("ADMIN")
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		service.delete(id);
		return ResponseEntity.noContent().build();
	}
}
