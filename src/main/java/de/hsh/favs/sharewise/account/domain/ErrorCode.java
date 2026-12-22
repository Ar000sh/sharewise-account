package de.hsh.favs.sharewise.account.domain;

/**
 * Stable error codes of the API contract (docs/api/openapi.yaml in sharewise) answered by
 * the account service, with their HTTP status.
 */
public enum ErrorCode {

	BAD_REQUEST(400), UNAUTHENTICATED(401), ACCOUNT_NOT_FOUND(404);

	private final int status;

	ErrorCode(int status) {
		this.status = status;
	}

	public int status() {
		return status;
	}

}
