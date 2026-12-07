package vn.edu.uet.cinema.persistence.account;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.uet.cinema.business.account.RefreshToken;
import vn.edu.uet.cinema.business.account.RefreshTokenRepository;

@Repository
class JpaRefreshTokenRepository implements RefreshTokenRepository {

	private static final String SELECT_BY_TOKEN_HASH_SQL = """
		select id, account_id, family_id, token_hash, created_at, expires_at, revoked_at, replaced_by_token_id
		from refresh_token
		where token_hash = ?
		""";

	private static final String ROTATE_CTE_SQL = """
		with rotated as (
			update refresh_token
			set revoked_at = ?, replaced_by_token_id = ?
			where id = ? and revoked_at is null
			returning id
		)
		insert into refresh_token (id, account_id, family_id, token_hash, created_at, expires_at, revoked_at, replaced_by_token_id)
		select ?, ?, ?, ?, ?, ?, cast(? as timestamptz), cast(? as uuid)
		from rotated
		""";

	private static final String REVOKE_BY_FAMILY_SQL = """
		update refresh_token set revoked_at = ? where family_id = ? and revoked_at is null
		""";

	private static final String REVOKE_BY_ACCOUNT_AND_FAMILY_SQL = """
		update refresh_token set revoked_at = ? where account_id = ? and family_id = ? and revoked_at is null
		""";

	private static final String REVOKE_BY_ACCOUNT_SQL = """
		update refresh_token set revoked_at = ? where account_id = ? and revoked_at is null
		""";

	private final RefreshTokenEntityRepository jpa;
	private final JdbcClient jdbc;

	JpaRefreshTokenRepository(RefreshTokenEntityRepository jpa) {
		this(jpa, (JdbcClient) null);
	}

	@Autowired
	JpaRefreshTokenRepository(RefreshTokenEntityRepository jpa, ObjectProvider<JdbcClient> jdbcProvider) {
		this(jpa, jdbcProvider != null ? jdbcProvider.getIfAvailable() : null);
	}

	JpaRefreshTokenRepository(RefreshTokenEntityRepository jpa, JdbcClient jdbc) {
		this.jpa = jpa;
		this.jdbc = jdbc;
	}

	@Override
	@Transactional
	public RefreshToken save(RefreshToken token) {
		return jpa.saveAndFlush(RefreshTokenEntity.from(token)).toRefreshToken();
	}

	@Override
	public Optional<RefreshToken> findByTokenHash(String tokenHash) {
		if (jdbc == null) {
			return jpa.findByTokenHash(tokenHash).map(RefreshTokenEntity::toRefreshToken);
		}
		return jdbc.sql(SELECT_BY_TOKEN_HASH_SQL)
			.param(tokenHash)
			.query(JpaRefreshTokenRepository::mapRefreshToken)
			.optional();
	}

	@Override
	@Transactional
	public boolean rotate(UUID previousTokenId, RefreshToken replacement, Instant revokedAt) {
		if (jdbc == null) {
			int updated = jpa.markRotated(previousTokenId, revokedAt, replacement.id());
			if (updated == 0) {
				return false;
			}
			jpa.saveAndFlush(RefreshTokenEntity.from(replacement));
			return true;
		}
		OffsetDateTime revokedOffset = OffsetDateTime.ofInstant(revokedAt, ZoneOffset.UTC);
		OffsetDateTime replacementRevokedOffset = replacement.revokedAt() != null
			? OffsetDateTime.ofInstant(replacement.revokedAt(), ZoneOffset.UTC)
			: null;
		int inserted = jdbc.sql(ROTATE_CTE_SQL)
			.param(1, revokedOffset)
			.param(2, replacement.id())
			.param(3, previousTokenId)
			.param(4, replacement.id())
			.param(5, replacement.accountId())
			.param(6, replacement.familyId())
			.param(7, replacement.tokenHash())
			.param(8, OffsetDateTime.ofInstant(replacement.createdAt(), ZoneOffset.UTC))
			.param(9, OffsetDateTime.ofInstant(replacement.expiresAt(), ZoneOffset.UTC))
			.param(10, replacementRevokedOffset, Types.TIMESTAMP_WITH_TIMEZONE)
			.param(11, replacement.replacedByTokenId(), Types.OTHER)
			.update();
		return inserted == 1;
	}

	@Override
	@Transactional
	public int revokeByFamilyId(UUID familyId, Instant revokedAt) {
		if (jdbc == null) {
			return jpa.revokeByFamilyId(familyId, revokedAt);
		}
		return jdbc.sql(REVOKE_BY_FAMILY_SQL)
			.param(OffsetDateTime.ofInstant(revokedAt, ZoneOffset.UTC))
			.param(familyId)
			.update();
	}

	@Override
	@Transactional
	public int revokeByAccountIdAndFamilyId(UUID accountId, UUID familyId, Instant revokedAt) {
		if (jdbc == null) {
			return jpa.revokeByAccountIdAndFamilyId(accountId, familyId, revokedAt);
		}
		return jdbc.sql(REVOKE_BY_ACCOUNT_AND_FAMILY_SQL)
			.param(OffsetDateTime.ofInstant(revokedAt, ZoneOffset.UTC))
			.param(accountId)
			.param(familyId)
			.update();
	}

	@Override
	@Transactional
	public int revokeByAccountId(UUID accountId, Instant revokedAt) {
		if (jdbc == null) {
			return jpa.revokeByAccountId(accountId, revokedAt);
		}
		return jdbc.sql(REVOKE_BY_ACCOUNT_SQL)
			.param(OffsetDateTime.ofInstant(revokedAt, ZoneOffset.UTC))
			.param(accountId)
			.update();
	}

	private static RefreshToken mapRefreshToken(ResultSet rs, int rowNum) throws SQLException {
		OffsetDateTime revokedAt = rs.getObject("revoked_at", OffsetDateTime.class);
		return new RefreshToken(
			rs.getObject("id", UUID.class),
			rs.getObject("account_id", UUID.class),
			rs.getObject("family_id", UUID.class),
			rs.getString("token_hash"),
			rs.getObject("created_at", OffsetDateTime.class).toInstant(),
			rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
			revokedAt != null ? revokedAt.toInstant() : null,
			rs.getObject("replaced_by_token_id", UUID.class)
		);
	}
}
