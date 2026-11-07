package edu.arizona.sfwe510.order.exception;

/**
 * An order line references a product id the catalog does not have.
 */
public class ProductNotFoundException extends RuntimeException {

	public ProductNotFoundException(String message) {
		super(message);
	}
}
