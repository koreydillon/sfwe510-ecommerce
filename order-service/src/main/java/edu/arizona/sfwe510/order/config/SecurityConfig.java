package edu.arizona.sfwe510.order.config;

import org.keycloak.adapters.springsecurity.KeycloakConfiguration;
import org.keycloak.adapters.springsecurity.authentication.KeycloakAuthenticationProvider;
import org.keycloak.adapters.springsecurity.config.KeycloakWebSecurityConfigurerAdapter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.mapping.SimpleAuthorityMapper;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.keycloak.adapters.springsecurity.client.KeycloakClientRequestFactory;
import org.keycloak.adapters.springsecurity.client.KeycloakRestTemplate;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;

/**
 * Makes this service a Keycloak-protected resource.
 *
 * Authentication: every endpoint except /api/info and the health check needs a valid
 * bearer token issued by the ecommerce realm. The Keycloak adapter checks the token's
 * signature with the realm's public key, its expiry and its issuer.
 *
 * Authorization: jsr250Enabled turns on @RolesAllowed on the controller methods.
 * Roles come from the token's client roles for the ecommerce-app client
 * (keycloak.use-resource-role-mappings=true), and SimpleAuthorityMapper adds the
 * ROLE_ prefix so "ADMIN" in the token matches @RolesAllowed("ADMIN").
 */
@KeycloakConfiguration
@EnableGlobalMethodSecurity(jsr250Enabled = true)
public class SecurityConfig extends KeycloakWebSecurityConfigurerAdapter {

	@Autowired
	public void configureGlobal(AuthenticationManagerBuilder auth) {
		KeycloakAuthenticationProvider provider = keycloakAuthenticationProvider();
		provider.setGrantedAuthoritiesMapper(new SimpleAuthorityMapper());
		auth.authenticationProvider(provider);
	}

	// Stateless REST API: no HTTP session, every request carries its own token.
	@Bean
	@Override
	protected SessionAuthenticationStrategy sessionAuthenticationStrategy() {
		return new NullAuthenticatedSessionStrategy();
	}

	@Override
	protected void configure(HttpSecurity http) throws Exception {
		super.configure(http);
		http.sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
				.and()
			.authorizeRequests()
				.antMatchers("/api/info", "/actuator/health", "/actuator/info").permitAll()
				.anyRequest().authenticated()
				.and()
			.csrf().disable();
	}

	@Autowired
	private KeycloakClientRequestFactory keycloakClientRequestFactory;

	/**
	 * RestTemplate that copies the current caller's bearer token onto every outbound
	 * request, so the product service sees the same user and roles. Prototype scope,
	 * because each instance is bound to the request's security context.
	 */
	@Bean
	@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
	public KeycloakRestTemplate keycloakRestTemplate() {
		return new KeycloakRestTemplate(keycloakClientRequestFactory);
	}
}
