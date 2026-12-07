package vn.edu.uet.cinema.business.movie;

import java.time.Instant;
import java.time.LocalDate;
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
import vn.edu.uet.cinema.business.showtime.ShowtimeRepository;

public class MovieService {

	private static final int MAX_ID_CACHE_ENTRIES = 4096;
	private static final int MAX_PAGE_CACHE_ENTRIES = 256;

	private final MovieRepository movies;
	private final ShowtimeRepository showtimes;
	private final Map<UUID, Movie> byIdCache = new ConcurrentHashMap<>();
	private final Map<PageQuery, PageSlice<Movie>> pageCache = new ConcurrentHashMap<>();
	private volatile List<Movie> allCache;
	private final AtomicLong epoch = new AtomicLong();

	public MovieService(MovieRepository movies, ShowtimeRepository showtimes) {
		this.movies = movies;
		this.showtimes = showtimes;
	}

	public Movie create(String title, String description, int durationMinutes, String genre, AgeRating ageRating,
		LocalDate releaseDate, String posterUrl) {
		return create(null, title, description, durationMinutes, genre, ageRating, releaseDate, posterUrl,
			Instant.now());
	}

	public Movie create(UUID actorId, String title, String description, int durationMinutes, String genre,
		AgeRating ageRating, LocalDate releaseDate, String posterUrl, Instant now) {
		Movie movie = new Movie(UUID.randomUUID(), title, description, durationMinutes, genre, ageRating,
			releaseDate, posterUrl);
		Movie saved;
		if (actorId == null) {
			saved = movies.save(movie);
		} else {
			String details = AuditDetails.builder()
				.put("title", title)
				.put("durationMinutes", durationMinutes)
				.put("genre", genre)
				.put("ageRating", ageRating)
				.toJson();
			saved = movies.save(movie, AuditLog.of(actorId, AuditAction.MOVIE_CREATED, AuditTargetType.MOVIE,
				movie.id(), details, now != null ? now : Instant.now()));
		}
		invalidateCaches(null);
		return saved;
	}

	public List<Movie> list() {
		List<Movie> cached = allCache;
		if (cached != null) {
			return cached;
		}
		long epochBeforeRead = epoch.get();
		List<Movie> loaded = List.copyOf(movies.findAll());
		if (epoch.get() == epochBeforeRead) {
			allCache = loaded;
			if (epoch.get() != epochBeforeRead) {
				allCache = null;
			}
		}
		return loaded;
	}

	public PageSlice<Movie> list(PageQuery query) {
		PageSlice<Movie> cached = pageCache.get(query);
		if (cached != null) {
			return cached;
		}
		long epochBeforeRead = epoch.get();
		PageSlice<Movie> loaded = movies.findAll(query);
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

	public Movie get(UUID id) {
		Movie cached = byIdCache.get(id);
		if (cached != null) {
			return cached;
		}
		long epochBeforeRead = epoch.get();
		Movie loaded = movies.findById(id).orElseThrow(() -> new NotFoundException("Movie not found"));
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

	public Movie update(UUID id, String title, String description, int durationMinutes, String genre,
		AgeRating ageRating, LocalDate releaseDate, String posterUrl) {
		return update(null, id, title, description, durationMinutes, genre, ageRating, releaseDate, posterUrl,
			Instant.now());
	}

	public Movie update(UUID actorId, UUID id, String title, String description, int durationMinutes, String genre,
		AgeRating ageRating, LocalDate releaseDate, String posterUrl, Instant now) {
		get(id);
		Movie updated = new Movie(id, title, description, durationMinutes, genre, ageRating, releaseDate, posterUrl);
		Movie saved;
		if (actorId == null) {
			saved = movies.update(updated);
		} else {
			String details = AuditDetails.builder()
				.put("title", title)
				.put("durationMinutes", durationMinutes)
				.put("genre", genre)
				.put("ageRating", ageRating)
				.toJson();
			saved = movies.update(updated, AuditLog.of(actorId, AuditAction.MOVIE_UPDATED, AuditTargetType.MOVIE,
				id, details, now != null ? now : Instant.now()));
		}
		invalidateCaches(id);
		return saved;
	}

	public void delete(UUID id) {
		delete(null, id, Instant.now());
	}

	public void delete(UUID actorId, UUID id, Instant now) {
		Movie existing = get(id);
		if (showtimes.existsByMovieId(id)) {
			throw new ConflictException("Movie has Showtimes");
		}
		if (actorId == null) {
			movies.deleteById(id);
		} else {
			String details = AuditDetails.builder()
				.put("title", existing.title())
				.toJson();
			movies.deleteById(id, AuditLog.of(actorId, AuditAction.MOVIE_DELETED, AuditTargetType.MOVIE,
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
