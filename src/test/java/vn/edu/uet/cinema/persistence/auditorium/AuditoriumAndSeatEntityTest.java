package vn.edu.uet.cinema.persistence.auditorium;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Persistable;
import org.springframework.test.util.ReflectionTestUtils;
import vn.edu.uet.cinema.business.auditorium.Auditorium;
import vn.edu.uet.cinema.business.auditorium.Seat;
import vn.edu.uet.cinema.business.auditorium.SeatLayout;

class AuditoriumAndSeatEntityTest {

	@Test
	void auditoriumAndAll120SeatsStartNewToSkipMergeSelectStorm() {
		List<Seat> layout = SeatLayout.generate(10, 12, List.of("E", "F"), List.of("J"));
		Auditorium auditorium = new Auditorium(UUID.randomUUID(), UUID.randomUUID(), "Hall 1", 10, 12, layout);

		AuditoriumEntity entity = AuditoriumEntity.from(auditorium);
		assertThat(entity).isInstanceOf(Persistable.class);
		assertThat(entity.getId()).isEqualTo(auditorium.id());
		assertThat(entity.isNew()).isTrue();

		@SuppressWarnings("unchecked")
		List<SeatEntity> seatEntities = (List<SeatEntity>) ReflectionTestUtils.getField(entity, "seats");
		assertThat(seatEntities).hasSize(120);
		assertThat(seatEntities).allSatisfy(seat -> {
			assertThat(seat).isInstanceOf(Persistable.class);
			assertThat(seat.getId()).isNotNull();
			assertThat(seat.isNew()).isTrue();
			seat.markNotNew();
			assertThat(seat.isNew()).isFalse();
		});

		entity.markNotNew();
		assertThat(entity.isNew()).isFalse();
		assertThat(entity.toAuditorium()).isEqualTo(auditorium);
		assertThat(new AuditoriumEntity().isNew()).isFalse();
		assertThat(new SeatEntity().isNew()).isFalse();
	}
}
