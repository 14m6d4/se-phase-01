package vn.edu.uet.cinema.persistence.movie;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Persistable;
import vn.edu.uet.cinema.business.movie.AgeRating;
import vn.edu.uet.cinema.business.movie.Movie;

class MovieEntityTest {

	@Test
	void newEntityAndExistingDistinguishCreateFromUpdate() {
		Movie movie = new Movie(UUID.randomUUID(), "First Movie", "Description", 120, "Drama",
			AgeRating.P, LocalDate.of(2026, 1, 15), "https://example.com/movie.jpg");

		MovieEntity created = MovieEntity.newEntity(movie);
		assertThat(created).isInstanceOf(Persistable.class);
		assertThat(created.getId()).isEqualTo(movie.id());
		assertThat(created.isNew()).isTrue();
		created.markNotNew();
		assertThat(created.isNew()).isFalse();

		MovieEntity updated = MovieEntity.existing(movie);
		assertThat(updated.getId()).isEqualTo(movie.id());
		assertThat(updated.isNew()).isFalse();
		assertThat(updated.toMovie()).isEqualTo(movie);

		assertThat(new MovieEntity().isNew()).isFalse();
	}
}
