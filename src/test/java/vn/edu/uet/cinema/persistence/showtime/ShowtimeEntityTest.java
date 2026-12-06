package vn.edu.uet.cinema.persistence.showtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Persistable;
import vn.edu.uet.cinema.business.showtime.Showtime;

class ShowtimeEntityTest {

	@Test
	void fromMarksEntityAsNewUntilPersisted() {
		Instant startsAt = Instant.parse("2026-10-01T12:00:00Z");
		Showtime showtime = new Showtime(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
			startsAt, startsAt.plus(135, ChronoUnit.MINUTES), 100_000L);

		ShowtimeEntity entity = ShowtimeEntity.from(showtime);
		assertThat(entity).isInstanceOf(Persistable.class);
		assertThat(entity.getId()).isEqualTo(showtime.id());
		assertThat(entity.isNew()).isTrue();
		assertThat(entity.toShowtime()).isEqualTo(showtime);

		entity.markNotNew();
		assertThat(entity.isNew()).isFalse();
		assertThat(new ShowtimeEntity().isNew()).isFalse();
	}
}
