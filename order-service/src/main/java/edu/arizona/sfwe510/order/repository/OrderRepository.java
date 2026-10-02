package edu.arizona.sfwe510.order.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.arizona.sfwe510.order.model.Order;
import edu.arizona.sfwe510.order.model.OrderStatus;

public interface OrderRepository extends JpaRepository<Order, Long> {

	List<Order> findByCustomerEmail(String email);

	List<Order> findByStatus(OrderStatus status);
}
