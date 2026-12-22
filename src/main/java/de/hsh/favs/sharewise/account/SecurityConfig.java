package de.hsh.favs.sharewise.account;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Every service checks the token itself (architecture design, section 7): it is an OAuth2
 * resource server against Keycloak, every request needs a valid access token except
 * {@code /actuator/health}, and the caller's claims are extracted from the token.
 * Stateless and without CSRF protection, because the token comes in the
 * {@code Authorization} header from the gateway. A missing or refused token gets the
 * contract's 401 problem, code UNAUTHENTICATED. This service uses no RabbitMQ messaging.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

	private static final String UNAUTHENTICATED_BODY = "{\"type\":\"about:blank\",\"title\":\"Unauthorized\","
			+ "\"status\":401,\"code\":\"UNAUTHENTICATED\",\"detail\":\"Missing or invalid token\"}";

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, Converter<Jwt, AbstractAuthenticationToken> caller)
			throws Exception {
		AuthenticationEntryPoint unauthenticated = (request, response, refused) -> writeUnauthenticated(response);
		return http.csrf(csrf -> csrf.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(requests -> requests
				// the error dispatch keeps Spring's status (404, 405) instead of a 401
				.dispatcherTypeMatchers(DispatcherType.ERROR)
				.permitAll()
				.requestMatchers("/actuator/health", "/actuator/health/**")
				.permitAll()
				.anyRequest()
				.authenticated())
			.oauth2ResourceServer(server -> server.authenticationEntryPoint(unauthenticated)
				.jwt(jwt -> jwt.jwtAuthenticationConverter(caller)))
			.exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(unauthenticated))
			.build();
	}

	private static void writeUnauthenticated(HttpServletResponse response) throws IOException {
		response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
		response.setHeader("WWW-Authenticate", "Bearer");
		response.setContentType("application/problem+json");
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write(UNAUTHENTICATED_BODY);
	}

}
