package vn.edu.uet.cinema.persistence.booking;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.SqlTypeValue;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.uet.cinema.business.PageQuery;
import vn.edu.uet.cinema.business.PageSlice;
import vn.edu.uet.cinema.business.booking.BookingRepository;
import vn.edu.uet.cinema.business.showtime.inventory.BookedSeat;
import vn.edu.uet.cinema.business.showtime.inventory.Booking;
import vn.edu.uet.cinema.business.showtime.inventory.BookingStatus;

/** The read-only side of Bookings; every write is {@link JpaSeatInventory}'s. */
@Repository
class JpaBookingRepository implements BookingRepository {

	private static final String SELECT_BY_ID_WITH_SEATS_SQL = """
		select b.id, b.customer_id, b.showtime_id, b.status, b.created_at, b.expires_at, s.seat_id, s.price
		from booking b
		left join booked_seat s on s.booking_id = b.id
		where b.id = ?
		order by s.seat_id
		""";

	private static final String SELECT_BY_CUSTOMER_SQL = """
		select id, customer_id, showtime_id, status, created_at, expires_at
		from booking
		where customer_id = ?
		order by created_at desc, id desc
		""";

	private static final String SELECT_BY_CUSTOMER_PAGE_SQL = """
		select id, customer_id, showtime_id, status, created_at, expires_at, count(*) over() as total_count
		from booking
		where customer_id = ?
		order by created_at desc, id desc
		limit ? offset ?
		""";

	private static final String COUNT_BY_CUSTOMER_SQL = """
		select count(*) from booking where customer_id = ?
		""";

	private static final String SELECT_LIVE_PENDING_SQL = """
		select b.id, b.customer_id, b.showtime_id, b.status, b.created_at, b.expires_at, s.seat_id, s.price
		from booking b
		left join booked_seat s on s.booking_id = b.id
		where b.customer_id = ? and b.status = 'PENDING' and b.expires_at > ?
		order by s.seat_id
		""";

	private static final String SELECT_SEATS_FOR_BOOKINGS_SQL = """
		select booking_id, seat_id, price
		from booked_seat
		where booking_id = any (?)
		order by booking_id, seat_id
		""";

	private final BookingEntityRepository jpa;
	private final JdbcClient jdbc;

	JpaBookingRepository(BookingEntityRepository jpa) {
		this(jpa, (JdbcClient) null);
	}

	@Autowired
	JpaBookingRepository(BookingEntityRepository jpa, ObjectProvider<JdbcClient> jdbcProvider) {
		this(jpa, jdbcProvider != null ? jdbcProvider.getIfAvailable() : null);
	}

	JpaBookingRepository(BookingEntityRepository jpa, JdbcClient jdbc) {
		this.jpa = jpa;
		this.jdbc = jdbc;
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<Booking> findById(UUID id) {
		if (jdbc == null) {
			return jpa.findByIdWithSeats(id).map(BookingEntity::toBooking);
		}
		List<BookingJoinedRow> rows = jdbc.sql(SELECT_BY_ID_WITH_SEATS_SQL)
			.param(id)
			.query(JpaBookingRepository::mapJoinedRow)
			.list();
		return toSingleBooking(rows);
	}

	@Override
	@Transactional(readOnly = true)
	public List<Booking> findByCustomer(UUID customerId) {
		if (jdbc == null) {
			return jpa.findByCustomerIdOrderByCreatedAtDesc(customerId).stream().map(BookingEntity::toBooking).toList();
		}
		List<BookingHeaderRow> headers = jdbc.sql(SELECT_BY_CUSTOMER_SQL)
			.param(customerId)
			.query((rs, rowNum) -> mapHeaderRow(rs, false))
			.list();
		return assembleBookings(headers);
	}

	@Override
	@Transactional(readOnly = true)
	public PageSlice<Booking> findByCustomer(UUID customerId, PageQuery query) {
		if (jdbc == null) {
			Page<BookingEntity> page = jpa.findByCustomerIdOrderByCreatedAtDescIdDesc(
				customerId, PageRequest.of(query.page(), query.size()));
			return new PageSlice<>(page.getContent().stream().map(BookingEntity::toBooking).toList(),
				query.page(), query.size(), page.getTotalElements());
		}
		List<BookingHeaderRow> headers = jdbc.sql(SELECT_BY_CUSTOMER_PAGE_SQL)
			.param(customerId)
			.param(query.size())
			.param(query.offset())
			.query((rs, rowNum) -> mapHeaderRow(rs, true))
			.list();
		if (headers.isEmpty()) {
			long total = query.offset() == 0 ? 0L
				: jdbc.sql(COUNT_BY_CUSTOMER_SQL).param(customerId).query(Long.class).single();
			return new PageSlice<>(List.of(), query.page(), query.size(), total);
		}
		long total = headers.get(0).totalCount();
		return new PageSlice<>(assembleBookings(headers), query.page(), query.size(), total);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<Booking> findLivePending(UUID customerId, Instant now) {
		if (jdbc == null) {
			return jpa.findLivePending(customerId, now).map(BookingEntity::toBooking);
		}
		List<BookingJoinedRow> rows = jdbc.sql(SELECT_LIVE_PENDING_SQL)
			.param(customerId)
			.param(OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
			.query(JpaBookingRepository::mapJoinedRow)
			.list();
		return toSingleBooking(rows);
	}

	private List<Booking> assembleBookings(List<BookingHeaderRow> headers) {
		if (headers.isEmpty()) {
			return List.of();
		}
		UUID[] bookingIds = new UUID[headers.size()];
		Map<UUID, List<BookedSeat>> seatsByBooking = new LinkedHashMap<>(headers.size() * 2);
		for (int i = 0; i < headers.size(); i++) {
			UUID bookingId = headers.get(i).id();
			bookingIds[i] = bookingId;
			seatsByBooking.put(bookingId, new ArrayList<>());
		}
		jdbc.sql(SELECT_SEATS_FOR_BOOKINGS_SQL)
			.param(1, uuidArray(bookingIds))
			.query((rs, rowNum) -> {
				UUID bookingId = rs.getObject("booking_id", UUID.class);
				List<BookedSeat> target = seatsByBooking.get(bookingId);
				if (target != null) {
					target.add(new BookedSeat(rs.getObject("seat_id", UUID.class), rs.getLong("price")));
				}
				return null;
			})
			.list();
		List<Booking> result = new ArrayList<>(headers.size());
		for (BookingHeaderRow header : headers) {
			result.add(new Booking(header.id(), header.customerId(), header.showtimeId(), header.status(),
				header.createdAt(), header.expiresAt(), seatsByBooking.get(header.id())));
		}
		return result;
	}

	private static Optional<Booking> toSingleBooking(List<BookingJoinedRow> rows) {
		if (rows.isEmpty()) {
			return Optional.empty();
		}
		BookingJoinedRow first = rows.get(0);
		List<BookedSeat> seats = new ArrayList<>(rows.size());
		for (BookingJoinedRow row : rows) {
			if (row.seatId() != null) {
				seats.add(new BookedSeat(row.seatId(), row.price()));
			}
		}
		return Optional.of(new Booking(first.id(), first.customerId(), first.showtimeId(), first.status(),
			first.createdAt(), first.expiresAt(), seats));
	}

	private static BookingHeaderRow mapHeaderRow(ResultSet rs, boolean withTotalCount) throws SQLException {
		return new BookingHeaderRow(
			rs.getObject("id", UUID.class),
			rs.getObject("customer_id", UUID.class),
			rs.getObject("showtime_id", UUID.class),
			BookingStatus.valueOf(rs.getString("status")),
			rs.getObject("created_at", OffsetDateTime.class).toInstant(),
			rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
			withTotalCount ? rs.getLong("total_count") : 0L
		);
	}

	private static BookingJoinedRow mapJoinedRow(ResultSet rs, int rowNum) throws SQLException {
		return new BookingJoinedRow(
			rs.getObject("id", UUID.class),
			rs.getObject("customer_id", UUID.class),
			rs.getObject("showtime_id", UUID.class),
			BookingStatus.valueOf(rs.getString("status")),
			rs.getObject("created_at", OffsetDateTime.class).toInstant(),
			rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
			rs.getObject("seat_id", UUID.class),
			rs.getObject("price") != null ? rs.getLong("price") : 0L
		);
	}

	private static SqlTypeValue uuidArray(UUID[] values) {
		return (ps, paramIndex, sqlType, typeName) ->
			ps.setArray(paramIndex, ps.getConnection().createArrayOf("uuid", values));
	}

	private record BookingHeaderRow(
		UUID id,
		UUID customerId,
		UUID showtimeId,
		BookingStatus status,
		Instant createdAt,
		Instant expiresAt,
		long totalCount
	) {
	}

	private record BookingJoinedRow(
		UUID id,
		UUID customerId,
		UUID showtimeId,
		BookingStatus status,
		Instant createdAt,
		Instant expiresAt,
		UUID seatId,
		long price
	) {
	}
}
