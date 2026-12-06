package vn.edu.uet.cinema.persistence.account;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.util.UUID;
import org.springframework.data.domain.Persistable;
import vn.edu.uet.cinema.business.account.Account;
import vn.edu.uet.cinema.business.account.Role;

@Entity
@Table(name = "account")
class AccountEntity implements Persistable<UUID> {

	@Id
	private UUID id;
	private String email;
	private String passwordHash;
	private String fullName;
	@Enumerated(EnumType.STRING)
	private Role role;
	@Transient
	private boolean isNew = false;

	protected AccountEntity() {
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

	static AccountEntity newEntity(Account account) {
		return copy(account, true);
	}

	static AccountEntity existing(Account account) {
		return copy(account, false);
	}

	private static AccountEntity copy(Account account, boolean isNew) {
		AccountEntity entity = new AccountEntity();
		entity.isNew = isNew;
		entity.id = account.id();
		entity.email = account.email();
		entity.passwordHash = account.passwordHash();
		entity.fullName = account.fullName();
		entity.role = account.role();
		return entity;
	}

	Account toAccount() {
		return new Account(id, email, passwordHash, fullName, role);
	}
}
