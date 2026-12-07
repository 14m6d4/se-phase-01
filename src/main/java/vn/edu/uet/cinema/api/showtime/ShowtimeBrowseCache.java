package vn.edu.uet.cinema.api.showtime;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.uet.cinema.api.showtime.ShowtimeController.SeatMapResponse;
import vn.edu.uet.cinema.api.showtime.ShowtimeController.ShowtimeResponse;
import vn.edu.uet.cinema.business.showtime.PricedSeat;
import vn.edu.uet.cinema.business.showtime.SeatMapData;
import vn.edu.uet.cinema.business.showtime.SeatMapEntry;
import vn.edu.uet.cinema.business.showtime.Showtime;
import vn.edu.uet.cinema.business.showtime.inventory.SeatStatus;

/**
 * Caches serialized JSON responses, O(1) weak ETags, and static seat-map templates for the public Browse hot path.
 */
final class ShowtimeBrowseCache {

	private static final CacheControl SHOWTIME_LIST_CACHE = CacheControl.maxAge(60, TimeUnit.SECONDS).cachePublic();
	private static final String SHOWTIME_LIST_CACHE_HEADER = SHOWTIME_LIST_CACHE.getHeaderValue();
	private static final int MAX_SERIALIZED_LIST_CACHE_ENTRIES = 1024;
	private static final int MAX_SEAT_TEMPLATE_CACHE_ENTRIES = 4096;
	private static final HttpHeaders JSON_HEADERS = readOnlyJsonHeaders();

	record ShowtimeListKey(LocalDate date, UUID cinemaId, UUID movieId) {
	}

	private record SerializedShowtimeList(
		long epoch,
		List<Showtime> matches,
		String etag,
		ResponseEntity<byte[]> okResponse,
		ResponseEntity<byte[]> notModifiedResponse) {
	}

	private final JsonMapper jsonMapper;
	private final Map<ShowtimeListKey, SerializedShowtimeList> serializedListCache = new ConcurrentHashMap<>();
	private final Map<UUID, SeatMapTemplate> seatTemplateCache = new ConcurrentHashMap<>();

	ShowtimeBrowseCache(JsonMapper jsonMapper) {
		this.jsonMapper = jsonMapper;
	}

	ResponseEntity<byte[]> listResponse(ShowtimeListKey key, long epochBefore, List<Showtime> matches, long epochAfter,
		HttpServletRequest request) {
		SerializedShowtimeList entry = serializedListCache.get(key);
		if (entry == null || epochBefore != epochAfter || entry.epoch() != epochAfter
			|| (entry.matches() != matches && !entry.matches().equals(matches))) {
			entry = buildShowtimeListEntry(epochAfter, matches);
			if (epochBefore == epochAfter) {
				if (serializedListCache.size() >= MAX_SERIALIZED_LIST_CACHE_ENTRIES) {
					serializedListCache.clear();
				}
				serializedListCache.put(key, entry);
			}
		}
		if (matchesIfNoneMatch(request, entry.etag())) {
			return entry.notModifiedResponse();
		}
		return entry.okResponse();
	}

	ResponseEntity<byte[]> renderSeatMap(SeatMapData data) {
		SeatMapTemplate template = seatTemplateCache.get(data.showtimeId());
		if (template == null || template.pricedSeats() != data.pricedSeats()) {
			template = SeatMapTemplate.from(data.pricedSeats(), jsonMapper);
			if (seatTemplateCache.size() >= MAX_SEAT_TEMPLATE_CACHE_ENTRIES) {
				seatTemplateCache.clear();
			}
			seatTemplateCache.put(data.showtimeId(), template);
		}
		return template.render(data.statuses());
	}

	ResponseEntity<byte[]> serializeFallbackSeatMap(List<SeatMapEntry> entries) {
		List<SeatMapResponse> responses = new ArrayList<>(entries.size());
		for (SeatMapEntry entry : entries) {
			responses.add(SeatMapResponse.from(entry.seat().seat(), entry.seat().price(), entry.status()));
		}
		return new ResponseEntity<>(jsonMapper.writeValueAsBytes(responses), JSON_HEADERS, HttpStatus.OK);
	}

	void evictSeatTemplate(UUID showtimeId) {
		seatTemplateCache.remove(showtimeId);
	}

	private SerializedShowtimeList buildShowtimeListEntry(long epoch, List<Showtime> matches) {
		List<ShowtimeResponse> body = new ArrayList<>(matches.size());
		for (Showtime showtime : matches) {
			body.add(ShowtimeResponse.from(showtime));
		}
		byte[] bytes = jsonMapper.writeValueAsBytes(body);
		String etag = computeWeakEtag(epoch, bytes);

		HttpHeaders okHeaders = new HttpHeaders();
		okHeaders.setContentType(MediaType.APPLICATION_JSON);
		okHeaders.setCacheControl(SHOWTIME_LIST_CACHE_HEADER);
		okHeaders.setETag(etag);
		ResponseEntity<byte[]> okResponse = new ResponseEntity<>(bytes, HttpHeaders.readOnlyHttpHeaders(okHeaders),
			HttpStatus.OK);

		HttpHeaders notModifiedHeaders = new HttpHeaders();
		notModifiedHeaders.setCacheControl(SHOWTIME_LIST_CACHE_HEADER);
		notModifiedHeaders.setETag(etag);
		ResponseEntity<byte[]> notModifiedResponse = ResponseEntity.status(HttpStatus.NOT_MODIFIED)
			.headers(HttpHeaders.readOnlyHttpHeaders(notModifiedHeaders))
			.build();

		return new SerializedShowtimeList(epoch, matches, etag, okResponse, notModifiedResponse);
	}

	private static String computeWeakEtag(long epoch, byte[] payload) {
		long h = 0xcbf29ce484222325L;
		for (int i = 0; i < Long.BYTES; i++) {
			h ^= (epoch >>> (i * 8)) & 0xffL;
			h *= 0x100000001b3L;
		}
		for (byte b : payload) {
			h ^= (b & 0xffL);
			h *= 0x100000001b3L;
		}
		return "W/\"st-" + Long.toHexString(epoch) + "-" + Long.toHexString(h) + "\"";
	}

	static boolean matchesIfNoneMatch(HttpServletRequest request, String currentEtag) {
		if (request.getHeader(HttpHeaders.IF_NONE_MATCH) == null) {
			return false;
		}
		String currentOpaque = stripWeakPrefix(currentEtag);
		Enumeration<String> headers = request.getHeaders(HttpHeaders.IF_NONE_MATCH);
		while (headers != null && headers.hasMoreElements()) {
			String header = headers.nextElement();
			if (header != null && matchesHeaderLine(header, currentEtag, currentOpaque)) {
				return true;
			}
		}
		return false;
	}

	private static boolean matchesHeaderLine(String header, String currentEtag, String currentOpaque) {
		int len = header.length();
		int i = 0;
		while (i < len) {
			while (i < len && (header.charAt(i) == ',' || Character.isWhitespace(header.charAt(i)))) {
				i++;
			}
			if (i >= len) {
				break;
			}
			int start = i;
			boolean inQuotes = false;
			while (i < len) {
				char ch = header.charAt(i);
				if (ch == '"' && (i == start || header.charAt(i - 1) != '\\')) {
					inQuotes = !inQuotes;
				} else if (ch == ',' && !inQuotes) {
					break;
				}
				i++;
			}
			String token = header.substring(start, i).trim();
			if ("*".equals(token) || currentEtag.equals(token) || currentOpaque.equals(stripWeakPrefix(token))) {
				return true;
			}
		}
		return false;
	}

	private static String stripWeakPrefix(String tag) {
		return tag.startsWith("W/") ? tag.substring(2) : tag;
	}

	private static HttpHeaders readOnlyJsonHeaders() {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		return HttpHeaders.readOnlyHttpHeaders(headers);
	}

	private static final class SeatMapTemplate {

		private static final byte[] STATUS_PREFIX_MARKER = "\"status\":".getBytes(StandardCharsets.UTF_8);
		private static final byte[] STATUS_FULL_MARKER = "\"status\":\"AVAILABLE\"".getBytes(StandardCharsets.UTF_8);
		private static final byte[] VALUE_AVAILABLE = "\"AVAILABLE\"".getBytes(StandardCharsets.UTF_8);
		private static final byte[] VALUE_HELD = "\"HELD\"".getBytes(StandardCharsets.UTF_8);
		private static final byte[] VALUE_SOLD = "\"SOLD\"".getBytes(StandardCharsets.UTF_8);
		private static final byte[] EMPTY_ARRAY = "[]".getBytes(StandardCharsets.UTF_8);

		private final List<PricedSeat> pricedSeats;
		private final UUID[] seatIds;
		private final byte[][] prefixes;
		private final byte[][] suffixes;
		private final int baseLength;
		private final ResponseEntity<byte[]> allAvailableResponse;

		private SeatMapTemplate(List<PricedSeat> pricedSeats, UUID[] seatIds, byte[][] prefixes, byte[][] suffixes,
			int baseLength, ResponseEntity<byte[]> allAvailableResponse) {
			this.pricedSeats = pricedSeats;
			this.seatIds = seatIds;
			this.prefixes = prefixes;
			this.suffixes = suffixes;
			this.baseLength = baseLength;
			this.allAvailableResponse = allAvailableResponse;
		}

		List<PricedSeat> pricedSeats() {
			return pricedSeats;
		}

		static SeatMapTemplate from(List<PricedSeat> pricedSeats, JsonMapper jsonMapper) {
			int count = pricedSeats.size();
			if (count == 0) {
				return new SeatMapTemplate(pricedSeats, new UUID[0], new byte[0][], new byte[0][], 0,
					new ResponseEntity<>(EMPTY_ARRAY, JSON_HEADERS, HttpStatus.OK));
			}
			UUID[] ids = new UUID[count];
			byte[][] prefixes = new byte[count][];
			byte[][] suffixes = new byte[count][];
			int staticLength = 1; // trailing ']'
			for (int i = 0; i < count; i++) {
				PricedSeat ps = pricedSeats.get(i);
				ids[i] = ps.seat().id();
				byte[] entryJson = jsonMapper.writeValueAsBytes(
					SeatMapResponse.from(ps.seat(), ps.price(), SeatStatus.AVAILABLE));
				int markerPos = lastIndexOf(entryJson, STATUS_FULL_MARKER);
				if (markerPos < 0) {
					throw new IllegalStateException("Unexpected SeatMapResponse JSON layout");
				}
				int valueStart = markerPos + STATUS_PREFIX_MARKER.length;
				int valueEnd = markerPos + STATUS_FULL_MARKER.length;
				byte[] prefix = new byte[1 + valueStart];
				prefix[0] = (byte) (i == 0 ? '[' : ',');
				System.arraycopy(entryJson, 0, prefix, 1, valueStart);
				byte[] suffix = Arrays.copyOfRange(entryJson, valueEnd, entryJson.length);
				prefixes[i] = prefix;
				suffixes[i] = suffix;
				staticLength += prefix.length + suffix.length;
			}
			byte[] allAvailable = new byte[staticLength + count * VALUE_AVAILABLE.length];
			int pos = 0;
			for (int i = 0; i < count; i++) {
				System.arraycopy(prefixes[i], 0, allAvailable, pos, prefixes[i].length);
				pos += prefixes[i].length;
				System.arraycopy(VALUE_AVAILABLE, 0, allAvailable, pos, VALUE_AVAILABLE.length);
				pos += VALUE_AVAILABLE.length;
				System.arraycopy(suffixes[i], 0, allAvailable, pos, suffixes[i].length);
				pos += suffixes[i].length;
			}
			allAvailable[pos] = ']';
			return new SeatMapTemplate(pricedSeats, ids, prefixes, suffixes, staticLength,
				new ResponseEntity<>(allAvailable, JSON_HEADERS, HttpStatus.OK));
		}

		ResponseEntity<byte[]> render(Map<UUID, SeatStatus> statuses) {
			int count = seatIds.length;
			if (count == 0 || statuses == null || statuses.isEmpty()) {
				return allAvailableResponse;
			}
			byte[] statusCodes = new byte[count];
			int totalLength = baseLength;
			for (int i = 0; i < count; i++) {
				SeatStatus status = statuses.get(seatIds[i]);
				if (status == SeatStatus.HELD) {
					statusCodes[i] = 1;
					totalLength += VALUE_HELD.length;
				} else if (status == SeatStatus.SOLD) {
					statusCodes[i] = 2;
					totalLength += VALUE_SOLD.length;
				} else {
					totalLength += VALUE_AVAILABLE.length;
				}
			}
			byte[] out = new byte[totalLength];
			int pos = 0;
			for (int i = 0; i < count; i++) {
				System.arraycopy(prefixes[i], 0, out, pos, prefixes[i].length);
				pos += prefixes[i].length;
				byte[] valueBytes = switch (statusCodes[i]) {
					case 1 -> VALUE_HELD;
					case 2 -> VALUE_SOLD;
					default -> VALUE_AVAILABLE;
				};
				System.arraycopy(valueBytes, 0, out, pos, valueBytes.length);
				pos += valueBytes.length;
				System.arraycopy(suffixes[i], 0, out, pos, suffixes[i].length);
				pos += suffixes[i].length;
			}
			out[pos] = ']';
			return new ResponseEntity<>(out, JSON_HEADERS, HttpStatus.OK);
		}

		private static int lastIndexOf(byte[] target, byte[] pattern) {
			outer:
			for (int i = target.length - pattern.length; i >= 0; i--) {
				for (int j = 0; j < pattern.length; j++) {
					if (target[i + j] != pattern[j]) {
						continue outer;
					}
				}
				return i;
			}
			return -1;
		}
	}
}
