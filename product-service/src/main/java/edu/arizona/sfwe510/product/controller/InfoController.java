package edu.arizona.sfwe510.product.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reports which configuration profile is live, as served by the config server.
 */
@RestController
public class InfoController {

	private final Environment env;

	@Value("${spring.application.name}")
	private String serviceName;

	@Value("${app.environment:unknown}")
	private String environment;

	@Value("${app.seed-data:false}")
	private boolean seedData;

	public InfoController(Environment env) {
		this.env = env;
	}

	@GetMapping("/api/info")
	public Map<String, Object> info() {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("service", serviceName);
		body.put("profile", String.join(",", env.getActiveProfiles()));
		body.put("environment", environment);
		body.put("seedData", seedData);
		return body;
	}
}
