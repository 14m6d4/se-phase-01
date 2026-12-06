package vn.edu.uet.cinema.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import vn.edu.uet.cinema.TestcontainersConfiguration;
import vn.edu.uet.cinema.business.PageQuery;
import vn.edu.uet.cinema.business.account.Account;
import vn.edu.uet.cinema.business.account.AccountService;
import vn.edu.uet.cinema.business.account.InvalidCredentialsException;
import vn.edu.uet.cinema.business.account.RefreshToken;
import vn.edu.uet.cinema.business.account.RefreshTokenRepository;
import vn.edu.uet.cinema.business.audit.AuditAction;
import vn.edu.uet.cinema.business.audit.AuditLogFilter;
import vn.edu.uet.cinema.business.audit.AuditLogRepository;
import vn.edu.uet.cinema.business.auditorium.Auditorium;
import vn.edu.uet.cinema.business.auditorium.AuditoriumRepository;
import vn.edu.uet.cinema.business.auditorium.AuditoriumService;
import vn.edu.uet.cinema.business.auditorium.SeatLayout;
import vn.edu.uet.cinema.business.cinema.Cinema;
import vn.edu.uet.cinema.business.cinema.CinemaService;
import vn.edu.uet.cinema.business.movie.AgeRating;
import vn.edu.uet.cinema.business.movie.Movie;
import vn.edu.uet.cinema.business.movie.MovieService;
import vn.edu.uet.cinema.business.showtime.Showtime;
import vn.edu.uet.cinema.business.showtime.ShowtimeService;

/**
 * Verifies P8: PostgreSQL pgjdbc {@code reWriteBatchedInserts=true} wiring, zero merge SELECT storm when inserting
 * a 120-seat Auditorium via {@code Persistable<UUID>}, and create/update round trips across all updated entities.
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import(TestcontainersConfiguration.class)
class PersistableBatchPersistenceTest {

	@Autowired DataSource dataSource;
	@Autowired EntityManagerFactory entityManagerFactory;
	@Autowired AccountService accounts;
	@Autowired CinemaService cinemas;
	@Autowired MovieService movies;
	@Autowired AuditoriumRepository auditoriumRepository;
	@Autowired AuditoriumService auditoriums;
	@Autowired ShowtimeService showtimes;
	@Autowired RefreshTokenRepository refreshTokens;
	@Autowired AuditLogRepository auditLogs;

	@Test
	void reWriteBatchedInsertsIsEnabledOnHikariDataSource() throws Exception {
		HikariDataSource hikari = dataSource.unwrap(HikariDataSource.class);
		assertThat(hikari.getDataSourceProperties().getProperty("reWriteBatchedInserts")).isEqualTo("true");
	}

	@Test
	void creating120SeatAuditoriumInsertsDirectlyWithoutMergeSelectStorm() {
		Cinema cinema = cinemas.create("Batch Cinema " + UUID.randomUUID(), "1 Batch Way");
		Auditorium auditorium = new Auditorium(UUID.randomUUID(), cinema.id(), "Hall 120", 10, 12,
			SeatLayout.generate(10, 12, List.of("E", "F"), List.of("J")));

		Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		stats.clear();

		Auditorium saved = auditoriumRepository.save(auditorium);

		assertThat(saved.seats()).hasSize(120);
		assertThat(stats.getEntityInsertCount()).isEqualTo(121L);
		assertThat(stats.getEntityLoadCount()).isZero();
		assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(15L);

		Auditorium reloaded = auditoriums.get(saved.id());
		assertThat(reloaded.seats()).hasSize(120);
		assertThat(reloaded).isEqualTo(saved);
	}

	@Test
	void createAndUpdateLifecycleWorksForCinemaMovieAccountShowtimeAndRefreshToken() {
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		Account admin = accounts.createAdmin(null, "p8-admin-" + UUID.randomUUID() + "@cinema.local",
			"initialPassword123", "P8 Admin", now);

		Cinema createdCinema = cinemas.create(admin.id(), "Cinema P8 " + UUID.randomUUID(), "10 First St", now);
		Cinema updatedCinema = cinemas.update(admin.id(), createdCinema.id(),
			"Cinema P8 Updated", "20 Second St", now.plusSeconds(1));
		assertThat(cinemas.get(createdCinema.id())).isEqualTo(updatedCinema);
		assertThat(auditLogs.findAll(new PageQuery(0, 10),
			new AuditLogFilter(AuditAction.CINEMA_UPDATED, null, createdCinema.id(), admin.id())).items()).hasSize(1);

		Movie createdMovie = movies.create(admin.id(), "Movie P8", "Desc", 110, "Action",
			AgeRating.T13, LocalDate.of(2026, 6, 1), "https://example.com/p8.jpg", now);
		Movie updatedMovie = movies.update(admin.id(), createdMovie.id(), "Movie P8 Updated", "Updated Desc",
			125, "Sci-Fi", AgeRating.T16, LocalDate.of(2026, 7, 1), "https://example.com/p8-v2.jpg", now.plusSeconds(2));
		assertThat(movies.get(createdMovie.id())).isEqualTo(updatedMovie);
		assertThat(auditLogs.findAll(new PageQuery(0, 10),
			new AuditLogFilter(AuditAction.MOVIE_UPDATED, null, createdMovie.id(), admin.id())).items()).hasSize(1);

		Auditorium auditorium = auditoriums.create(admin.id(), createdCinema.id(), "Room P8", 2, 4,
			List.of(), List.of(), now);
		Instant startsAt = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MICROS);
		Showtime showtime = showtimes.create(admin.id(), updatedMovie.id(), auditorium.id(), startsAt, 95_000L, now);
		assertThat(showtimes.get(showtime.id()).id()).isEqualTo(showtime.id());

		Account customer = accounts.registerCustomer("p8-cust-" + UUID.randomUUID() + "@example.com",
			"custPass123", "Customer P8");
		accounts.changePassword(customer.id(), "custPass123", "custPass456", now.plusSeconds(3));
		assertThatThrownBy(() -> accounts.authenticate(customer.email(), "custPass123"))
			.isInstanceOf(InvalidCredentialsException.class);
		assertThat(accounts.authenticate(customer.email(), "custPass456").id()).isEqualTo(customer.id());

		accounts.changePassword(admin.id(), "initialPassword123", "rotatedPassword456", now.plusSeconds(4));
		assertThatThrownBy(() -> accounts.authenticate(admin.email(), "initialPassword123"))
			.isInstanceOf(InvalidCredentialsException.class);
		assertThat(accounts.authenticate(admin.email(), "rotatedPassword456").id()).isEqualTo(admin.id());
		assertThat(auditLogs.findAll(new PageQuery(0, 10),
			new AuditLogFilter(AuditAction.ADMIN_PASSWORD_CHANGED, null, admin.id(), admin.id())).items()).hasSize(1);

		RefreshToken token = new RefreshToken(UUID.randomUUID(), customer.id(), UUID.randomUUID(),
			sha256Hex("p8-rt-" + UUID.randomUUID()), now, now.plus(7, ChronoUnit.DAYS), null, null);
		RefreshToken savedToken = refreshTokens.save(token);
		assertThat(refreshTokens.findByTokenHash(savedToken.tokenHash())).contains(savedToken);
	}

	private static String sha256Hex(String seed) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(seed.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}
}
