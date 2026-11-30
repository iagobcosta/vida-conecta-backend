package br.com.vidaconecta;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class PasswordResetTests extends AbstractIntegrationTest {

	private static final String REQUEST_MESSAGE =
			"Se o e-mail estiver cadastrado, enviaremos um link para redefinir a senha. O link expira em 5 minutos.";

	@Autowired
	private CapturingInviteMailSender mailSender;

	@BeforeEach
	void clearMail() {
		mailSender.clear();
	}

	@Test
	void shouldReturnSameSuccessForUnknownAndKnownEmail() throws Exception {
		String suffix = uniqueSuffix();
		String known = "reset.known." + suffix + "@vidaconecta.test";
		registerPatient(known, cpf(suffix, "71"));

		mockMvc.perform(post("/api/v1/auth/forgot-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "email": "nao.existe.%s@vidaconecta.test" }
								""".formatted(suffix)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value(REQUEST_MESSAGE));

		mockMvc.perform(post("/api/v1/auth/forgot-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "email": "%s" }
								""".formatted(known)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value(REQUEST_MESSAGE));
	}

	@Test
	void shouldNotSendEmailWhenAddressIsUnknown() throws Exception {
		mockMvc.perform(post("/api/v1/auth/forgot-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "email": "ausente.%s@vidaconecta.test" }
								""".formatted(uniqueSuffix())))
				.andExpect(status().isOk());

		assertTrue(mailSender.lastPasswordResetToken().isEmpty());
	}

	@Test
	void shouldResetPasswordWithSingleUseToken() throws Exception {
		String suffix = uniqueSuffix();
		String email = "reset.ok." + suffix + "@vidaconecta.test";
		registerPatient(email, cpf(suffix, "72"));

		mockMvc.perform(post("/api/v1/auth/forgot-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "email": "%s" }
								""".formatted(email)))
				.andExpect(status().isOk());

		String token = mailSender.lastPasswordResetToken().orElseThrow();

		mockMvc.perform(post("/api/v1/auth/reset-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "token": "%s",
								  "password": "novaSenha9"
								}
								""".formatted(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value("Senha atualizada. Entre com a nova senha."));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "%s",
								  "password": "password123"
								}
								""".formatted(email)))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "%s",
								  "password": "novaSenha9"
								}
								""".formatted(email)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.token").exists());

		mockMvc.perform(post("/api/v1/auth/reset-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "token": "%s",
								  "password": "outraSenha9"
								}
								""".formatted(token)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void shouldInvalidatePreviousTokenWhenRequestingAgain() throws Exception {
		String suffix = uniqueSuffix();
		String email = "reset.rotate." + suffix + "@vidaconecta.test";
		registerPatient(email, cpf(suffix, "73"));

		mockMvc.perform(post("/api/v1/auth/forgot-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "email": "%s" }
								""".formatted(email)))
				.andExpect(status().isOk());
		String firstToken = mailSender.lastPasswordResetToken().orElseThrow();

		mockMvc.perform(post("/api/v1/auth/forgot-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "email": "%s" }
								""".formatted(email)))
				.andExpect(status().isOk());
		String secondToken = mailSender.lastPasswordResetToken().orElseThrow();

		assertNotEquals(firstToken, secondToken);

		mockMvc.perform(post("/api/v1/auth/reset-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "token": "%s",
								  "password": "novaSenha9"
								}
								""".formatted(firstToken)))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/v1/auth/reset-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "token": "%s",
								  "password": "novaSenha9"
								}
								""".formatted(secondToken)))
				.andExpect(status().isOk());
	}

	@Test
	void shouldRejectExpiredAndUnknownTokens() throws Exception {
		String suffix = uniqueSuffix();
		String email = "reset.exp." + suffix + "@vidaconecta.test";
		String patientToken = registerPatient(email, cpf(suffix, "74"));
		UUID userId = currentUserId(patientToken);
		UUID rawToken = UUID.randomUUID();

		jdbcTemplate.update("""
						insert into password_reset_tokens (id, user_id, token_hash, expires_at, created_at)
						values (?, ?, ?, ?, ?)
						""",
				UUID.randomUUID(),
				userId,
				sha256(rawToken.toString()),
				Timestamp.from(Instant.now().minus(1, ChronoUnit.MINUTES)),
				Timestamp.from(Instant.now().minus(6, ChronoUnit.MINUTES)));

		mockMvc.perform(post("/api/v1/auth/reset-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "token": "%s",
								  "password": "novaSenha9"
								}
								""".formatted(rawToken)))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/v1/auth/reset-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "token": "%s",
								  "password": "novaSenha9"
								}
								""".formatted(UUID.randomUUID())))
				.andExpect(status().isBadRequest());
	}

	private static String sha256(String value) throws Exception {
		return HexFormat.of().formatHex(
				MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
	}
}
