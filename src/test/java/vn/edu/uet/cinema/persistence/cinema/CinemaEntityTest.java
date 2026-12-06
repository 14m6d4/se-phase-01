package vn.edu.uet.cinema.persistence.cinema;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Persistable;
import vn.edu.uet.cinema.business.cinema.Cinema;

class CinemaEntityTest {

	@Test
	void newEntityAndExistingDistinguishCreateFromUpdate() {
		Cinema cinema = new Cinema(UUID.randomUUID(), "Cinema Alpha", "1 Alpha Street");

		CinemaEntity created = CinemaEntity.newEntity(cinema);
		assertThat(created).isInstanceOf(Persistable.class);
		assertThat(created.getId()).isEqualTo(cinema.id());
		assertThat(created.isNew()).isTrue();
		created.markNotNew();
		assertThat(created.isNew()).isFalse();

		CinemaEntity updated = CinemaEntity.existing(cinema);
		assertThat(updated.getId()).isEqualTo(cinema.id());
		assertThat(updated.isNew()).isFalse();
		assertThat(updated.toCinema()).isEqualTo(cinema);

		assertThat(new CinemaEntity().isNew()).isFalse();
	}
}
