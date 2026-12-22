package de.hsh.favs.sharewise.account.domain;

/**
 * Read model of an account returned to the application and web layers: no email and no
 * status (blocking belongs to Keycloak, architecture design section 7).
 */
public record UserProfile(UserId userId, String displayName, String username) {

}
