package vn.edu.uet.cinema.persistence.movie;

import static vn.edu.uet.cinema.persistence.ConstraintViolations.hasConstraint;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.uet.cinema.business.ConflictException;
import vn.edu.uet.cinema.business.PageQuery;
import vn.edu.uet.cinema.business.PageSlice;
import vn.edu.uet.cinema.business.audit.AuditLog;
import vn.edu.uet.cinema.business.audit.AuditLogRepository;
import vn.edu.uet.cinema.business.movie.AgeRating;
import vn.edu.uet.cinema.business.movie.Movie;
import vn.edu.uet.cinema.business.movie.MovieRepository;

@Repository
class JpaMovieRepository implements MovieRepository {

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("title"), Sort.Order.asc("id"));
	private static final String SELECT_COLUMNS = """
		select id, title, description, duration_minutes, genre, age_rating, release_date, poster_url
		from movie
		""";
	private static final String SELECT_ALL_SQL = SELECT_COLUMNS + " order by title, id";
	private static final String SELECT_PAGE_SQL = """
		select id, title, description, duration_minutes, genre, age_rating, release_date, poster_url,
			count(*) over() as total_count
		from movie
		order by title, id
		limit ? offset ?
		""";
	private static final String COUNT_ALL_SQL = "select count(*) from movie";
	private static final String SELECT_BY_ID_SQL = SELECT_COLUMNS + " where id = ?";

	private final MovieEntityRepository jpa;
	private final JdbcClient jdbc;
	private final AuditLogRepository auditLogs;

	JpaMovieRepository(MovieEntityRepository jpa) {
		this(jpa, (JdbcClient) null, AuditLogRepository.noop());
	}

	@Autowired
	JpaMovieRepository(MovieEntityRepository jpa, ObjectProvider<AuditLogRepository> auditLogsProvider,
		ObjectProvider<JdbcClient> jdbcProvider) {
		this(jpa, jdbcProvider != null ? jdbcProvider.getIfAvailable() : null,
			auditLogsProvider != null ? auditLogsProvider.getIfAvailable(AuditLogRepository::noop)
				: AuditLogRepository.noop());
	}

	JpaMovieRepository(MovieEntityRepository jpa, AuditLogRepository auditLogs) {
		this(jpa, null, auditLogs);
	}

	JpaMovieRepository(MovieEntityRepository jpa, JdbcClient jdbc, AuditLogRepository auditLogs) {
		this.jpa = jpa;
		this.jdbc = jdbc;
		this.auditLogs = auditLogs != null ? auditLogs : AuditLogRepository.noop();
	}

	@Override
	public List<Movie> findAll() {
		if (jdbc == null) {
			return jpa.findAll().stream().map(MovieEntity::toMovie).toList();
		}
		return jdbc.sql(SELECT_ALL_SQL).query(JpaMovieRepository::mapMovie).list();
	}

	@Override
	public PageSlice<Movie> findAll(PageQuery query) {
		if (jdbc == null) {
			Page<MovieEntity> page = jpa.findAll(PageRequest.of(query.page(), query.size(), DEFAULT_SORT));
			return new PageSlice<>(page.getContent().stream().map(MovieEntity::toMovie).toList(),
				query.page(), query.size(), page.getTotalElements());
		}
		long[] total = {-1L};
		List<Movie> rows = jdbc.sql(SELECT_PAGE_SQL)
			.param(query.size())
			.param(query.offset())
			.query((rs, rowNum) -> {
				if (total[0] < 0) {
					total[0] = rs.getLong("total_count");
				}
				return mapMovie(rs, rowNum);
			})
			.list();
		if (rows.isEmpty()) {
			long count = query.offset() == 0 ? 0L : jdbc.sql(COUNT_ALL_SQL).query(Long.class).single();
			return new PageSlice<>(List.of(), query.page(), query.size(), count);
		}
		return new PageSlice<>(new ArrayList<>(rows), query.page(), query.size(), total[0]);
	}

	@Override
	public Optional<Movie> findById(UUID id) {
		if (jdbc == null) {
			return jpa.findById(id).map(MovieEntity::toMovie);
		}
		return jdbc.sql(SELECT_BY_ID_SQL).param(id).query(JpaMovieRepository::mapMovie).optional();
	}

	private static Movie mapMovie(ResultSet rs, int rowNum) throws SQLException {
		return new Movie(
			rs.getObject("id", UUID.class),
			rs.getString("title"),
			rs.getString("description"),
			rs.getInt("duration_minutes"),
			rs.getString("genre"),
			AgeRating.valueOf(rs.getString("age_rating")),
			rs.getObject("release_date", LocalDate.class),
			rs.getString("poster_url")
		);
	}

	@Override
	public Movie save(Movie movie) {
		return jpa.save(MovieEntity.newEntity(movie)).toMovie();
	}

	@Override
	@Transactional
	public Movie save(Movie movie, AuditLog auditLog) {
		Movie saved = jpa.saveAndFlush(MovieEntity.newEntity(movie)).toMovie();
		if (auditLog != null) {
			auditLogs.append(auditLog);
		}
		return saved;
	}

	@Override
	public Movie update(Movie movie) {
		return jpa.save(MovieEntity.existing(movie)).toMovie();
	}

	@Override
	@Transactional
	public Movie update(Movie movie, AuditLog auditLog) {
		Movie saved = jpa.saveAndFlush(MovieEntity.existing(movie)).toMovie();
		if (auditLog != null) {
			auditLogs.append(auditLog);
		}
		return saved;
	}

	@Override
	@Transactional
	public void deleteById(UUID id) {
		deleteById(id, null);
	}

	@Override
	@Transactional
	public void deleteById(UUID id, AuditLog auditLog) {
		try {
			jpa.deleteById(id);
			jpa.flush();
			if (auditLog != null) {
				auditLogs.append(auditLog);
			}
		} catch (DataIntegrityViolationException e) {
			if (hasConstraint(e, "fk_showtime_movie")) {
				throw new ConflictException("Movie has Showtimes");
			}
			throw e;
		}
	}
}
