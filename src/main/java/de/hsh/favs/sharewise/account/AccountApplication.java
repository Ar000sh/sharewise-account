package de.hsh.favs.sharewise.account;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The ShareWise account service: owns accounts, display names and usernames, and answers
 * {@code /me} and {@code /users} through the gateway. It sends and receives no messages.
 */
@SpringBootApplication
public class AccountApplication {

	public static void main(String[] args) {
		SpringApplication.run(AccountApplication.class, args);
	}

}
