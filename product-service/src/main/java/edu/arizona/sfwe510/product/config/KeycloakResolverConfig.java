package edu.arizona.sfwe510.product.config;

import org.keycloak.adapters.springboot.KeycloakSpringBootConfigResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Reads the keycloak.* settings from Spring Boot properties (served by the config
 * server) instead of a keycloak.json file. Kept in its own class to avoid a circular
 * bean reference with SecurityConfig on Spring Boot 2.2.
 */
@Configuration
public class KeycloakResolverConfig {

	@Bean
	public KeycloakSpringBootConfigResolver keycloakConfigResolver() {
		return new KeycloakSpringBootConfigResolver();
	}
}
