package vn.edu.uet.cinema.api;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.edu.uet.cinema.TestcontainersConfiguration;

/**
 * Verifies browser-defense HTTP security headers across public, authenticated, error, and Swagger UI responses (S6).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityHeadersApiTest {

	@Autowired MockMvc mvc;

	@Test
	void publicAndHealthResponsesIncludeAllSecurityHeaders() throws Exception {
		assertStrictSecurityHeaders(mvc.perform(get("/api/movies")).andExpect(status().isOk()));
		assertStrictSecurityHeaders(mvc.perform(get("/actuator/health")).andExpect(status().isOk()));
	}

	@Test
	void errorResponsesIncludeAllSecurityHeaders() throws Exception {
		// 401 Unauthorized
		assertStrictSecurityHeaders(mvc.perform(get("/api/bookings")).andExpect(status().isUnauthorized()));

		// 403 Forbidden (customer calling admin-only endpoint)
		String email = "s6-customer-" + UUID.randomUUID() + "@example.com";
		mvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"%s\",\"password\":\"password123\",\"fullName\":\"Customer\"}".formatted(email)))
			.andExpect(status().isCreated());
		String customerToken = JsonPath.read(mvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"%s\",\"password\":\"password123\"}".formatted(email)))
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString(), "$.accessToken");
		assertStrictSecurityHeaders(
			mvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isForbidden()));

		// 404 Not Found
		assertStrictSecurityHeaders(
			mvc.perform(get("/api/movies/" + UUID.randomUUID())).andExpect(status().isNotFound()));

		// /error direct dispatch
		assertStrictSecurityHeaders(
			mvc.perform(get("/error")).andExpect(status().isInternalServerError()));
	}

	@Test
	void swaggerUiWorksInDefaultProfileAndIncludesSecurityHeaders() throws Exception {
		assertCommonSecurityHeaders(mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection()))
			.andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
			.andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")));

		assertCommonSecurityHeaders(
			mvc.perform(get("/swagger-ui/index.html"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Swagger UI"))))
			.andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
			.andExpect(header().string("Content-Security-Policy", containsString("img-src 'self' data:")))
			.andExpect(header().string("Content-Security-Policy", containsString("style-src 'self' 'unsafe-inline'")))
			.andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")));

		assertStrictSecurityHeaders(mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()));
	}

	static ResultActions assertStrictSecurityHeaders(ResultActions result) throws Exception {
		return assertCommonSecurityHeaders(result)
			.andExpect(header().string("Content-Security-Policy", "default-src 'self'; frame-ancestors 'none'"));
	}

	static ResultActions assertCommonSecurityHeaders(ResultActions result) throws Exception {
		return result
			.andExpect(header().string("Strict-Transport-Security", containsString("max-age=31536000")))
			.andExpect(header().string("Strict-Transport-Security", containsString("includeSubDomains")))
			.andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
			.andExpect(header().string("Permissions-Policy", "camera=(), microphone=(), geolocation=()"))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andExpect(header().string("X-Frame-Options", "DENY"))
			.andExpect(header().string("Cross-Origin-Embedder-Policy", "require-corp"))
			.andExpect(header().string("Cross-Origin-Opener-Policy", "same-origin"))
			.andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"));
	}
}
