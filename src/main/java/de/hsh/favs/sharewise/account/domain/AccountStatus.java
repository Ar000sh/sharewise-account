package de.hsh.favs.sharewise.account.domain;

/**
 * Where an account is in its life (kept to match the domain diagram). Blocking and email
 * verification belong to the identity provider (Keycloak).
 */
public enum AccountStatus {

	PENDING_VERIFICATION, ACTIVE, LOCKED, DEACTIVATED

}
