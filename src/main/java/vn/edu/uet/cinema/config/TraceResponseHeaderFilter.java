package vn.edu.uet.cinema.config;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Exposes the active Micrometer trace and span identifiers on every HTTP response header and emits a concise
 * structured access log line containing the trace correlation context from MDC (O1).
 */
public class TraceResponseHeaderFilter extends OncePerRequestFilter {

	public static final String TRACE_ID_HEADER = "X-Trace-Id";
	public static final String SPAN_ID_HEADER = "X-Span-Id";

	private static final Logger log = LoggerFactory.getLogger(TraceResponseHeaderFilter.class);

	private final Tracer tracer;

	public TraceResponseHeaderFilter(Tracer tracer) {
		this.tracer = tracer;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
		throws ServletException, IOException {
		boolean logEnabled = log.isInfoEnabled() || log.isDebugEnabled();
		String traceId = null;
		String spanId = null;
		if (tracer != null) {
			Span current = tracer.currentSpan();
			if (current != null) {
				TraceContext context = current.context();
				if (context != null) {
					String candidateTraceId = context.traceId();
					String candidateSpanId = context.spanId();
					if (isPresent(candidateTraceId) && isPresent(candidateSpanId)) {
						traceId = candidateTraceId;
						spanId = candidateSpanId;
					}
				}
			}
		}
		if (traceId == null) {
			String mdcTraceId = MDC.get("traceId");
			if (isPresent(mdcTraceId)) {
				String mdcSpanId = MDC.get("spanId");
				if (isPresent(mdcSpanId)) {
					traceId = mdcTraceId;
					spanId = mdcSpanId;
				}
			}
		}
		if (traceId == null && !logEnabled) {
			filterChain.doFilter(request, response);
			return;
		}
		long startNanos = logEnabled ? System.nanoTime() : 0L;
		if (traceId != null) {
			response.setHeader(TRACE_ID_HEADER, traceId);
			response.setHeader(SPAN_ID_HEADER, spanId);
		}
		try {
			filterChain.doFilter(request, response);
		} finally {
			if (traceId != null && !response.isCommitted()) {
				if (response.getHeader(TRACE_ID_HEADER) == null) {
					response.setHeader(TRACE_ID_HEADER, traceId);
				}
				if (response.getHeader(SPAN_ID_HEADER) == null) {
					response.setHeader(SPAN_ID_HEADER, spanId);
				}
			}
			if (logEnabled) {
				logRequest(request, response, System.nanoTime() - startNanos);
			}
		}
	}

	private void logRequest(HttpServletRequest request, HttpServletResponse response, long durationNanos) {
		String path = request.getRequestURI();
		double durationMs = durationNanos / 1_000_000.0;
		if (path.startsWith("/actuator/health")) {
			if (log.isDebugEnabled()) {
				log.debug("HTTP {} {} -> {} ({} ms)", request.getMethod(), path, response.getStatus(),
					String.format(Locale.ROOT, "%.2f", durationMs));
			}
			return;
		}
		if (log.isInfoEnabled()) {
			log.atInfo()
				.addKeyValue("http.method", request.getMethod())
				.addKeyValue("http.path", path)
				.addKeyValue("http.status", response.getStatus())
				.addKeyValue("duration_ms", Math.round(durationMs * 100.0) / 100.0)
				.log("HTTP request completed");
		}
	}

	private static boolean isPresent(String value) {
		if (value == null || value.isEmpty()) {
			return false;
		}
		return value.charAt(0) > ' ' || !value.isBlank();
	}
}
