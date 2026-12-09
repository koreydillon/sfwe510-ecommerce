package edu.arizona.sfwe510.product.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.stream.annotation.EnableBinding;
import org.springframework.cloud.stream.annotation.StreamListener;
import org.springframework.cloud.stream.messaging.Sink;
import org.springframework.stereotype.Component;

import edu.arizona.sfwe510.product.service.ProductService;

/**
 * Consumes ORDER_PLACED messages from Kafka (Spring Cloud Stream input channel, topic
 * orderEvents, consumer group productGroup) and reserves the ordered stock. With the
 * consumer group, each message is handled by exactly one product-service instance even
 * when the service is scaled out.
 */
@Component
@EnableBinding(Sink.class)
public class OrderEventListener {

	private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);

	private final ProductService productService;

	@Value("${spring.cloud.stream.bindings.input.destination:orderEvents}")
	private String topic;

	public OrderEventListener(ProductService productService) {
		this.productService = productService;
	}

	@StreamListener(Sink.INPUT)
	public void onOrderEvent(OrderPlacedEvent event) {
		log.info("Received {} for order {} from topic {} ({} line(s))", event.getType(), event.getOrderId(),
				topic, event.getItems().size());
		if (!OrderPlacedEvent.TYPE.equals(event.getType())) {
			return;
		}
		for (OrderPlacedEvent.Line line : event.getItems()) {
			if (line.getProductId() != null && line.getQuantity() != null) {
				productService.reserveStock(line.getProductId(), line.getQuantity());
			}
		}
	}
}
