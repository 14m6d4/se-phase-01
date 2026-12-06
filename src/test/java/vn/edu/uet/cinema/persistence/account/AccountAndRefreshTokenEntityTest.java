package vn.edu.uet.cinema.persistence.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Persistable;
import vn.edu.uet.cinema.business.account.Account;
import vn.edu.uet.cinema.business.account.RefreshToken;
import vn.edu.uet.cinema.business.account.Role;

class AccountAndRefreshTokenEntityTest {

	@Test
	void accountNewEntityAndExistingDistinguishCreateFromUpdate() {
		Account account = new Account(UUID.randomUUID(), "alice@example.com", "hash", "Alice", Role.CUSTOMER);

		AccountEntity created = AccountEntity.newEntity(account);
		assertThat(created).isInstanceOf(Persistable.class);
		assertThat(created.getId()).isEqualTo(account.id());
		assertThat(created.isNew()).isTrue();
		created.markNotNew();
		assertThat(created.isNew()).isFalse();

		AccountEntity updated = AccountEntity.existing(account);
		assertThat(updated.getId()).isEqualTo(account.id());
		assertThat(updated.isNew()).isFalse();
		assertThat(updated.toAccount()).isEqualTo(account);

		assertThat(new AccountEntity().isNew()).isFalse();
	}

	@Test
	void refreshTokenFromMarksEntityAsNewUntilPersisted() {
		Instant now = Instant.parse("2026-10-01T10:00:00Z");
		RefreshToken token = new RefreshToken(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
			"a".repeat(64), now, now.plus(7, ChronoUnit.DAYS), null, null);

		RefreshTokenEntity entity = RefreshTokenEntity.from(token);
		assertThat(entity).isInstanceOf(Persistable.class);
		assertThat(entity.getId()).isEqualTo(token.id());
		assertThat(entity.isNew()).isTrue();
		assertThat(entity.toRefreshToken()).isEqualTo(token);

		entity.markNotNew();
		assertThat(entity.isNew()).isFalse();
		assertThat(new RefreshTokenEntity().isNew()).isFalse();
	}
}
