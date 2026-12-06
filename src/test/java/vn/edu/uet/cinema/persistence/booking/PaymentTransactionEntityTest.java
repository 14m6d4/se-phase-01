package vn.edu.uet.cinema.persistence.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Persistable;
import vn.edu.uet.cinema.business.booking.PaymentTransaction;
import vn.edu.uet.cinema.business.booking.PaymentTransactionStatus;
import vn.edu.uet.cinema.business.booking.PaymentTransactionType;

class PaymentTransactionEntityTest {

	@Test
	void fromMarksEntityAsNewUntilPersisted() {
		Instant now = Instant.parse("2026-10-01T10:00:00Z");
		PaymentTransaction transaction = new PaymentTransaction(UUID.randomUUID(), UUID.randomUUID(),
			UUID.randomUUID(), PaymentTransactionType.PAYMENT, PaymentTransactionStatus.COMPLETED,
			100_000L, "pay-key-1", now, now);

		PaymentTransactionEntity entity = PaymentTransactionEntity.from(transaction);
		assertThat(entity).isInstanceOf(Persistable.class);
		assertThat(entity.getId()).isEqualTo(transaction.id());
		assertThat(entity.isNew()).isTrue();
		assertThat(entity.toPaymentTransaction()).isEqualTo(transaction);

		entity.markNotNew();
		assertThat(entity.isNew()).isFalse();
		assertThat(new PaymentTransactionEntity().isNew()).isFalse();
	}
}
