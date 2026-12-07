package vn.edu.uet.cinema.config;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Thread-safe bounded LRU cache with idle TTL eviction.
 * Uses power-of-two sharded segments for larger capacities to reduce lock contention across threads.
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
		int baseCapacity = maxEntries / shardCount;
		int remainder = maxEntries % shardCount;
		for (int i = 0; i < shardCount; i++) {
			int shardCapacity = baseCapacity + (i < remainder ? 1 : 0);
			this.shards[i] = new Shard<>(shardCapacity, ttl, timeSource);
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
		private final LinkedHashMap<K, CacheEntry<V>> map;
		private final Object lock = new Object();

		Shard(int maxEntries, long ttl, LongSupplier timeSource) {
			this.maxEntries = maxEntries;
			this.ttl = ttl;
			this.timeSource = timeSource;
			this.map = new LinkedHashMap<>(Math.min(maxEntries, 256), 0.75f, true);
		}

		V get(K key) {
			synchronized (lock) {
				long now = timeSource.getAsLong();
				CacheEntry<V> entry = map.get(key);
				if (entry == null) {
					return null;
				}
				if (isExpired(entry, now)) {
					map.remove(key);
					return null;
				}
				entry.lastTouched = now;
				return entry.value;
			}
		}

		V getOrCreate(K key, Function<? super K, ? extends V> factory) {
			synchronized (lock) {
				long now = timeSource.getAsLong();
				evictExpiredLocked(now);
				CacheEntry<V> entry = map.get(key);
				if (entry != null) {
					entry.lastTouched = now;
					return entry.value;
				}
				V value = Objects.requireNonNull(factory.apply(key), "factory must not return null");
				map.put(key, new CacheEntry<>(value, now));
				evictOverflowLocked();
				return value;
			}
		}

		void putIfAbsent(K key, V value) {
			synchronized (lock) {
				long now = timeSource.getAsLong();
				evictExpiredLocked(now);
				CacheEntry<V> existing = map.get(key);
				if (existing != null) {
					existing.lastTouched = now;
					return;
				}
				map.put(key, new CacheEntry<>(value, now));
				evictOverflowLocked();
			}
		}

		boolean remove(K key, V expectedValue) {
			synchronized (lock) {
				CacheEntry<V> existing = map.get(key);
				if (existing != null && Objects.equals(existing.value, expectedValue)) {
					map.remove(key);
					return true;
				}
				return false;
			}
		}

		int size() {
			synchronized (lock) {
				return map.size();
			}
		}

		int pruneExpired() {
			synchronized (lock) {
				return evictExpiredLocked(timeSource.getAsLong());
			}
		}

		private boolean isExpired(CacheEntry<V> entry, long now) {
			return now - entry.lastTouched >= ttl;
		}

		private int evictExpiredLocked(long now) {
			int removed = 0;
			Iterator<Map.Entry<K, CacheEntry<V>>> it = map.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<K, CacheEntry<V>> oldest = it.next();
				if (isExpired(oldest.getValue(), now)) {
					it.remove();
					removed++;
				} else {
					// LinkedHashMap(accessOrder=true) with monotonic now inside lock keeps entries ordered by lastTouched.
					break;
				}
			}
			return removed;
		}

		private void evictOverflowLocked() {
			if (map.size() <= maxEntries) {
				return;
			}
			Iterator<Map.Entry<K, CacheEntry<V>>> it = map.entrySet().iterator();
			while (map.size() > maxEntries && it.hasNext()) {
				it.next();
				it.remove();
			}
		}
	}

	private static final class CacheEntry<V> {

		final V value;
		long lastTouched;

		CacheEntry(V value, long lastTouched) {
			this.value = value;
			this.lastTouched = lastTouched;
		}
	}
}
