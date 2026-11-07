package edu.arizona.sfwe510.gateway.filters;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import reactor.core.publisher.Mono;

/**
 * Global pre-filter that logs who is calling which route, read from the bearer token.
 *
 * The gateway does not validate the token. It forwards the Authorization header
 * unchanged, and each service validates the token's signature with Keycloak's
 * realm key. Decoding the payload here is for logging only and must never be
 * used to make an authorization decision, because decoding does not verify it.
 */
@Component
public class TokenLoggingFilter implements GlobalFilter, Ordered {

	private static final Logger log = LoggerFactory.getLogger(TokenLoggingFilter.class);
	private static final ObjectMapper MAPPER = new ObjectMapper();

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
		String user = usernameFrom(auth);
		log.info("{} {} user={} bearerToken={}",
				exchange.getRequest().getMethod(),
				exchange.getRequest().getURI().getPath(),
				user,
				auth != null && auth.startsWith("Bearer ") ? "present, forwarded" : "absent");
		return chain.filter(exchange);
	}

	@Override
	public int getOrder() {
		return -1;
	}

	private static String usernameFrom(String authorization) {
		if (authorization == null || !authorization.startsWith("Bearer ")) {
			return "anonymous";
		}
		try {
			String[] parts = authorization.substring(7).split("\\.");
			if (parts.length < 2) {
				return "unreadable";
			}
			byte[] json = Base64.getUrlDecoder().decode(parts[1]);
			Map<String, Object> claims = MAPPER.readValue(new String(json, StandardCharsets.UTF_8),
					new TypeReference<Map<String, Object>>() { });
			Object name = claims.get("preferred_username");
			return name == null ? "unknown" : name.toString();
		} catch (Exception e) {
			return "unreadable";
		}
	}
}
