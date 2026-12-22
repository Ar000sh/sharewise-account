package de.hsh.favs.sharewise.account.domain;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.hsh.favs.sharewise.account.TestTokens;
import de.hsh.favs.sharewise.account.application.IdentityClaims;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.test.web.servlet.MockMvc;

/** Valid defaults for {@link Account} in unit, service and integration tests. */
public class AccountFixture {

	private static final Instant DEFAULT_TIME = Instant.parse("2027-06-01T10:00:00Z");

	private UUID id = UUID.randomUUID();

	private String email;

	private String username;

	private String displayName = "Alice Tester";

	private Instant registeredAt = DEFAULT_TIME;

	private AccountFixture(String username, String displayName, String email) {
		this.username = username;
		this.displayName = displayName;
		this.email = email;
	}

	public static AccountFixture alice() {
		return new AccountFixture("alice", "Alice", "alice@example.com")
			.withId(UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001"));
	}

	/**
	 * Creates a fixture with unique username and email so integration tests can share one
	 * PostgreSQL database safely.
	 */
	public static AccountFixture unique(String firstName) {
		String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
		String base = firstName.toLowerCase(Locale.ROOT);
		return new AccountFixture(base + suffix, firstName + " Tester", base + "-" + suffix + "@example.com");
	}

	/**
	 * Registers a new user by calling {@code GET /me} with a signed test token, just like
	 * the first login through the gateway does.
	 */
	public static AccountFixture signUp(MockMvc mvc, String firstName) throws Exception {
		AccountFixture fixture = unique(firstName);
		mvc.perform(get("/me").header("Authorization", fixture.bearer())).andExpect(status().isOk());
		return fixture;
	}

	public AccountFixture withId(UUID id) {
		this.id = id;
		return this;
	}

	public AccountFixture withEmail(String email) {
		this.email = email;
		return this;
	}

	public AccountFixture withUsername(String username) {
		this.username = username;
		return this;
	}

	public AccountFixture withDisplayName(String displayName) {
		this.displayName = displayName;
		return this;
	}

	public AccountFixture withRegisteredAt(Instant registeredAt) {
		this.registeredAt = registeredAt;
		return this;
	}

	public UUID id() {
		return id;
	}

	public String idString() {
		return id.toString();
	}

	public UserId userId() {
		return new UserId(id);
	}

	public String email() {
		return email;
	}

	public String username() {
		return username;
	}

	public String displayName() {
		return displayName;
	}

	public IdentityClaims claims() {
		return new IdentityClaims(userId(), email, displayName, username);
	}

	public UserProfile profile() {
		return new UserProfile(userId(), displayName, username);
	}

	public String bearer() {
		return TestTokens.bearer(userId(), email, displayName, username);
	}

	public Account build() {
		return Account.registerFromIdentityProvider(userId(), new Email(email), new Username(username),
				new DisplayName(displayName), registeredAt);
	}

}
