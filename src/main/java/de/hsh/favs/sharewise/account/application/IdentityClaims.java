package de.hsh.favs.sharewise.account.application;

import de.hsh.favs.sharewise.account.domain.UserId;

/**
 * The claims of a validated Keycloak access token that the account service uses: the
 * subject (parsed into {@link UserId}), the email and the two name claims of C7. Plain
 * text for the non-id claims, because the token is not trusted to be well-formed beyond
 * its signature.
 */
public record IdentityClaims(UserId userId, String email, String name, String preferredUsername) {

}
