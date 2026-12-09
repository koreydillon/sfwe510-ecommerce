package edu.arizona.sfwe510.order.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.keycloak.KeycloakPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.arizona.sfwe510.order.client.ProductClient;
import edu.arizona.sfwe510.order.client.ProductSnapshot;
import edu.arizona.sfwe510.order.dto.OrderDetails;
import edu.arizona.sfwe510.order.dto.OrderItemRequest;
import edu.arizona.sfwe510.order.dto.OrderRequest;
import edu.arizona.sfwe510.order.events.OrderEventPublisher;
import edu.arizona.sfwe510.order.exception.CatalogUnavailableException;
import edu.arizona.sfwe510.order.exception.ProductNotFoundException;
import edu.arizona.sfwe510.order.exception.ResourceNotFoundException;
import edu.arizona.sfwe510.order.model.Order;
import edu.arizona.sfwe510.order.model.OrderItem;
import edu.arizona.sfwe510.order.model.OrderStatus;
import edu.arizona.sfwe510.order.repository.OrderRepository;

@Service
@Transactional
public class OrderService {

	private static final Logger log = LoggerFactory.getLogger(OrderService.class);

	private final OrderRepository repository;
	private final ProductClient productClient;
	private final OrderEventPublisher events;

	public OrderService(OrderRepository repository, ProductClient productClient, OrderEventPublisher events) {
		this.repository = repository;
		this.productClient = productClient;
		this.events = events;
	}

	@Transactional(readOnly = true)
	public List<Order> getAll() {
		return repository.findAll();
	}

	@Transactional(readOnly = true)
	public List<Order> findByCustomerEmail(String email) {
		return repository.findByCustomerEmail(email);
	}

	@Transactional(readOnly = true)
	public List<Order> findByStatus(OrderStatus status) {
		return repository.findByStatus(status);
	}

	@Transactional(readOnly = true)
	public Order getById(Long id) {
		return repository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Order " + id + " not found"));
	}

	public Order create(OrderRequest request) {
		Order order = new Order();
		order.setCustomerEmail(request.getCustomerEmail());
		order.setStatus(request.getStatus() == null ? OrderStatus.PENDING : request.getStatus());
		replaceItems(order, request.getItems());
		Order saved = repository.save(order);
		log.debug("Created order {} for {} totaling {}", saved.getId(), saved.getCustomerEmail(), saved.getTotalAmount());
		return saved;
	}

	/**
	 * Creates an order for an authenticated caller. Each line's sku, name and price come
	 * from the product service, called through the gateway with the caller's token.
	 * The seed data path calls create() directly because no user token exists at startup.
	 */
	public Order createFromCatalog(OrderRequest request) {
		for (OrderItemRequest item : request.getItems()) {
			ProductSnapshot product = productClient.getProduct(item.getProductId());
			if (product.isFromCatalog()) {
				if (!product.isActive()) {
					throw new ProductNotFoundException("Product " + product.getId() + " is no longer sold");
				}
				item.setProductSku(product.getSku());
				item.setProductName(product.getName());
				item.setUnitPrice(product.getPrice());
			} else if (item.getProductSku() == null || item.getProductName() == null || item.getUnitPrice() == null) {
				throw new CatalogUnavailableException("The catalog is temporarily unavailable. Try again shortly.");
			} else {
				log.warn("Catalog down, accepting client snapshot for product {}", item.getProductId());
			}
		}
		Order saved = create(request);
		// Phase 3: tell the catalog asynchronously, over Kafka, so it can reserve the stock.
		events.orderPlaced(saved);
		return saved;
	}

	/**
	 * The order plus the live catalog entry for each product in it.
	 */
	@Transactional(readOnly = true)
	public OrderDetails getDetails(Long id) {
		Order order = getById(id);
		Map<Long, ProductSnapshot> catalog = new LinkedHashMap<>();
		for (OrderItem item : order.getItems()) {
			catalog.computeIfAbsent(item.getProductId(), productClient::getProduct);
		}
		return new OrderDetails(currentUsername(), order, catalog);
	}

	public Order update(Long id, OrderRequest request) {
		Order order = getById(id);
		order.setCustomerEmail(request.getCustomerEmail());
		if (request.getStatus() != null) {
			order.setStatus(request.getStatus());
		}
		replaceItems(order, request.getItems());
		log.debug("Updated order {}, new total {}", id, order.getTotalAmount());
		return repository.saveAndFlush(order);
	}

	public Order updateStatus(Long id, OrderStatus status) {
		Order order = getById(id);
		order.setStatus(status);
		log.debug("Order {} status changed to {}", id, status);
		return repository.saveAndFlush(order);
	}

	public void delete(Long id) {
		Order order = getById(id);
		repository.delete(order);
		log.debug("Deleted order {}", id);
	}

	private void replaceItems(Order order, List<OrderItemRequest> requests) {
		order.clearItems();
		for (OrderItemRequest r : requests) {
			OrderItem item = new OrderItem();
			item.setProductId(r.getProductId());
			item.setProductSku(r.getProductSku());
			item.setProductName(r.getProductName());
			item.setUnitPrice(r.getUnitPrice());
			item.setQuantity(r.getQuantity());
			order.addItem(item);
		}
		order.setTotalAmount(computeTotal(order));
	}

	private static String currentUsername() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth != null && auth.getPrincipal() instanceof KeycloakPrincipal) {
			KeycloakPrincipal<?> principal = (KeycloakPrincipal<?>) auth.getPrincipal();
			return principal.getKeycloakSecurityContext().getToken().getPreferredUsername();
		}
		return auth == null ? "anonymous" : auth.getName();
	}

	private BigDecimal computeTotal(Order order) {
		return order.getItems().stream()
				.map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
				.reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(2, RoundingMode.HALF_UP);
	}
}
