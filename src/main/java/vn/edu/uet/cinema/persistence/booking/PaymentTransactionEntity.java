package vn.edu.uet.cinema.persistence.booking;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;
import vn.edu.uet.cinema.business.booking.PaymentTransaction;
import vn.edu.uet.cinema.business.booking.PaymentTransactionStatus;
import vn.edu.uet.cinema.business.booking.PaymentTransactionType;

@Entity
@Table(name = "payment_transaction")
class PaymentTransactionEntity implements Persistable<UUID> {

	@Id
	private UUID id;
	@Column(name = "booking_id", nullable = false)
	private UUID bookingId;
	@Column(name = "customer_id", nullable = false)
	private UUID customerId;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private PaymentTransactionType type;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24)
	private PaymentTransactionStatus status;
	@Column(nullable = false)
	private long amount;
	@Column(name = "idempotency_key", length = 128)
	private String idempotencyKey;
	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;
	@Transient
	private boolean isNew = false;

	protected PaymentTransactionEntity() {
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

	static PaymentTransactionEntity from(PaymentTransaction transaction) {
		PaymentTransactionEntity entity = new PaymentTransactionEntity();
		entity.isNew = true;
		entity.id = transaction.id();
		entity.bookingId = transaction.bookingId();
		entity.customerId = transaction.customerId();
		entity.type = transaction.type();
		entity.status = transaction.status();
		entity.amount = transaction.amount();
		entity.idempotencyKey = transaction.idempotencyKey();
		entity.createdAt = transaction.createdAt();
		entity.updatedAt = transaction.updatedAt();
		return entity;
	}

	PaymentTransaction toPaymentTransaction() {
		return new PaymentTransaction(id, bookingId, customerId, type, status, amount, idempotencyKey, createdAt,
			updatedAt);
	}
}
