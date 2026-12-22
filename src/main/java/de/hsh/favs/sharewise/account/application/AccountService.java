package de.hsh.favs.sharewise.account.application;

import de.hsh.favs.sharewise.account.domain.Account;
import de.hsh.favs.sharewise.account.domain.DisplayName;
import de.hsh.favs.sharewise.account.domain.DomainException;
import de.hsh.favs.sharewise.account.domain.Email;
import de.hsh.favs.sharewise.account.domain.ErrorCode;
import de.hsh.favs.sharewise.account.domain.UserId;
import de.hsh.favs.sharewise.account.domain.UserProfile;
import de.hsh.favs.sharewise.account.domain.Username;
import de.hsh.favs.sharewise.account.persistence.AccountRepository;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of the account aggregate: creating an account on the first {@code GET /me} of
 * a new Keycloak subject (D4), updating display names owned by ShareWise, and serving
 * profile lookups for the gateway. Blocking belongs to Keycloak, so there is no active
 * check here (architecture design, section 7).
 */
@Service
public class AccountService {

	private static final Logger log = LoggerFactory.getLogger(AccountService.class);

	private final AccountRepository accounts;

	private final Clock clock;

	AccountService(AccountRepository accounts, Clock clock) {
		this.accounts = accounts;
		this.clock = clock;
	}

	/**
	 * The profile of the account the token's subject belongs to. An unknown subject gets
	 * its account now; two concurrent first requests create it once (F1). A known account
	 * is never updated from the token (D10, C2).
	 * @throws DomainException UNAUTHENTICATED for a missing or malformed email (F9), a
	 * malformed username, or an email/username that already belongs to another account
	 * (F3); nothing is saved then
	 */
	@Transactional
	public UserProfile resolveOrCreate(IdentityClaims claims) {
		UUID id = claims.userId().value();
		Optional<Account> known = accounts.findById(id);
		if (known.isPresent()) {
			return toProfile(known.get());
		}
		Account created = Account.registerFromIdentityProvider(claims.userId(), parseEmail(claims.email()),
				parseUsername(claims.preferredUsername()),
				DisplayName.derive(claims.name(), claims.preferredUsername(), claims.email()), clock.instant());
		if (accounts.insertIfAbsent(created)) {
			return toProfile(created);
		}
		// Lost the race against a concurrent first request (its row is committed and
		// visible now), or the email/username belongs to an account with another id.
		return accounts.findById(id).map(AccountService::toProfile).orElseThrow(() -> {
			log.warn("Refused first login of subject {}: its email or username belongs to another account", id);
			return unauthenticated();
		});
	}

	/**
	 * Changes the caller's display name. The new name is owned by ShareWise and will not
	 * be overwritten by future identity provider tokens (D10, C2).
	 * @throws DomainException ACCOUNT_NOT_FOUND when no account exists for {@code userId}
	 */
	@Transactional
	public UserProfile changeDisplayName(UserId userId, DisplayName displayName) {
		Account account = accounts.findById(userId.value())
			.orElseThrow(() -> new DomainException(ErrorCode.ACCOUNT_NOT_FOUND, "Account not found"));
		account.changeDisplayName(displayName);
		accounts.save(account);
		return toProfile(account);
	}

	/**
	 * The profiles of the given people; unknown ids are left out.
	 */
	@Transactional(readOnly = true)
	public List<UserProfile> findProfiles(Set<UserId> userIds) {
		if (userIds.isEmpty()) {
			return List.of();
		}
		return accounts.findAllById(userIds.stream().map(UserId::value).toList())
			.stream()
			.map(AccountService::toProfile)
			.toList();
	}

	/**
	 * Exact lookup of an account by username or email, trimmed and case-insensitive. An
	 * {@code @} distinguishes email addresses from usernames; partial matches and
	 * wildcards never match.
	 * @throws DomainException ACCOUNT_NOT_FOUND when no account matches
	 */
	@Transactional(readOnly = true)
	public UserProfile lookupByIdentifier(String identifier) {
		String text = identifier == null ? "" : identifier.strip().toLowerCase(Locale.ROOT);
		if (text.isEmpty()) {
			throw new DomainException(ErrorCode.ACCOUNT_NOT_FOUND, "No account found");
		}
		Optional<Account> account = text.contains("@") ? accounts.findByEmail(text) : accounts.findByUsername(text);
		return account.map(AccountService::toProfile)
			.orElseThrow(() -> new DomainException(ErrorCode.ACCOUNT_NOT_FOUND, "No account found"));
	}

	static UserProfile toProfile(Account account) {
		return new UserProfile(account.userId(), account.displayName().value(), account.username().value());
	}

	private static Email parseEmail(String email) {
		try {
			return new Email(email);
		}
		catch (DomainException malformed) {
			throw unauthenticated();
		}
	}

	private static Username parseUsername(String username) {
		try {
			return new Username(username);
		}
		catch (DomainException malformed) {
			// The realm only lets valid usernames register; anything else is refused
			// instead of repaired.
			throw unauthenticated();
		}
	}

	private static DomainException unauthenticated() {
		return new DomainException(ErrorCode.UNAUTHENTICATED, "Missing or invalid token");
	}

}
