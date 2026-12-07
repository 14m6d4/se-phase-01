package vn.edu.uet.cinema.persistence.booking;

import static vn.edu.uet.cinema.persistence.ConstraintViolations.hasConstraint;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.SqlTypeValue;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionOperations;
import vn.edu.uet.cinema.business.showtime.inventory.BookedSeat;
import vn.edu.uet.cinema.business.showtime.inventory.Booking;
import vn.edu.uet.cinema.business.showtime.inventory.HoldOutcome;
import vn.edu.uet.cinema.config.BookingMetrics;

/**
 * Baseline strategy (ADR 0004): Pure database constraint enforcement via
 * {@code uq_booked_seat_showtime_seat UNIQUE(showtime_id, seat_id)}.
 * Executes via {@link JdbcClient} when available to insert booking and seats in one CTE round trip
 * without Hibernate session tracking or {@code HHH100503} batch warnings on rollback.
 */
class UniqueClaim implements Claim {

	private static final String LOCK_SHOWTIME_SQL = "select status from showtime where id = ? for share";

	private static final String FAST_HOLD_CTE_SQL = """
		with st as (
			select status from showtime where id = ? for share
		),
		ins_booking as (
			insert into booking (id, customer_id, showtime_id, status, created_at, expires_at)
			select ?, ?, ?, ?, ?, ?
			from st
			where st.status <> 'CANCELLED'
			returning id
		),
		ins_seats as (
			insert into booked_seat (booking_id, showtime_id, seat_id, price)
			select b.id, ?, s.seat_id, s.price
			from ins_booking b
			cross join unnest(cast(? as uuid[]), cast(? as bigint[])) as s(seat_id, price)
		)
		select status from st
		""";

	private static final String DELETE_LAPSED_HOLDS_SQL = """
		with doomed as (
			select id from booking
			where customer_id = ? and status = 'PENDING' and expires_at <= ?
			union
			select b.id from booked_seat s
			join booking b on b.id = s.booking_id
			where s.showtime_id = ? and s.seat_id = any (?)
			  and b.status = 'PENDING' and b.expires_at <= ?
		)
		delete from booking where id in (select id from doomed)
		""";

	private static final String INSERT_BOOKING_AND_SEATS_SQL = """
		with ins_booking as (
			insert into booking (id, customer_id, showtime_id, status, created_at, expires_at)
			values (?, ?, ?, ?, ?, ?)
			returning id
		)
		insert into booked_seat (booking_id, showtime_id, seat_id, price)
		select b.id, ?, s.seat_id, s.price
		from ins_booking b
		cross join unnest(cast(? as uuid[]), cast(? as bigint[])) as s(seat_id, price)
		""";

	private static final String FIND_LIVE_PENDING_ID_SQL = """
		select b.id from booking b
		where b.customer_id = ? and b.status = 'PENDING' and b.expires_at > ?
		limit 1
		""";

	private static final String FIND_TAKEN_SEATS_SQL = """
		select s.seat_id from booked_seat s join booking b on b.id = s.booking_id
		where s.showtime_id = ? and s.seat_id = any (?)
		  and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > ?))
		""";

	private final BookingEntityRepository jpa;
	private final TransactionOperations transaction;
	private final BookingMetrics metrics;
	private final String strategy;
	private final JdbcClient jdbc;

	UniqueClaim(BookingEntityRepository jpa, TransactionOperations transaction) {
		this(jpa, transaction, BookingMetrics.noop(), "unique", null);
	}

	UniqueClaim(BookingEntityRepository jpa, TransactionOperations transaction, BookingMetrics metrics, String strategy) {
		this(jpa, transaction, metrics, strategy, null);
	}

	UniqueClaim(BookingEntityRepository jpa, TransactionOperations transaction, BookingMetrics metrics, String strategy,
		JdbcClient jdbc) {
		this.jpa = jpa;
		this.transaction = transaction;
		this.metrics = metrics != null ? metrics : BookingMetrics.noop();
		this.strategy = strategy;
		this.jdbc = jdbc;
	}

	@Override
	public HoldOutcome hold(Booking booking, Instant now) {
		List<BookedSeat> inputSeats = booking.seats();
		int seatCount = inputSeats.size();
		List<UUID> requestedSeatIds = new ArrayList<>(seatCount);
		List<BookedSeat> sortedSeats = new ArrayList<>(inputSeats);
		if (seatCount > 1) {
			sortedSeats.sort(Comparator.comparing(BookedSeat::seatId));
		}
		if (jdbc == null) {
			for (int i = 0; i < seatCount; i++) {
				requestedSeatIds.add(inputSeats.get(i).seatId());
			}
			return holdWithJpa(booking, now, requestedSeatIds);
		}
		UUID[] seatIdArray = new UUID[seatCount];
		Long[] priceArray = new Long[seatCount];
		for (int i = 0; i < seatCount; i++) {
			requestedSeatIds.add(inputSeats.get(i).seatId());
			BookedSeat sorted = sortedSeats.get(i);
			seatIdArray[i] = sorted.seatId();
			priceArray[i] = sorted.price();
		}
		Instant createdAt = booking.createdAt().truncatedTo(ChronoUnit.MICROS);
		Instant expiresAt = booking.expiresAt().truncatedTo(ChronoUnit.MICROS);
		OffsetDateTime nowOffset = OffsetDateTime.ofInstant(now.truncatedTo(ChronoUnit.MICROS), ZoneOffset.UTC);
		OffsetDateTime createdOffset = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC);
		OffsetDateTime expiresOffset = OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC);

		return holdWithJdbcFastPath(booking, sortedSeats, requestedSeatIds, seatIdArray, priceArray,
			createdAt, expiresAt, nowOffset, createdOffset, expiresOffset);
	}

	private HoldOutcome holdWithJdbcFastPath(Booking booking, List<BookedSeat> sortedSeats, List<UUID> requestedSeatIds,
		UUID[] seatIdArray, Long[] priceArray, Instant createdAt, Instant expiresAt, OffsetDateTime nowOffset,
		OffsetDateTime createdOffset, OffsetDateTime expiresOffset) {
		long[] bodyEnd = {-1L};
		boolean[] rollbackOnly = {false};
		try {
			HoldOutcome outcome = transaction.execute(status -> {
				String showtimeStatus = metrics.timeLockQuery("showtime_share", "hold", "persist_booking", strategy,
					() -> jdbc.sql(FAST_HOLD_CTE_SQL)
						.param(1, booking.showtimeId())
						.param(2, booking.id())
						.param(3, booking.customerId())
						.param(4, booking.showtimeId())
						.param(5, booking.status().name())
						.param(6, createdOffset)
						.param(7, expiresOffset)
						.param(8, booking.showtimeId())
						.param(9, sqlArray("uuid", seatIdArray))
						.param(10, sqlArray("bigint", priceArray))
						.query(String.class)
						.optional()
						.orElse(null));
				if (showtimeStatus == null) {
					status.setRollbackOnly();
					rollbackOnly[0] = true;
					return new HoldOutcome.ShowtimeGone();
				}
				if ("CANCELLED".equals(showtimeStatus)) {
					status.setRollbackOnly();
					rollbackOnly[0] = true;
					return new HoldOutcome.ShowtimeCancelled();
				}
				bodyEnd[0] = System.nanoTime();
				return new HoldOutcome.Held(new Booking(booking.id(), booking.customerId(), booking.showtimeId(),
					booking.status(), createdAt, expiresAt, sortedSeats));
			});
			if (bodyEnd[0] > 0 && !rollbackOnly[0]) {
				metrics.recordCommit("hold", strategy, System.nanoTime() - bodyEnd[0]);
			}
			return outcome;
		} catch (DataIntegrityViolationException e) {
			return resolveJdbcConflict(e, booking, sortedSeats, requestedSeatIds, seatIdArray, priceArray,
				createdAt, expiresAt, nowOffset, createdOffset, expiresOffset, true);
		}
	}

	private HoldOutcome holdWithJdbcFallbackCleanup(Booking booking, List<BookedSeat> sortedSeats,
		List<UUID> requestedSeatIds, UUID[] seatIdArray, Long[] priceArray, Instant createdAt, Instant expiresAt,
		OffsetDateTime nowOffset, OffsetDateTime createdOffset, OffsetDateTime expiresOffset) {
		long[] bodyEnd = {-1L};
		boolean[] rollbackOnly = {false};
		try {
			HoldOutcome outcome = transaction.execute(status -> {
				String showtimeStatus = metrics.timeLockQuery("showtime_share", "hold", "lock_showtime", strategy,
					() -> jdbc.sql(LOCK_SHOWTIME_SQL)
						.param(booking.showtimeId())
						.query(String.class)
						.optional()
						.orElse(null));
				if (showtimeStatus == null) {
					status.setRollbackOnly();
					rollbackOnly[0] = true;
					return new HoldOutcome.ShowtimeGone();
				}
				if ("CANCELLED".equals(showtimeStatus)) {
					status.setRollbackOnly();
					rollbackOnly[0] = true;
					return new HoldOutcome.ShowtimeCancelled();
				}
				metrics.timeDbQuery("hold", "delete_lapsed_holds", strategy, () ->
					jdbc.sql(DELETE_LAPSED_HOLDS_SQL)
						.param(1, booking.customerId())
						.param(2, nowOffset)
						.param(3, booking.showtimeId())
						.param(4, sqlArray("uuid", seatIdArray))
						.param(5, nowOffset)
						.update());
				Booking saved = metrics.timeDbQuery("hold", "persist_booking", strategy, () -> {
					jdbc.sql(INSERT_BOOKING_AND_SEATS_SQL)
						.param(1, booking.id())
						.param(2, booking.customerId())
						.param(3, booking.showtimeId())
						.param(4, booking.status().name())
						.param(5, createdOffset)
						.param(6, expiresOffset)
						.param(7, booking.showtimeId())
						.param(8, sqlArray("uuid", seatIdArray))
						.param(9, sqlArray("bigint", priceArray))
						.update();
					return new Booking(booking.id(), booking.customerId(), booking.showtimeId(), booking.status(),
						createdAt, expiresAt, sortedSeats);
				});
				bodyEnd[0] = System.nanoTime();
				return new HoldOutcome.Held(saved);
			});
			if (bodyEnd[0] > 0 && !rollbackOnly[0]) {
				metrics.recordCommit("hold", strategy, System.nanoTime() - bodyEnd[0]);
			}
			return outcome;
		} catch (DataIntegrityViolationException e) {
			return resolveJdbcConflict(e, booking, sortedSeats, requestedSeatIds, seatIdArray, priceArray,
				createdAt, expiresAt, nowOffset, createdOffset, expiresOffset, false);
		}
	}

	private HoldOutcome resolveJdbcConflict(DataIntegrityViolationException e, Booking booking,
		List<BookedSeat> sortedSeats, List<UUID> requestedSeatIds, UUID[] seatIdArray, Long[] priceArray,
		Instant createdAt, Instant expiresAt, OffsetDateTime nowOffset, OffsetDateTime createdOffset,
		OffsetDateTime expiresOffset, boolean allowFallback) {
		if (hasConstraint(e, "uq_booking_customer_pending")) {
			UUID pendingId = metrics.timeDbQuery("hold", "conflict_lookup", strategy, () ->
				jdbc.sql(FIND_LIVE_PENDING_ID_SQL)
					.param(1, booking.customerId())
					.param(2, nowOffset)
					.query(UUID.class)
					.optional()
					.orElse(null));
			if (pendingId == null && allowFallback) {
				return holdWithJdbcFallbackCleanup(booking, sortedSeats, requestedSeatIds, seatIdArray, priceArray,
					createdAt, expiresAt, nowOffset, createdOffset, expiresOffset);
			}
			return new HoldOutcome.CustomerHasPending(pendingId);
		}
		if (hasConstraint(e, "uq_booked_seat_showtime_seat")) {
			Set<UUID> taken = Set.copyOf(metrics.timeDbQuery("hold", "conflict_lookup", strategy, () ->
				jdbc.sql(FIND_TAKEN_SEATS_SQL)
					.param(1, booking.showtimeId())
					.param(2, sqlArray("uuid", seatIdArray))
					.param(3, nowOffset)
					.query(UUID.class)
					.list()));
			if (taken.isEmpty()) {
				if (allowFallback) {
					return holdWithJdbcFallbackCleanup(booking, sortedSeats, requestedSeatIds, seatIdArray, priceArray,
						createdAt, expiresAt, nowOffset, createdOffset, expiresOffset);
				}
				return new HoldOutcome.Busy();
			}
			return new HoldOutcome.SeatsTaken(requestedSeatIds.stream().filter(taken::contains).toList());
		}
		if (hasConstraint(e, "fk_booking_showtime")) {
			return new HoldOutcome.ShowtimeGone();
		}
		throw e;
	}

	private HoldOutcome holdWithJpa(Booking booking, Instant now, List<UUID> requestedSeatIds) {
		long[] bodyEnd = {-1L};
		boolean[] rollbackOnly = {false};
		try {
			HoldOutcome outcome = transaction.execute(status -> {
				String showtimeStatus = metrics.timeLockQuery("showtime_share", "hold", "lock_showtime", strategy,
					() -> jpa.lockShowtimeStatus(booking.showtimeId()));
				if ("CANCELLED".equals(showtimeStatus)) {
					status.setRollbackOnly();
					rollbackOnly[0] = true;
					return new HoldOutcome.ShowtimeCancelled();
				}
				metrics.timeDbQuery("hold", "delete_lapsed_holds", strategy, () ->
					jpa.deleteLapsedHolds(booking.customerId(), booking.showtimeId(), requestedSeatIds, now));
				Booking saved = metrics.timeDbQuery("hold", "persist_booking", strategy, () ->
					jpa.saveAndFlush(BookingEntity.from(booking)).toBooking());
				bodyEnd[0] = System.nanoTime();
				return new HoldOutcome.Held(saved);
			});
			if (bodyEnd[0] > 0 && !rollbackOnly[0]) {
				metrics.recordCommit("hold", strategy, System.nanoTime() - bodyEnd[0]);
			}
			return outcome;
		} catch (DataIntegrityViolationException e) {
			if (hasConstraint(e, "uq_booking_customer_pending")) {
				UUID pendingId = metrics.timeDbQuery("hold", "conflict_lookup", strategy, () ->
					jpa.findLivePending(booking.customerId(), now).map(BookingEntity::getId).orElse(null));
				return new HoldOutcome.CustomerHasPending(pendingId);
			}
			if (hasConstraint(e, "uq_booked_seat_showtime_seat")) {
				Set<UUID> taken = Set.copyOf(metrics.timeDbQuery("hold", "conflict_lookup", strategy, () ->
					jpa.findTakenSeats(booking.showtimeId(), requestedSeatIds, now)));
				return new HoldOutcome.SeatsTaken(requestedSeatIds.stream().filter(taken::contains).toList());
			}
			if (hasConstraint(e, "fk_booking_showtime")) {
				return new HoldOutcome.ShowtimeGone();
			}
			throw e;
		}
	}

	private static SqlTypeValue sqlArray(String pgType, Object[] values) {
		return (ps, paramIndex, sqlType, typeName) ->
			ps.setArray(paramIndex, ps.getConnection().createArrayOf(pgType, values));
	}
}
