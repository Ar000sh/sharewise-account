package de.hsh.favs.sharewise.account.application;

import de.hsh.favs.sharewise.account.domain.UserId;
import java.util.List;
import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Extracts {@link IdentityClaims} from a validated Keycloak access token without touching
 * the database. A missing or non-UUID subject is refused with 401 UNAUTHENTICATED. Only
 * {@code GET /me} creates the account on first login, so read endpoints stay strictly
 * read-only (architecture design, section 7).
 */
@Component
class JwtCallerConverter implements Converter<Jwt, AbstractAuthenticationToken> {

	@Override
	public AbstractAuthenticationToken convert(Jwt jwt) {
		var claims = new IdentityClaims(parseSubject(jwt.getSubject()), jwt.getClaimAsString("email"),
				jwt.getClaimAsString("name"), jwt.getClaimAsString("preferred_username"));
		return new PreAuthenticatedAuthenticationToken(claims, jwt, List.of());
	}

	private static UserId parseSubject(String subject) {
		if (subject == null) {
			throw new InvalidBearerTokenException("The token has no subject");
		}
		try {
			return new UserId(UUID.fromString(subject));
		}
		catch (IllegalArgumentException ex) {
			throw new InvalidBearerTokenException("The token's subject is not a user id", ex);
		}
	}

}
