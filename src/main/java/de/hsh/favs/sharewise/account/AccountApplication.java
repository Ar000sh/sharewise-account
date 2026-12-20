package de.hsh.favs.sharewise.account;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The ShareWise account service. Until the account module of the modulith is moved in it
 * holds only the set-up of the service template (docs/MOVING.md).
 */
@SpringBootApplication
public class AccountApplication {

	public static void main(String[] args) {
		SpringApplication.run(AccountApplication.class, args);
	}

}
