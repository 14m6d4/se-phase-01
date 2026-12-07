package vn.edu.uet.cinema.business.showtime;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import vn.edu.uet.cinema.business.showtime.inventory.SeatStatus;

/** Immutable layout-ordered priced seats and current non-available seat statuses for a scheduled showtime. */
public record SeatMapData(UUID showtimeId, List<PricedSeat> pricedSeats, Map<UUID, SeatStatus> statuses) {
}
