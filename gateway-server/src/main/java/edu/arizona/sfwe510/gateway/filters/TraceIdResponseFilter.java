package edu.arizona.sfwe510.gateway.filters;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import brave.Span;
import brave.Tracer;
import reactor.core.publisher.Mono;

/**
 * Returns the Sleuth trace ID to the caller in the X-Trace-Id response header, so any
 * request can be looked up in Zipkin (http://<host>:9411/zipkin/traces/<id>).
 */
@Component
public class TraceIdResponseFilter implements GlobalFilter {

	static final String HEADER = "X-Trace-Id";
	private static final String SLEUTH_SPAN_ATTRIBUTE =
			"org.springframework.cloud.sleuth.instrument.web.TraceWebFilter.TRACE";

	private final Tracer tracer;

	public TraceIdResponseFilter(Tracer tracer) {
		this.tracer = tracer;
	}

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		final String traceId = traceIdOf(tracer.currentSpan(), exchange.getAttribute(SLEUTH_SPAN_ATTRIBUTE));
		// Headers become read-only once the response is committed, so add it just before.
		exchange.getResponse().beforeCommit(() -> {
			String id = traceId != null ? traceId : traceIdOf(tracer.currentSpan(), null);
			if (id != null) {
				exchange.getResponse().getHeaders().set(HEADER, id);
			}
			return Mono.empty();
		});
		return chain.filter(exchange);
	}

	private static String traceIdOf(Span current, Object fromExchange) {
		if (current != null) {
			return current.context().traceIdString();
		}
		if (fromExchange instanceof Span) {
			return ((Span) fromExchange).context().traceIdString();
		}
		return null;
	}
}
