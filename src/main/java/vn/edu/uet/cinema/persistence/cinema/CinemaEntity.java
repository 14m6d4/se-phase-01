package vn.edu.uet.cinema.persistence.cinema;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.util.UUID;
import org.springframework.data.domain.Persistable;
import vn.edu.uet.cinema.business.cinema.Cinema;

@Entity
@Table(name = "cinema")
class CinemaEntity implements Persistable<UUID> {

	@Id
	private UUID id;
	private String name;
	@Column(columnDefinition = "text")
	private String address;
	@Transient
	private boolean isNew = false;

	protected CinemaEntity() {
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

	static CinemaEntity newEntity(Cinema cinema) {
		return copy(cinema, true);
	}

	static CinemaEntity existing(Cinema cinema) {
		return copy(cinema, false);
	}

	private static CinemaEntity copy(Cinema cinema, boolean isNew) {
		CinemaEntity entity = new CinemaEntity();
		entity.isNew = isNew;
		entity.id = cinema.id();
		entity.name = cinema.name();
		entity.address = cinema.address();
		return entity;
	}

	Cinema toCinema() {
		return new Cinema(id, name, address);
	}
}
