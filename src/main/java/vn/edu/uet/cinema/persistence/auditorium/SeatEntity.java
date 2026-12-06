package vn.edu.uet.cinema.persistence.auditorium;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.util.UUID;
import org.springframework.data.domain.Persistable;
import vn.edu.uet.cinema.business.auditorium.Seat;
import vn.edu.uet.cinema.business.auditorium.SeatType;

@Entity
@Table(name = "seat")
class SeatEntity implements Persistable<UUID> {

	@Id
	private UUID id;
	@ManyToOne
	@JoinColumn(name = "auditorium_id", nullable = false)
	private AuditoriumEntity auditorium;
	private String rowLetter;
	private int seatNumber;
	@Enumerated(EnumType.STRING)
	private SeatType type;
	@Transient
	private boolean isNew = false;

	protected SeatEntity() {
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

	static SeatEntity from(Seat seat, AuditoriumEntity auditorium) {
		SeatEntity entity = new SeatEntity();
		entity.isNew = true;
		entity.id = seat.id();
		entity.auditorium = auditorium;
		entity.rowLetter = seat.row();
		entity.seatNumber = seat.number();
		entity.type = seat.type();
		return entity;
	}

	Seat toSeat() {
		return new Seat(id, rowLetter, seatNumber, type);
	}
}
