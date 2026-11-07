package edu.arizona.sfwe510.order.controller;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

import javax.annotation.security.RolesAllowed;
import javax.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import edu.arizona.sfwe510.order.dto.OrderDetails;
import edu.arizona.sfwe510.order.dto.OrderRequest;
import edu.arizona.sfwe510.order.dto.StatusUpdateRequest;
import edu.arizona.sfwe510.order.model.Order;
import edu.arizona.sfwe510.order.model.OrderStatus;
import edu.arizona.sfwe510.order.service.OrderService;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

	private final OrderService service;

	public OrderController(OrderService service) {
		this.service = service;
	}

	@RolesAllowed({"ADMIN", "USER"})
	@GetMapping
	public List<Order> list(@RequestParam(required = false) String customerEmail,
			@RequestParam(required = false) OrderStatus status) {
		if (customerEmail != null) {
			List<Order> orders = service.findByCustomerEmail(customerEmail);
			return status == null ? orders
					: orders.stream().filter(o -> o.getStatus() == status).collect(Collectors.toList());
		}
		return status == null ? service.getAll() : service.findByStatus(status);
	}

	@RolesAllowed({"ADMIN", "USER"})
	@GetMapping("/{id}")
	public Order get(@PathVariable Long id) {
		return service.getById(id);
	}

	/**
	 * The order plus the live catalog entry for each item, fetched from the product
	 * service through the gateway with the caller's bearer token. Demonstrates token
	 * propagation across services.
	 */
	@RolesAllowed({"ADMIN", "USER"})
	@GetMapping("/{id}/details")
	public OrderDetails details(@PathVariable Long id) {
		return service.getDetails(id);
	}

	/**
	 * Customers and admins can place orders. Product name, SKU and price are looked up
	 * in the product service with the caller's own token, so the client cannot set prices.
	 */
	@RolesAllowed({"ADMIN", "USER"})
	@PostMapping
	public ResponseEntity<Order> create(@Valid @RequestBody OrderRequest request) {
		Order created = service.createFromCatalog(request);
		URI location = ServletUriComponentsBuilder.fromCurrentRequest()
				.path("/{id}").buildAndExpand(created.getId()).toUri();
		return ResponseEntity.created(location).body(created);
	}

	@RolesAllowed({"ADMIN", "USER"})
	@PutMapping("/{id}")
	public Order update(@PathVariable Long id, @Valid @RequestBody OrderRequest request) {
		return service.update(id, request);
	}

	// Fulfilment status is changed by staff only.
	@RolesAllowed("ADMIN")
	@PatchMapping("/{id}/status")
	public Order updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
		return service.updateStatus(id, request.getStatus());
	}

	@RolesAllowed("ADMIN")
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		service.delete(id);
		return ResponseEntity.noContent().build();
	}
}
