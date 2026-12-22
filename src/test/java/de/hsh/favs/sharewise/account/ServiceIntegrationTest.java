package de.hsh.favs.sharewise.account;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/**
 * The whole account service on a real PostgreSQL 17 container, with a
 * {@link MutableClock} and {@link TestTokens}. All integration tests share this context.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@SpringBootTest
@AutoConfigureMockMvc
@Import({ Containers.class, TestClockConfig.class, TestTokens.class })
public @interface ServiceIntegrationTest {

}
