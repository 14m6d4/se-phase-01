package vn.edu.uet.cinema.persistence.auditorium;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Persistable;
import vn.edu.uet.cinema.business.auditorium.Auditorium;
import vn.edu.uet.cinema.business.auditorium.Seat;

@Entity
@Table(name = "auditorium")
class AuditoriumEntity implements Persistable<UUID> {

	@Id
	private UUID id;
	private UUID cinemaId;
	private String name;
	private int rows;
	private int seatsPerRow;
	@OneToMany(mappedBy = "auditorium", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("rowLetter ASC, seatNumber ASC")
	private List<SeatEntity> seats = new ArrayList<>();
	@Transient
	private boolean isNew = false;

	protected AuditoriumEntity() {
	}

	@Override
	public UUID getId() {
		return id;
	}

	@Override
	public boolean isNew() {
		return isNew;
	}

	@PostLoad
	@PostPersist
	void markNotNew() {
		this.isNew = false;
	}

	static AuditoriumEntity from(Auditorium auditorium) {
		AuditoriumEntity entity = new AuditoriumEntity();
		entity.isNew = true;
		entity.id = auditorium.id();
		entity.cinemaId = auditorium.cinemaId();
		entity.name = auditorium.name();
		entity.rows = auditorium.rows();
		entity.seatsPerRow = auditorium.seatsPerRow();
		entity.seats = auditorium.seats().stream().map(seat -> SeatEntity.from(seat, entity)).collect(ArrayList::new,
			List::add, List::addAll);
		return entity;
	}

	Auditorium toAuditorium() {
		List<Seat> mappedSeats = seats.stream().map(SeatEntity::toSeat).toList();
		return new Auditorium(id, cinemaId, name, rows, seatsPerRow, mappedSeats);
	}
}
