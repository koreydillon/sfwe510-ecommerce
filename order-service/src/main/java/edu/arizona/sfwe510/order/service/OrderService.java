package edu.arizona.sfwe510.order.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.arizona.sfwe510.order.dto.OrderItemRequest;
import edu.arizona.sfwe510.order.dto.OrderRequest;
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

	public OrderService(OrderRepository repository) {
		this.repository = repository;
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

	private BigDecimal computeTotal(Order order) {
		return order.getItems().stream()
				.map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
				.reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(2, RoundingMode.HALF_UP);
	}
}
