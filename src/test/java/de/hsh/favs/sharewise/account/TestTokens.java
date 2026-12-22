package de.hsh.favs.sharewise.account;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import de.hsh.favs.sharewise.account.domain.UserId;
import java.time.Instant;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Access tokens for tests, signed with a key of their own that only the test context
 * accepts. The service's repository has no Keycloak realm and no sign-up, so it cannot
 * ask Keycloak for a token; the whole security chain still runs, including the check of
 * the signature (conventions 02 of the sharewise repository). Real Keycloak tokens are
 * proved by the end-to-end run there.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestTokens {

	private static final RSAKey KEY = newKey();

	@Bean
	JwtDecoder testJwtDecoder() throws JOSEException {
		return NimbusJwtDecoder.withPublicKey(KEY.toRSAPublicKey()).build();
	}

	/** The {@code Authorization} header of a signed-in person with identity claims. */
	public static String bearer(UserId user, String email, String name, String preferredUsername) {
		return sign(KEY, user.value().toString(), email, name, preferredUsername);
	}

	/** A minimal subject-only token, for read endpoints and security checks. */
	public static String bearer(UserId user) {
		return bearerWithSubject(user.value().toString());
	}

	/** A validly signed token with any subject, or none when {@code subject} is null. */
	public static String bearerWithSubject(String subject) {
		return sign(KEY, subject, null, null, null);
	}

	/** A token somebody else signed. */
	public static String bearerSignedWithAnotherKey(UserId user) {
		return sign(newKey(), user.value().toString(), null, null, null);
	}

	private static String sign(RSAKey key, String subject, String email, String name, String preferredUsername) {
		Instant now = Instant.now();
		JwtClaimsSet.Builder claims = JwtClaimsSet.builder().issuedAt(now).expiresAt(now.plusSeconds(600));
		if (subject != null) {
			claims.subject(subject);
		}
		if (email != null) {
			claims.claim("email", email);
		}
		if (name != null) {
			claims.claim("name", name);
		}
		if (preferredUsername != null) {
			claims.claim("preferred_username", preferredUsername);
		}
		var encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
		return "Bearer " + encoder.encode(JwtEncoderParameters.from(claims.build())).getTokenValue();
	}

	private static RSAKey newKey() {
		try {
			return new RSAKeyGenerator(2048).keyID("test").generate();
		}
		catch (JOSEException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
