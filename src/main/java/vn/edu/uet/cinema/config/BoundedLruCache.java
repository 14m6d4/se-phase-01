package vn.edu.uet.cinema.config;

import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Thread-safe bounded cache with idle TTL eviction and lock-free reads.
 * Uses power-of-two sharded segments for larger capacities to eliminate lock contention on concurrent reads.
 * Time units of {@code ttl} and {@code timeSource} must match (for example, both nanoseconds or both milliseconds).
 */
final class BoundedLruCache<K, V> {

	private static final int DEFAULT_SHARDS = 16;
	private static final int MIN_ENTRIES_FOR_SHARDING = 32;

	private final Shard<K, V>[] shards;
	private final int shardMask;

	@SuppressWarnings("unchecked")
	BoundedLruCache(int maxEntries, long ttl, LongSupplier timeSource) {
		if (maxEntries < 1) {
			throw new IllegalArgumentException("maxEntries must be positive");
		}
		if (ttl <= 0) {
			throw new IllegalArgumentException("ttl must be positive");
		}
		Objects.requireNonNull(timeSource, "timeSource must not be null");
		int shardCount = maxEntries < MIN_ENTRIES_FOR_SHARDING
			? 1
			: Math.min(DEFAULT_SHARDS, Integer.highestOneBit(maxEntries / 8));
		this.shards = new Shard[shardCount];
		this.shardMask = shardCount - 1;
		boolean trackStrictAccessOrder = shardCount == 1;
		int baseCapacity = maxEntries / shardCount;
		int remainder = maxEntries % shardCount;
		for (int i = 0; i < shardCount; i++) {
			int shardCapacity = baseCapacity + (i < remainder ? 1 : 0);
			this.shards[i] = new Shard<>(shardCapacity, ttl, timeSource, trackStrictAccessOrder);
		}
	}

	V get(K key) {
		if (key == null) {
			return null;
		}
		return shardFor(key).get(key);
	}

	V getOrCreate(K key, Function<? super K, ? extends V> factory) {
		Objects.requireNonNull(key, "key must not be null");
		Objects.requireNonNull(factory, "factory must not be null");
		return shardFor(key).getOrCreate(key, factory);
	}

	void putIfAbsent(K key, V value) {
		Objects.requireNonNull(key, "key must not be null");
		Objects.requireNonNull(value, "value must not be null");
		shardFor(key).putIfAbsent(key, value);
	}

	boolean remove(K key, V expectedValue) {
		if (key == null || expectedValue == null) {
			return false;
		}
		return shardFor(key).remove(key, expectedValue);
	}

	int size() {
		int total = 0;
		for (Shard<K, V> shard : shards) {
			total += shard.size();
		}
		return total;
	}

	int pruneExpired() {
		int removed = 0;
		for (Shard<K, V> shard : shards) {
			removed += shard.pruneExpired();
		}
		return removed;
	}

	int shardCount() {
		return shards.length;
	}

	private Shard<K, V> shardFor(K key) {
		if (shards.length == 1) {
			return shards[0];
		}
		int h = key.hashCode();
		h ^= (h >>> 16);
		return shards[h & shardMask];
	}

	private static final class Shard<K, V> {

		private final int maxEntries;
		private final long ttl;
		private final LongSupplier timeSource;
		private final boolean trackStrictAccessOrder;
		private final AtomicLong accessClock = new AtomicLong();
		private final ConcurrentHashMap<K, CacheEntry<V>> map;
		private final Object evictLock = new Object();

		Shard(int maxEntries, long ttl, LongSupplier timeSource, boolean trackStrictAccessOrder) {
			this.maxEntries = maxEntries;
			this.ttl = ttl;
			this.timeSource = timeSource;
			this.trackStrictAccessOrder = trackStrictAccessOrder;
			this.map = new ConcurrentHashMap<>(Math.min(maxEntries, 256));
		}

		V get(K key) {
			long now = timeSource.getAsLong();
			CacheEntry<V> entry = map.get(key);
			if (entry == null) {
				return null;
			}
			if (isExpired(entry, now)) {
				map.remove(key, entry);
				return null;
			}
			touch(entry, now);
			return entry.value;
		}

		V getOrCreate(K key, Function<? super K, ? extends V> factory) {
			long now = timeSource.getAsLong();
			CacheEntry<V> entry = map.get(key);
			if (entry != null) {
				if (!isExpired(entry, now)) {
					touch(entry, now);
					return entry.value;
				}
				map.remove(key, entry);
			}
			synchronized (evictLock) {
				now = timeSource.getAsLong();
				entry = map.get(key);
				if (entry != null) {
					if (!isExpired(entry, now)) {
						touch(entry, now);
						return entry.value;
					}
					map.remove(key, entry);
				}
				V value = Objects.requireNonNull(factory.apply(key), "factory must not return null");
				long seq = trackStrictAccessOrder ? accessClock.incrementAndGet() : now;
				map.put(key, new CacheEntry<>(value, now, seq));
				if (map.size() > maxEntries) {
					evictIfNeededLocked(now);
				}
				return value;
			}
		}

		void putIfAbsent(K key, V value) {
			synchronized (evictLock) {
				long now = timeSource.getAsLong();
				CacheEntry<V> existing = map.get(key);
				if (existing != null && !isExpired(existing, now)) {
					touch(existing, now);
					return;
				}
				long seq = trackStrictAccessOrder ? accessClock.incrementAndGet() : now;
				map.put(key, new CacheEntry<>(value, now, seq));
				if (map.size() > maxEntries) {
					evictIfNeededLocked(now);
				}
			}
		}

		boolean remove(K key, V expectedValue) {
			CacheEntry<V> existing = map.get(key);
			if (existing != null && Objects.equals(existing.value, expectedValue)) {
				return map.remove(key, existing);
			}
			return false;
		}

		int size() {
			return map.size();
		}

		int pruneExpired() {
			long now = timeSource.getAsLong();
			int removed = 0;
			Iterator<Map.Entry<K, CacheEntry<V>>> it = map.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<K, CacheEntry<V>> candidate = it.next();
				if (isExpired(candidate.getValue(), now) && map.remove(candidate.getKey(), candidate.getValue())) {
					removed++;
				}
			}
			return removed;
		}

		private void touch(CacheEntry<V> entry, long now) {
			if (entry.lastTouched != now) {
				entry.lastTouched = now;
			}
			if (trackStrictAccessOrder) {
				entry.accessSeq = accessClock.incrementAndGet();
			}
		}

		private boolean isExpired(CacheEntry<V> entry, long now) {
			return now - entry.lastTouched >= ttl;
		}

		private void evictIfNeededLocked(long now) {
			Iterator<Map.Entry<K, CacheEntry<V>>> it = map.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<K, CacheEntry<V>> candidate = it.next();
				if (isExpired(candidate.getValue(), now)) {
					map.remove(candidate.getKey(), candidate.getValue());
				}
			}
			while (map.size() > maxEntries) {
				K victimKey = null;
				CacheEntry<V> victimEntry = null;
				for (Map.Entry<K, CacheEntry<V>> candidate : map.entrySet()) {
					CacheEntry<V> val = candidate.getValue();
					if (victimEntry == null || isOlder(val, victimEntry)) {
						victimKey = candidate.getKey();
						victimEntry = val;
					}
				}
				if (victimKey == null) {
					break;
				}
				map.remove(victimKey, victimEntry);
			}
		}

		private boolean isOlder(CacheEntry<V> candidate, CacheEntry<V> currentVictim) {
			if (trackStrictAccessOrder) {
				return candidate.accessSeq < currentVictim.accessSeq;
			}
			if (candidate.lastTouched != currentVictim.lastTouched) {
				return candidate.lastTouched < currentVictim.lastTouched;
			}
			return candidate.accessSeq < currentVictim.accessSeq;
		}
	}

	private static final class CacheEntry<V> {

		final V value;
		volatile long lastTouched;
		volatile long accessSeq;

		CacheEntry(V value, long lastTouched, long accessSeq) {
			this.value = value;
			this.lastTouched = lastTouched;
			this.accessSeq = accessSeq;
		}
	}
}
