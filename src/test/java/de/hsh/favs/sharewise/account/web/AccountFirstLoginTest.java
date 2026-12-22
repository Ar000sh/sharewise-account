package de.hsh.favs.sharewise.account.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import de.hsh.favs.sharewise.account.ServiceIntegrationTest;
import de.hsh.favs.sharewise.account.domain.AccountFixture;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The account is created by the first {@code GET /me} of a new Keycloak user (D4). The
 * Next.js callback and the first page load can arrive at the same moment (F1).
 */
@ServiceIntegrationTest
class AccountFirstLoginTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void twoFirstRequestsAtOnceCreateOneAccount() throws Exception {
		// given a user that has never called ShareWise, and two requests held at the
		// same start line
		AccountFixture fiona = AccountFixture.unique("Fiona");
		String bearer = fiona.bearer();
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		Callable<Integer> firstRequest = () -> {
			ready.countDown();
			start.await();
			return mvc.perform(get("/me").header("Authorization", bearer)).andReturn().getResponse().getStatus();
		};
		ExecutorService pool = Executors.newFixedThreadPool(2);

		// when
		List<Integer> statuses;
		try {
			Future<Integer> first = pool.submit(firstRequest);
			Future<Integer> second = pool.submit(firstRequest);
			assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
			start.countDown();
			statuses = List.of(first.get(60, TimeUnit.SECONDS), second.get(60, TimeUnit.SECONDS));
		}
		finally {
			pool.shutdownNow();
		}

		// then both are answered and there is exactly one account
		assertThat(statuses).containsExactly(200, 200);
		assertThat(jdbc.queryForObject("select count(*) from accounts where id = ?", Integer.class, fiona.id()))
			.isEqualTo(1);
	}

}
