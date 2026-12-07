package vn.edu.uet.cinema.persistence.cinema;

import static vn.edu.uet.cinema.persistence.ConstraintViolations.hasConstraint;

import java.sql.ResultSet;
import java.sql.SQLException;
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
import vn.edu.uet.cinema.business.cinema.Cinema;
import vn.edu.uet.cinema.business.cinema.CinemaRepository;

@Repository
class JpaCinemaRepository implements CinemaRepository {

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
	private static final String SELECT_ALL_SQL = "select id, name, address from cinema order by name, id";
	private static final String SELECT_PAGE_SQL = """
		select id, name, address, count(*) over() as total_count
		from cinema
		order by name, id
		limit ? offset ?
		""";
	private static final String COUNT_ALL_SQL = "select count(*) from cinema";
	private static final String SELECT_BY_ID_SQL = "select id, name, address from cinema where id = ?";

	private final CinemaEntityRepository jpa;
	private final JdbcClient jdbc;
	private final AuditLogRepository auditLogs;

	JpaCinemaRepository(CinemaEntityRepository jpa) {
		this(jpa, (JdbcClient) null, AuditLogRepository.noop());
	}

	@Autowired
	JpaCinemaRepository(CinemaEntityRepository jpa, ObjectProvider<AuditLogRepository> auditLogsProvider,
		ObjectProvider<JdbcClient> jdbcProvider) {
		this(jpa, jdbcProvider != null ? jdbcProvider.getIfAvailable() : null,
			auditLogsProvider != null ? auditLogsProvider.getIfAvailable(AuditLogRepository::noop)
				: AuditLogRepository.noop());
	}

	JpaCinemaRepository(CinemaEntityRepository jpa, AuditLogRepository auditLogs) {
		this(jpa, null, auditLogs);
	}

	JpaCinemaRepository(CinemaEntityRepository jpa, JdbcClient jdbc, AuditLogRepository auditLogs) {
		this.jpa = jpa;
		this.jdbc = jdbc;
		this.auditLogs = auditLogs != null ? auditLogs : AuditLogRepository.noop();
	}

	@Override
	public List<Cinema> findAll() {
		if (jdbc == null) {
			return jpa.findAll().stream().map(CinemaEntity::toCinema).toList();
		}
		return jdbc.sql(SELECT_ALL_SQL).query(JpaCinemaRepository::mapCinema).list();
	}

	@Override
	public PageSlice<Cinema> findAll(PageQuery query) {
		if (jdbc == null) {
			Page<CinemaEntity> page = jpa.findAll(PageRequest.of(query.page(), query.size(), DEFAULT_SORT));
			return new PageSlice<>(page.getContent().stream().map(CinemaEntity::toCinema).toList(),
				query.page(), query.size(), page.getTotalElements());
		}
		long[] total = {-1L};
		List<Cinema> rows = jdbc.sql(SELECT_PAGE_SQL)
			.param(query.size())
			.param(query.offset())
			.query((rs, rowNum) -> {
				if (total[0] < 0) {
					total[0] = rs.getLong("total_count");
				}
				return mapCinema(rs, rowNum);
			})
			.list();
		if (rows.isEmpty()) {
			long count = query.offset() == 0 ? 0L : jdbc.sql(COUNT_ALL_SQL).query(Long.class).single();
			return new PageSlice<>(List.of(), query.page(), query.size(), count);
		}
		return new PageSlice<>(new ArrayList<>(rows), query.page(), query.size(), total[0]);
	}

	@Override
	public Optional<Cinema> findById(UUID id) {
		if (jdbc == null) {
			return jpa.findById(id).map(CinemaEntity::toCinema);
		}
		return jdbc.sql(SELECT_BY_ID_SQL).param(id).query(JpaCinemaRepository::mapCinema).optional();
	}

	private static Cinema mapCinema(ResultSet rs, int rowNum) throws SQLException {
		return new Cinema(
			rs.getObject("id", UUID.class),
			rs.getString("name"),
			rs.getString("address")
		);
	}

	@Override
	public Cinema save(Cinema cinema) {
		return jpa.save(CinemaEntity.newEntity(cinema)).toCinema();
	}

	@Override
	@Transactional
	public Cinema save(Cinema cinema, AuditLog auditLog) {
		Cinema saved = jpa.saveAndFlush(CinemaEntity.newEntity(cinema)).toCinema();
		if (auditLog != null) {
			auditLogs.append(auditLog);
		}
		return saved;
	}

	@Override
	public Cinema update(Cinema cinema) {
		return jpa.save(CinemaEntity.existing(cinema)).toCinema();
	}

	@Override
	@Transactional
	public Cinema update(Cinema cinema, AuditLog auditLog) {
		Cinema saved = jpa.saveAndFlush(CinemaEntity.existing(cinema)).toCinema();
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
			if (hasConstraint(e, "fk_auditorium_cinema")) {
				throw new ConflictException("Cinema has Auditoriums");
			}
			throw e;
		}
	}
}
