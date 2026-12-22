package de.hsh.favs.sharewise.account.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.hsh.favs.sharewise.account.ServiceIntegrationTest;
import de.hsh.favs.sharewise.account.TestTokens;
import de.hsh.favs.sharewise.account.domain.AccountFixture;
import de.hsh.favs.sharewise.account.domain.UserId;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * API contract of {@code /me}, {@code /users} and {@code /users/lookup} through the whole
 * stack down to PostgreSQL 17, using signed test tokens.
 */
@ServiceIntegrationTest
class AccountControllerTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JsonMapper json;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void meCreatesAndReturnsTheProfileOfTheTokensAccount() throws Exception {
		// given
		AccountFixture dana = AccountFixture.unique("Dana");

		// when
		JsonNode body = json.readTree(mvc.perform(get("/me").header("Authorization", dana.bearer()))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString());

		// then
		assertThat(body.propertyNames()).containsExactlyInAnyOrder("userId", "displayName", "username");
		assertThat(body.get("userId").asString()).isEqualTo(dana.idString());
		assertThat(body.get("displayName").asString()).isEqualTo("Dana Tester");
		assertThat(body.get("username").asString()).isEqualTo(dana.username());
	}

	@Test
	void meDoesNotOverwriteTheStoredDisplayNameWithChangedTokenClaims() throws Exception {
		// given
		AccountFixture lena = AccountFixture.signUp(mvc, "Lena");
		String tokenWithNewName = TestTokens.bearer(lena.userId(), lena.email(), "Different Name", lena.username());

		// when / then
		mvc.perform(get("/me").header("Authorization", tokenWithNewName))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value(lena.displayName()));
	}

	@Test
	void meWithMissingOrMalformedEmailIs401AndInsertsNothing() throws Exception {
		// given
		AccountFixture invalid = AccountFixture.unique("Invalid");
		String token = TestTokens.bearer(invalid.userId(), "not-an-email", invalid.displayName(), invalid.username());

		// when / then
		mvc.perform(get("/me").header("Authorization", token))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		assertThat(countById(invalid.id())).isZero();
	}

	@Test
	void meWithMalformedUsernameIs401AndInsertsNothing() throws Exception {
		// given
		AccountFixture invalid = AccountFixture.unique("BadName");
		String token = TestTokens.bearer(invalid.userId(), invalid.email(), invalid.displayName(), "bad@username");

		// when / then
		mvc.perform(get("/me").header("Authorization", token))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		assertThat(countById(invalid.id())).isZero();
	}

	@Test
	void meWithAnotherSubjectsExistingEmailOrUsernameIs401AndInsertsNothing() throws Exception {
		// given
		AccountFixture existing = AccountFixture.signUp(mvc, "Existing");
		AccountFixture otherEmail = AccountFixture.unique("DupEmail").withEmail(existing.email());
		AccountFixture otherUsername = AccountFixture.unique("DupUser").withUsername(existing.username());

		// when / then
		mvc.perform(get("/me").header("Authorization", otherEmail.bearer()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		mvc.perform(get("/me").header("Authorization", otherUsername.bearer()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		assertThat(countById(otherEmail.id())).isZero();
		assertThat(countById(otherUsername.id())).isZero();
	}

	@Test
	void patchMeChangesTheDisplayNameAndPersistsIt() throws Exception {
		// given
		AccountFixture lena = AccountFixture.signUp(mvc, "Lena");

		// when
		mvc.perform(
				patch("/me").header("Authorization", lena.bearer()).contentType(MediaType.APPLICATION_JSON).content("""
						{"displayName": "  Lena M.  "}"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.userId").value(lena.idString()))
			.andExpect(jsonPath("$.displayName").value("Lena M."))
			.andExpect(jsonPath("$.username").value(lena.username()));

		// then
		mvc.perform(get("/me").header("Authorization", lena.bearer()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value("Lena M."));
	}

	@Test
	void patchMeBeforeFirstGetMeIs404AccountNotFound() throws Exception {
		// given
		AccountFixture newcomer = AccountFixture.unique("Newcomer");

		// when / then
		mvc.perform(patch("/me").header("Authorization", newcomer.bearer())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"displayName": "New Name"}"""))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
			.andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
		assertThat(countById(newcomer.id())).isZero();
	}

	@Test
	void patchMeWithBlankDisplayNameIs400BadRequest() throws Exception {
		// given
		AccountFixture nina = AccountFixture.signUp(mvc, "Nina");

		// when / then
		mvc.perform(
				patch("/me").header("Authorization", nina.bearer()).contentType(MediaType.APPLICATION_JSON).content("""
						{"displayName": "   "}"""))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
			.andExpect(jsonPath("$.code").value("BAD_REQUEST"));
	}

	@Test
	void patchMeWithTooLongDisplayNameIs400BadRequest() throws Exception {
		// given
		AccountFixture paul = AccountFixture.signUp(mvc, "Paul");
		String tooLong = "a".repeat(101);

		// when / then
		mvc.perform(patch("/me").header("Authorization", paul.bearer())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"displayName\": \"" + tooLong + "\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
			.andExpect(jsonPath("$.code").value("BAD_REQUEST"));
	}

	@Test
	void patchMeWithoutATokenIs401Unauthenticated() throws Exception {
		mvc.perform(patch("/me").contentType(MediaType.APPLICATION_JSON).content("""
				{"displayName": "Alice"}"""))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void usersReturnsTheNamesOfTheGivenIds() throws Exception {
		// given
		AccountFixture alice = AccountFixture.signUp(mvc, "Alice");
		AccountFixture bob = AccountFixture.signUp(mvc, "Bob");

		// when
		JsonNode people = json.readTree(users(alice, alice.idString() + "," + bob.idString()).andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString());

		// then
		assertThat(people).hasSize(2);
		JsonNode foundBob = people.valueStream()
			.filter(person -> person.get("userId").asString().equals(bob.idString()))
			.findFirst()
			.orElseThrow();
		assertThat(foundBob.propertyNames()).containsExactlyInAnyOrder("userId", "displayName", "username");
		assertThat(foundBob.get("displayName").asString()).isEqualTo(bob.displayName());
		assertThat(foundBob.get("username").asString()).isEqualTo(bob.username());
	}

	@Test
	void usersLeavesAnUnknownIdOut() throws Exception {
		// given
		AccountFixture alice = AccountFixture.signUp(mvc, "Alice");

		// when / then
		users(alice, UUID.randomUUID() + "," + alice.idString()).andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].userId").value(alice.idString()));
	}

	@Test
	void usersAnswersUpToFiftyIds() throws Exception {
		// given
		AccountFixture alice = AccountFixture.signUp(mvc, "Alice");

		// when / then
		users(alice, randomIds(50)).andExpect(status().isOk());
		users(alice, randomIds(51)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("BAD_REQUEST"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "not-a-uuid" })
	void usersWithoutOrWithMalformedIdsIs400(String ids) throws Exception {
		// given
		AccountFixture alice = AccountFixture.signUp(mvc, "Alice");

		// when / then
		users(alice, ids).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"));
	}

	@Test
	void usersWithoutTheParameterIs400() throws Exception {
		// given
		AccountFixture alice = AccountFixture.signUp(mvc, "Alice");

		// when / then
		mvc.perform(get("/users").header("Authorization", alice.bearer()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("BAD_REQUEST"));
	}

	@Test
	void usersDoesNotCreateAnAccountForABrandNewCallerToken() throws Exception {
		// given
		AccountFixture caller = AccountFixture.unique("ReadOnly");

		// when / then
		users(caller, UUID.randomUUID().toString()).andExpect(status().isOk());
		assertThat(countById(caller.id())).isZero();
	}

	@Test
	void lookupFindsByExactUsernameAndEmailIgnoringCaseAndSpacesWithoutExposingEmail() throws Exception {
		// given
		AccountFixture gina = AccountFixture.signUp(mvc, "Gina");

		// when
		JsonNode byUsername = json
			.readTree(lookup(gina, " " + gina.username().toUpperCase() + " ").andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString());
		JsonNode byEmail = json.readTree(lookup(gina, " " + gina.email().toUpperCase() + " ").andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString());

		// then
		assertThat(byUsername.propertyNames()).containsExactlyInAnyOrder("userId", "displayName", "username");
		assertThat(byUsername.get("userId").asString()).isEqualTo(gina.idString());
		assertThat(byUsername.get("displayName").asString()).isEqualTo(gina.displayName());
		assertThat(byUsername.get("username").asString()).isEqualTo(gina.username());
		assertThat(byEmail).isEqualTo(byUsername);
	}

	@ParameterizedTest
	@ValueSource(strings = { "%", "_", "gin%", "@", "nobody-here-at-all" })
	void lookupWithWildcardsOrUnknownIdentifierIs404AccountNotFound(String q) throws Exception {
		// given
		AccountFixture gina = AccountFixture.signUp(mvc, "Gina");

		// when / then
		lookup(gina, q).andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
			.andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "   " })
	void lookupWithBlankQueryIs400BadRequest(String q) throws Exception {
		// given
		AccountFixture alice = AccountFixture.signUp(mvc, "Alice");

		// when / then
		lookup(alice, q).andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
			.andExpect(jsonPath("$.code").value("BAD_REQUEST"));
	}

	@Test
	void lookupWithMissingOrTooLongQueryIs400BadRequest() throws Exception {
		// given
		AccountFixture alice = AccountFixture.signUp(mvc, "Alice");

		// when / then
		mvc.perform(get("/users/lookup").header("Authorization", alice.bearer()))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
			.andExpect(jsonPath("$.code").value("BAD_REQUEST"));
		lookup(alice, "a".repeat(255)).andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
			.andExpect(jsonPath("$.code").value("BAD_REQUEST"));
	}

	@Test
	void lookupDoesNotCreateAnAccountForABrandNewCallerToken() throws Exception {
		// given
		UserId caller = new UserId(UUID.randomUUID());

		// when / then
		mvc.perform(get("/users/lookup").param("q", "nobody").header("Authorization", TestTokens.bearer(caller)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
		assertThat(countById(caller.value())).isZero();
	}

	private ResultActions users(AccountFixture caller, String ids) throws Exception {
		return mvc.perform(get("/users").param("ids", ids).header("Authorization", caller.bearer()));
	}

	private ResultActions lookup(AccountFixture caller, String q) throws Exception {
		return mvc.perform(get("/users/lookup").param("q", q).header("Authorization", caller.bearer()));
	}

	private int countById(UUID id) {
		Integer count = jdbc.queryForObject("select count(*) from accounts where id = ?", Integer.class, id);
		return count == null ? 0 : count;
	}

	private static String randomIds(int count) {
		return Stream.generate(() -> UUID.randomUUID().toString()).limit(count).collect(Collectors.joining(","));
	}

}
