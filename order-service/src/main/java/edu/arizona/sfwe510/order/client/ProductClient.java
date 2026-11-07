package edu.arizona.sfwe510.order.client;

import org.keycloak.adapters.springsecurity.client.KeycloakRestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

import edu.arizona.sfwe510.order.exception.ProductNotFoundException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;

/**
 * Calls the product service through the gateway, never directly.
 *
 * Token propagation: KeycloakRestTemplate adds "Authorization: Bearer <token>" with the
 * token of the user who called the order service. The gateway forwards it, and the
 * product service validates it and applies its own @RolesAllowed rules.
 *
 * Resilience: @Retry (outer) retries connection errors and 5xx responses a few times,
 * which covers a replica that was just stopped. @CircuitBreaker (inner) stops calling
 * the catalog once most recent calls fail, so order requests fail fast instead of
 * piling up. When both give up, the fallback answers.
 */
@Component
public class ProductClient {

	private static final Logger log = LoggerFactory.getLogger(ProductClient.class);

	private final KeycloakRestTemplate restTemplate;
	private final String catalogUrl;

	public ProductClient(KeycloakRestTemplate restTemplate,
			@Value("${app.catalog-url:http://gateway-server:8072/api/products}") String catalogUrl) {
		this.restTemplate = restTemplate;
		this.catalogUrl = catalogUrl;
	}

	@Retry(name = "productService", fallbackMethod = "catalogUnavailable")
	@CircuitBreaker(name = "productService")
	public ProductSnapshot getProduct(Long productId) {
		try {
			ProductSnapshot product = restTemplate.getForObject(catalogUrl + "/{id}", ProductSnapshot.class, productId);
			log.debug("Fetched product {} from the catalog through the gateway", productId);
			return product;
		} catch (HttpClientErrorException.NotFound e) {
			// A missing product is a bad request, not an outage: no retry, no breaker trip.
			throw new ProductNotFoundException("Product " + productId + " does not exist in the catalog");
		}
	}

	@SuppressWarnings("unused")
	private ProductSnapshot catalogUnavailable(Long productId, Throwable t) {
		if (t instanceof ProductNotFoundException) {
			throw (ProductNotFoundException) t;
		}
		log.warn("Catalog unavailable for product {} ({}), using fallback", productId, t.toString());
		return ProductSnapshot.unavailable(productId);
	}
}
