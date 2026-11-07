package edu.arizona.sfwe510.order.exception;

/**
 * The catalog could not be reached and the request carried no product snapshot to fall back on.
 */
public class CatalogUnavailableException extends RuntimeException {

	public CatalogUnavailableException(String message) {
		super(message);
	}
}
