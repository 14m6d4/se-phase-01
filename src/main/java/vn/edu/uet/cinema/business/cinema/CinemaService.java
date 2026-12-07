package vn.edu.uet.cinema.business.cinema;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import vn.edu.uet.cinema.business.ConflictException;
import vn.edu.uet.cinema.business.NotFoundException;
import vn.edu.uet.cinema.business.PageQuery;
import vn.edu.uet.cinema.business.PageSlice;
import vn.edu.uet.cinema.business.audit.AuditAction;
import vn.edu.uet.cinema.business.audit.AuditDetails;
import vn.edu.uet.cinema.business.audit.AuditLog;
import vn.edu.uet.cinema.business.audit.AuditTargetType;
import vn.edu.uet.cinema.business.auditorium.AuditoriumRepository;

public class CinemaService {

	private static final int MAX_ID_CACHE_ENTRIES = 4096;
	private static final int MAX_PAGE_CACHE_ENTRIES = 256;

	private final CinemaRepository cinemas;
	private final AuditoriumRepository auditoriums;
	private final Map<UUID, Cinema> byIdCache = new ConcurrentHashMap<>();
	private final Map<PageQuery, PageSlice<Cinema>> pageCache = new ConcurrentHashMap<>();
	private volatile List<Cinema> allCache;
	private final AtomicLong epoch = new AtomicLong();

	public CinemaService(CinemaRepository cinemas, AuditoriumRepository auditoriums) {
		this.cinemas = cinemas;
		this.auditoriums = auditoriums;
	}

	public Cinema create(String name, String address) {
		return create(null, name, address, Instant.now());
	}

	public Cinema create(UUID actorId, String name, String address, Instant now) {
		Cinema cinema = new Cinema(UUID.randomUUID(), name, address);
		Cinema saved;
		if (actorId == null) {
			saved = cinemas.save(cinema);
		} else {
			String details = AuditDetails.builder()
				.put("name", name)
				.put("address", address)
				.toJson();
			saved = cinemas.save(cinema, AuditLog.of(actorId, AuditAction.CINEMA_CREATED, AuditTargetType.CINEMA,
				cinema.id(), details, now != null ? now : Instant.now()));
		}
		invalidateCaches(null);
		return saved;
	}

	public List<Cinema> list() {
		List<Cinema> cached = allCache;
		if (cached != null) {
			return cached;
		}
		long epochBeforeRead = epoch.get();
		List<Cinema> loaded = List.copyOf(cinemas.findAll());
		if (epoch.get() == epochBeforeRead) {
			allCache = loaded;
			if (epoch.get() != epochBeforeRead) {
				allCache = null;
			}
		}
		return loaded;
	}

	public PageSlice<Cinema> list(PageQuery query) {
		PageSlice<Cinema> cached = pageCache.get(query);
		if (cached != null) {
			return cached;
		}
		long epochBeforeRead = epoch.get();
		PageSlice<Cinema> loaded = cinemas.findAll(query);
		if (epoch.get() == epochBeforeRead) {
			if (pageCache.size() >= MAX_PAGE_CACHE_ENTRIES) {
				pageCache.clear();
			}
			pageCache.putIfAbsent(query, loaded);
			if (epoch.get() != epochBeforeRead) {
				pageCache.remove(query, loaded);
			}
		}
		return loaded;
	}

	public Cinema get(UUID id) {
		Cinema cached = byIdCache.get(id);
		if (cached != null) {
			return cached;
		}
		long epochBeforeRead = epoch.get();
		Cinema loaded = cinemas.findById(id).orElseThrow(() -> new NotFoundException("Cinema not found"));
		if (epoch.get() == epochBeforeRead) {
			if (byIdCache.size() >= MAX_ID_CACHE_ENTRIES) {
				byIdCache.clear();
			}
			byIdCache.putIfAbsent(id, loaded);
			if (epoch.get() != epochBeforeRead) {
				byIdCache.remove(id, loaded);
			}
		}
		return loaded;
	}

	public Cinema update(UUID id, String name, String address) {
		return update(null, id, name, address, Instant.now());
	}

	public Cinema update(UUID actorId, UUID id, String name, String address, Instant now) {
		get(id);
		Cinema updated = new Cinema(id, name, address);
		Cinema saved;
		if (actorId == null) {
			saved = cinemas.update(updated);
		} else {
			String details = AuditDetails.builder()
				.put("name", name)
				.put("address", address)
				.toJson();
			saved = cinemas.update(updated, AuditLog.of(actorId, AuditAction.CINEMA_UPDATED, AuditTargetType.CINEMA,
				id, details, now != null ? now : Instant.now()));
		}
		invalidateCaches(id);
		return saved;
	}

	public void delete(UUID id) {
		delete(null, id, Instant.now());
	}

	public void delete(UUID actorId, UUID id, Instant now) {
		Cinema existing = get(id);
		if (auditoriums.existsByCinemaId(id)) {
			throw new ConflictException("Cinema has Auditoriums");
		}
		if (actorId == null) {
			cinemas.deleteById(id);
		} else {
			String details = AuditDetails.builder()
				.put("name", existing.name())
				.toJson();
			cinemas.deleteById(id, AuditLog.of(actorId, AuditAction.CINEMA_DELETED, AuditTargetType.CINEMA,
				id, details, now != null ? now : Instant.now()));
		}
		invalidateCaches(id);
	}

	private void invalidateCaches(UUID id) {
		epoch.incrementAndGet();
		allCache = null;
		pageCache.clear();
		if (id != null) {
			byIdCache.remove(id);
		}
	}
}
