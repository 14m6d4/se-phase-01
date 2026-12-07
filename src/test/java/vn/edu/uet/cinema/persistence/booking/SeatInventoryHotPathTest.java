package vn.edu.uet.cinema.persistence.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import vn.edu.uet.cinema.TestcontainersConfiguration;
import vn.edu.uet.cinema.business.ConflictException;
import vn.edu.uet.cinema.business.account.AccountService;
import vn.edu.uet.cinema.business.auditorium.Auditorium;
import vn.edu.uet.cinema.business.auditorium.AuditoriumService;
import vn.edu.uet.cinema.business.booking.BookingService;
import vn.edu.uet.cinema.business.booking.PaymentTransaction;
import vn.edu.uet.cinema.business.booking.PaymentTransactionRepository;
import vn.edu.uet.cinema.business.booking.PaymentTransactionStatus;
import vn.edu.uet.cinema.business.booking.PaymentTransactionType;
import vn.edu.uet.cinema.business.cinema.CinemaService;
import vn.edu.uet.cinema.business.movie.AgeRating;
import vn.edu.uet.cinema.business.movie.MovieService;
import vn.edu.uet.cinema.business.showtime.Showtime;
import vn.edu.uet.cinema.business.showtime.ShowtimeService;
import vn.edu.uet.cinema.business.showtime.inventory.BookedSeat;
import vn.edu.uet.cinema.business.showtime.inventory.Booking;
import vn.edu.uet.cinema.business.showtime.inventory.BookingStatus;
import vn.edu.uet.cinema.business.showtime.inventory.CancellationReason;
import vn.edu.uet.cinema.business.showtime.inventory.HoldOutcome;
import vn.edu.uet.cinema.business.showtime.inventory.PayOutcome;
import vn.edu.uet.cinema.business.showtime.inventory.SeatInventory;
import vn.edu.uet.cinema.business.showtime.inventory.SeatStatus;

/**
 * Verification for Issue #48 (P10) and Issue #68 (P12):
 * - JpaSeatInventory.statuses() executes via JdbcClient mapping directly without dynamic JDK proxy.
 * - JpaSeatInventory.executePay() executes confirm update + transaction insert in 1 compound CTE round trip.
 * - UniqueClaim.hold() executes via JdbcClient CTE without Hibernate batch rollback warnings.
 * - ShowtimeService caches scheduled showtimes and evicts on cancel.
 * - hibernate.query.in_clause_parameter_padding: true is enabled in application.yml.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class SeatInventoryHotPathTest {

	@Autowired JdbcClient jdbc;
	@Autowired AccountService accounts;
	@Autowired CinemaService cinemas;
	@Autowired MovieService movies;
	@Autowired AuditoriumService auditoriums;
	@Autowired ShowtimeService showtimes;
	@Autowired BookingService bookings;
	@Autowired SeatInventory inventory;
	@Autowired PaymentTransactionRepository paymentTransactions;
	@Autowired Environment environment;

	private final Instant now = Instant.now();

	@Test
	void inClauseParameterPaddingConfigurationIsEnabled() {
		assertThat(environment.getProperty("spring.jpa.properties.hibernate.query.in_clause_parameter_padding"))
			.isEqualTo("true");
	}

	@Test
	void statusesReturnsOccupiedSeatStatusesViaJdbcClient() {
		Auditorium hall = auditorium();
		UUID showtimeId = showtime(hall);
		UUID customer1 = customer();
		UUID customer2 = customer();
		UUID seat1 = hall.seats().get(0).id();
		UUID seat2 = hall.seats().get(1).id();

		Booking pending = bookings.book(customer1, showtimeId, List.of(seat1), now);
		Booking toPay = bookings.book(customer2, showtimeId, List.of(seat2), now);
		bookings.pay(customer2, toPay.id(), now);

		Map<UUID, SeatStatus> statuses = inventory.statuses(showtimeId, now);
		assertThat(statuses.get(seat1)).isEqualTo(SeatStatus.HELD);
		assertThat(statuses.get(seat2)).isEqualTo(SeatStatus.SOLD);
		assertThat(statuses.get(hall.seats().get(2).id())).isNull();
	}

	@Test
	void payWithSingleRoundTripCteConfirmsBookingAndRecordsPaymentTransaction() {
		Auditorium hall = auditorium();
		UUID showtimeId = showtime(hall);
		UUID customerId = customer();
		UUID seatId = hall.seats().get(0).id();
		Booking pending = bookings.book(customerId, showtimeId, List.of(seatId), now);
		String key = "hotpath-pay-" + UUID.randomUUID();

		PayOutcome outcome = inventory.pay(customerId, pending.id(), now, key);
		assertThat(outcome).isInstanceOf(PayOutcome.Paid.class);
		Booking confirmed = ((PayOutcome.Paid) outcome).confirmed();
		assertThat(confirmed.status()).isEqualTo(BookingStatus.CONFIRMED);
		assertThat(confirmed.totalPrice()).isEqualTo(100_000L);

		List<PaymentTransaction> txs = paymentTransactions.findByBookingId(pending.id());
		assertThat(txs).hasSize(1);
		PaymentTransaction tx = txs.get(0);
		assertThat(tx.type()).isEqualTo(PaymentTransactionType.PAYMENT);
		assertThat(tx.status()).isEqualTo(PaymentTransactionStatus.COMPLETED);
		assertThat(tx.amount()).isEqualTo(100_000L);
		assertThat(tx.idempotencyKey()).isEqualTo(key);

		// Idempotent retry returns AlreadyPaid
		PayOutcome replay = inventory.pay(customerId, pending.id(), now, key);
		assertThat(replay).isInstanceOf(PayOutcome.AlreadyPaid.class);
	}

	@Test
	void showtimeScheduledCacheReturnsCachedShowtimeAndEvictsOnCancel() {
		Auditorium hall = auditorium();
		UUID showtimeId = showtime(hall);

		Showtime first = showtimes.getScheduled(showtimeId);
		Showtime second = showtimes.getScheduled(showtimeId);
		assertThat(first).isSameAs(second);

		showtimes.cancel(showtimeId, CancellationReason.EMERGENCY, "Test cancel", now);
		assertThatThrownBy(() -> showtimes.getScheduled(showtimeId))
			.isInstanceOf(ConflictException.class)
			.hasMessageContaining("Cancelled");
	}

	@Test
	void holdWithJdbcClientCtePersistsSortedSeatsAndAvoidsBatchWarnings(CapturedOutput output) {
		Auditorium hall = auditorium();
		UUID showtimeId = showtime(hall);
		UUID customer1 = customer();
		UUID customer2 = customer();
		List<UUID> sortedSeatIds = hall.seats().stream().map(s -> s.id()).sorted().toList();
		UUID lowerSeat = sortedSeatIds.get(0);
		UUID higherSeat = sortedSeatIds.get(1);
		UUID thirdSeat = sortedSeatIds.get(2);

		Booking request = new Booking(UUID.randomUUID(), customer1, showtimeId, BookingStatus.PENDING, now,
			now.plusSeconds(600), List.of(new BookedSeat(higherSeat, 120_000L), new BookedSeat(lowerSeat, 100_000L)));
		HoldOutcome held = inventory.hold(request, now);
		assertThat(held).isInstanceOf(HoldOutcome.Held.class);
		Booking saved = ((HoldOutcome.Held) held).booking();
		assertThat(saved.seats()).extracting(BookedSeat::seatId)
			.containsExactly(lowerSeat, higherSeat)
			.isSortedAccordingTo(Comparator.naturalOrder());

		// Same customer cannot hold a second booking while pending
		HoldOutcome pendingConflict = inventory.hold(new Booking(UUID.randomUUID(), customer1, showtimeId,
			BookingStatus.PENDING, now, now.plusSeconds(600), List.of(new BookedSeat(thirdSeat, 100_000L))), now);
		assertThat(pendingConflict).isEqualTo(new HoldOutcome.CustomerHasPending(saved.id()));

		// Another customer competing for the held seat gets SeatsTaken without HHH100503 batch warning
		HoldOutcome seatConflict = inventory.hold(new Booking(UUID.randomUUID(), customer2, showtimeId,
			BookingStatus.PENDING, now, now.plusSeconds(600), List.of(new BookedSeat(lowerSeat, 100_000L))), now);
		assertThat(seatConflict).isEqualTo(new HoldOutcome.SeatsTaken(List.of(lowerSeat)));
		assertThat(output.getOut()).doesNotContain("HHH100503");

		// After expiry, lapsed hold is reclaimed in the same hold call
		Instant afterExpiry = now.plusSeconds(601);
		HoldOutcome reclaimed = inventory.hold(new Booking(UUID.randomUUID(), customer2, showtimeId,
			BookingStatus.PENDING, afterExpiry, afterExpiry.plusSeconds(600),
			List.of(new BookedSeat(lowerSeat, 100_000L))), afterExpiry);
		assertThat(reclaimed).isInstanceOf(HoldOutcome.Held.class);
	}

	private UUID customer() {
		return accounts.registerCustomer("hotpath-" + UUID.randomUUID() + "@example.com", "password123", "Customer").id();
	}

	private Auditorium auditorium() {
		UUID cinemaId = cinemas.create("Cinema " + UUID.randomUUID(), "Address").id();
		return auditoriums.create(cinemaId, "Hall", 2, 2, List.of(), List.of());
	}

	private UUID showtime(Auditorium hall) {
		UUID movieId = movies.create("Hotpath Film", "Synopsis", 90, "Drama", AgeRating.P,
			LocalDate.parse("2026-09-01"), "poster").id();
		return showtimes.create(movieId, hall.id(), now.plus(1, ChronoUnit.DAYS), 100_000).id();
	}
}
