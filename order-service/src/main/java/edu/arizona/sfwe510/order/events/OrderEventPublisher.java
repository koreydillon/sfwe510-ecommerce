package edu.arizona.sfwe510.order.events;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.stream.annotation.EnableBinding;
import org.springframework.cloud.stream.messaging.Source;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import edu.arizona.sfwe510.order.model.Order;
import edu.arizona.sfwe510.order.model.OrderItem;

/**
 * Publishes an ORDER_PLACED message to Kafka (Spring Cloud Stream output channel, topic
 * orderEvents) for every order a customer places. Sleuth adds the trace headers to the
 * message, so the product service's handling shows up in the same Zipkin trace.
 */
@Component
@EnableBinding(Source.class)
public class OrderEventPublisher {

	private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

	private final Source source;

	@Value("${spring.cloud.stream.bindings.output.destination:orderEvents}")
	private String topic;

	public OrderEventPublisher(Source source) {
		this.source = source;
	}

	public void orderPlaced(Order order) {
		OrderPlacedEvent event = new OrderPlacedEvent();
		event.setOrderId(order.getId());
		event.setCustomerEmail(order.getCustomerEmail());
		event.setTotalAmount(order.getTotalAmount());
		event.setPlacedAt(Instant.now());
		for (OrderItem item : order.getItems()) {
			event.getItems().add(new OrderPlacedEvent.Line(item.getProductId(), item.getQuantity()));
		}
		try {
			source.output().send(MessageBuilder.withPayload(event).build());
			log.info("Published {} for order {} ({} line(s)) to topic {}", event.getType(), order.getId(),
					event.getItems().size(), topic);
		} catch (RuntimeException ex) {
			// The order is already saved; a messaging outage must not fail the customer's request.
			log.error("Could not publish {} for order {}: {}", event.getType(), order.getId(), ex.getMessage());
		}
	}
}
