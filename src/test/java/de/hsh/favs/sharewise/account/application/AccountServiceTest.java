package de.hsh.favs.sharewise.account.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.hsh.favs.sharewise.account.domain.Account;
import de.hsh.favs.sharewise.account.domain.AccountFixture;
import de.hsh.favs.sharewise.account.domain.DisplayName;
import de.hsh.favs.sharewise.account.domain.DomainException;
import de.hsh.favs.sharewise.account.domain.ErrorCode;
import de.hsh.favs.sharewise.account.domain.UserProfile;
import de.hsh.favs.sharewise.account.persistence.AccountRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

	static final Instant NOW = Instant.parse("2027-06-01T10:00:00Z");

	@Mock
	AccountRepository accounts;

	AccountService service;

	AccountFixture alice = AccountFixture.alice();

	@BeforeEach
	void setUp() {
		service = new AccountService(accounts, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void unknownSubjectCreatesTheAccount() {
		// given
		when(accounts.findById(alice.id())).thenReturn(Optional.empty());
		when(accounts.insertIfAbsent(any(Account.class))).thenReturn(true);

		// when
		UserProfile profile = service
			.resolveOrCreate(new IdentityClaims(alice.userId(), alice.email(), "Alice", "alice"));

		// then
		ArgumentCaptor<Account> inserted = ArgumentCaptor.forClass(Account.class);
		verify(accounts).insertIfAbsent(inserted.capture());
		assertThat(inserted.getValue().userId()).isEqualTo(alice.userId());
		assertThat(profile).isEqualTo(new UserProfile(alice.userId(), "Alice", "alice"));
	}

	@Test
	void firstLoginStoresTheUsernameAndDerivesDisplayNameFallback() {
		// given
		when(accounts.findById(alice.id())).thenReturn(Optional.empty());
		when(accounts.insertIfAbsent(any(Account.class))).thenReturn(true);

		// when
		UserProfile profile = service
			.resolveOrCreate(new IdentityClaims(alice.userId(), alice.email(), "  ", "alice1"));

		// then
		ArgumentCaptor<Account> inserted = ArgumentCaptor.forClass(Account.class);
		verify(accounts).insertIfAbsent(inserted.capture());
		assertThat(inserted.getValue().username().value()).isEqualTo("alice1");
		assertThat(inserted.getValue().displayName().value()).isEqualTo("alice1");
		assertThat(profile).isEqualTo(new UserProfile(alice.userId(), "alice1", "alice1"));
	}

	@Test
	void firstLoginWithAnInvalidEmailIs401AndSavesNothing() {
		// given
		when(accounts.findById(alice.id())).thenReturn(Optional.empty());

		// when / then
		assertThatThrownBy(
				() -> service.resolveOrCreate(new IdentityClaims(alice.userId(), "not-an-email", "Alice", "alice")))
			.isInstanceOfSatisfying(DomainException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.UNAUTHENTICATED));
		verify(accounts, never()).insertIfAbsent(any(Account.class));
	}

	@Test
	void firstLoginWithAnInvalidUsernameIs401AndSavesNothing() {
		// given
		when(accounts.findById(alice.id())).thenReturn(Optional.empty());

		// when / then
		assertThatThrownBy(() -> service
			.resolveOrCreate(new IdentityClaims(alice.userId(), alice.email(), "Alice", "bob@example.com")))
			.isInstanceOfSatisfying(DomainException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.UNAUTHENTICATED));
		verify(accounts, never()).insertIfAbsent(any(Account.class));
	}

	@Test
	void concurrentFirstLoginReturnsTheWinningRow() {
		// given
		Account winner = alice.build();
		when(accounts.findById(alice.id())).thenReturn(Optional.empty(), Optional.of(winner));
		when(accounts.insertIfAbsent(any(Account.class))).thenReturn(false);

		// when
		UserProfile profile = service.resolveOrCreate(alice.claims());

		// then
		assertThat(profile).isEqualTo(alice.profile());
	}

	@Test
	void collisionWithAnotherAccountsEmailOrUsernameIs401() {
		// given
		when(accounts.findById(alice.id())).thenReturn(Optional.empty(), Optional.empty());
		when(accounts.insertIfAbsent(any(Account.class))).thenReturn(false);

		// when / then
		assertThatThrownBy(() -> service.resolveOrCreate(alice.claims())).isInstanceOfSatisfying(DomainException.class,
				e -> assertThat(e.code()).isEqualTo(ErrorCode.UNAUTHENTICATED));
	}

	@Test
	void knownSubjectLoadsTheAccountAndNeverOverwritesIt() {
		// given
		when(accounts.findById(alice.id())).thenReturn(Optional.of(alice.build()));

		// when
		UserProfile profile = service
			.resolveOrCreate(new IdentityClaims(alice.userId(), alice.email(), "Another Name", "alice"));

		// then
		assertThat(profile).isEqualTo(alice.profile());
		verify(accounts, never()).insertIfAbsent(any(Account.class));
	}

	@Test
	void changeDisplayNameUpdatesAndSavesTheAccount() {
		// given
		Account account = alice.build();
		when(accounts.findById(alice.id())).thenReturn(Optional.of(account));

		// when
		UserProfile updated = service.changeDisplayName(alice.userId(), new DisplayName("Alice M."));

		// then
		assertThat(updated).isEqualTo(new UserProfile(alice.userId(), "Alice M.", "alice"));
		assertThat(account.displayName()).isEqualTo(new DisplayName("Alice M."));
		verify(accounts).save(account);
	}

	@Test
	void changeDisplayNameForUnknownAccountThrowsAccountNotFound() {
		// given
		when(accounts.findById(alice.id())).thenReturn(Optional.empty());

		// when / then
		assertThatThrownBy(() -> service.changeDisplayName(alice.userId(), new DisplayName("Alice M.")))
			.isInstanceOfSatisfying(DomainException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.ACCOUNT_NOT_FOUND));
		verify(accounts, never()).save(any(Account.class));
	}

	@Test
	void findProfilesReturnsEmptyWithoutQueryingWhenNoIdsAreGiven() {
		// when
		List<UserProfile> found = service.findProfiles(Set.of());

		// then
		assertThat(found).isEmpty();
		verify(accounts, never()).findAllById(anyIterable());
	}

	@Test
	void findProfilesDelegatesAndMapsToUserProfiles() {
		// given
		when(accounts.findAllById(List.of(alice.id()))).thenReturn(List.of(alice.build()));

		// when
		List<UserProfile> found = service.findProfiles(Set.of(alice.userId()));

		// then
		assertThat(found).containsExactly(alice.profile());
	}

	@Test
	void lookupByIdentifierFindsByTrimmedLowerCaseUsername() {
		// given
		when(accounts.findByUsername("alice")).thenReturn(Optional.of(alice.build()));

		// when
		UserProfile found = service.lookupByIdentifier("  ALICE ");

		// then
		assertThat(found).isEqualTo(alice.profile());
		verify(accounts, never()).findByEmail(any());
	}

	@Test
	void lookupByIdentifierFindsByTrimmedLowerCaseEmail() {
		// given
		when(accounts.findByEmail("alice@example.com")).thenReturn(Optional.of(alice.build()));

		// when
		UserProfile found = service.lookupByIdentifier("  Alice@Example.COM ");

		// then
		assertThat(found).isEqualTo(alice.profile());
		verify(accounts, never()).findByUsername(any());
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "   " })
	void lookupByBlankIdentifierThrowsAccountNotFound(String identifier) {
		assertThatThrownBy(() -> service.lookupByIdentifier(identifier)).isInstanceOfSatisfying(DomainException.class,
				e -> assertThat(e.code()).isEqualTo(ErrorCode.ACCOUNT_NOT_FOUND));
		verify(accounts, never()).findByEmail(any());
		verify(accounts, never()).findByUsername(any());
	}

	@Test
	void lookupByUnknownUsernameThrowsAccountNotFound() {
		// given
		when(accounts.findByUsername("nobody")).thenReturn(Optional.empty());

		// when / then
		assertThatThrownBy(() -> service.lookupByIdentifier("nobody")).isInstanceOfSatisfying(DomainException.class,
				e -> assertThat(e.code()).isEqualTo(ErrorCode.ACCOUNT_NOT_FOUND));
	}

}
