package de.hsh.favs.sharewise.account.web;

import de.hsh.favs.sharewise.account.application.AccountService;
import de.hsh.favs.sharewise.account.application.IdentityClaims;
import de.hsh.favs.sharewise.account.domain.DisplayName;
import de.hsh.favs.sharewise.account.domain.UserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Current account endpoints ({@code /me}), batch display names ({@code /users}) and exact
 * lookup for the invite form ({@code /users/lookup}). Sign-up and sign-in happen at
 * Keycloak; the first call of {@code GET /me} after login creates the account (D4).
 */
@RestController
class AccountController {

	private final AccountService accounts;

	AccountController(AccountService accounts) {
		this.accounts = accounts;
	}

	@GetMapping("/me")
	UserResponse me(@AuthenticationPrincipal IdentityClaims caller) {
		return UserResponse.of(accounts.resolveOrCreate(caller));
	}

	@PatchMapping("/me")
	UserResponse changeDisplayName(@AuthenticationPrincipal IdentityClaims caller,
			@Valid @RequestBody ChangeDisplayNameRequest request) {
		return UserResponse.of(accounts.changeDisplayName(caller.userId(), new DisplayName(request.displayName())));
	}

	/**
	 * The names of the given people; an id without an account is left out. The other
	 * services send ids only, so the page asks here for the names it shows.
	 */
	@GetMapping("/users")
	List<UserSummaryResponse> users(@RequestParam @Size(min = 1, max = 50) Set<UUID> ids) {
		return accounts.findProfiles(ids.stream().map(UserId::new).collect(Collectors.toSet()))
			.stream()
			.map(UserSummaryResponse::of)
			.toList();
	}

	/**
	 * Exact lookup by username or email for the invite form. Never exposes the email
	 * address in the response; an unknown identifier is 404 ACCOUNT_NOT_FOUND.
	 */
	@GetMapping("/users/lookup")
	UserSummaryResponse lookup(@RequestParam @NotBlank @Size(max = 254) String q) {
		return UserSummaryResponse.of(accounts.lookupByIdentifier(q));
	}

}
