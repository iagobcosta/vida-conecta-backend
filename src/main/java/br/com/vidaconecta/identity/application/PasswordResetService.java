package br.com.vidaconecta.identity.application;

import br.com.vidaconecta.identity.domain.PasswordResetToken;
import br.com.vidaconecta.identity.domain.User;
import br.com.vidaconecta.identity.infrastructure.PasswordResetTokenRepository;
import br.com.vidaconecta.identity.infrastructure.UserRepository;
import br.com.vidaconecta.identity.web.ForgotPasswordRequest;
import br.com.vidaconecta.identity.web.MessageResponse;
import br.com.vidaconecta.identity.web.ResetPasswordRequest;
import br.com.vidaconecta.shared.api.BusinessException;
import br.com.vidaconecta.shared.infrastructure.MaskUtil;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {

	static final Duration TOKEN_TTL = Duration.ofMinutes(5);
	static final String REQUEST_MESSAGE =
			"Se o e-mail estiver cadastrado, enviaremos um link para redefinir a senha. O link expira em 5 minutos.";
	static final String RESET_MESSAGE = "Senha atualizada. Entre com a nova senha.";
	private static final String INVALID_LINK_MESSAGE = "Este link é inválido ou expirou. Solicite um novo.";

	private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

	private final UserRepository userRepository;
	private final PasswordResetTokenRepository tokenRepository;
	private final PasswordEncoder passwordEncoder;
	private final InviteMailSender mailSender;
	private final MailProperties mailProperties;

	public PasswordResetService(
			UserRepository userRepository,
			PasswordResetTokenRepository tokenRepository,
			PasswordEncoder passwordEncoder,
			InviteMailSender mailSender,
			MailProperties mailProperties) {
		this.userRepository = userRepository;
		this.tokenRepository = tokenRepository;
		this.passwordEncoder = passwordEncoder;
		this.mailSender = mailSender;
		this.mailProperties = mailProperties;
	}

	@Transactional
	public MessageResponse requestReset(ForgotPasswordRequest request) {
		String email = request.email().trim().toLowerCase(Locale.ROOT);
		String maskedEmail = MaskUtil.maskEmail(email);
		log.info("Pedido de reset de senha recebido para {}", maskedEmail);
		userRepository.findByEmailIgnoreCase(email).ifPresentOrElse(
				user -> {
					if (!user.isEnabled()) {
						log.info("Reset de senha ignorado: conta desativada para {}", maskedEmail);
						return;
					}
					issueTokenAndNotify(user, maskedEmail);
				},
				() -> log.info("Reset de senha ignorado: nenhuma conta para {}", maskedEmail));
		return new MessageResponse(REQUEST_MESSAGE);
	}

	@Transactional
	public MessageResponse resetPassword(ResetPasswordRequest request) {
		PasswordResetToken resetToken = tokenRepository.findByTokenHash(PasswordResetTokenHasher.hash(request.token().trim()))
				.filter(token -> token.isUsable(Instant.now()))
				.filter(token -> token.getUser().isEnabled())
				.orElseThrow(() -> new BusinessException(INVALID_LINK_MESSAGE));
		User user = resetToken.getUser();
		user.changePassword(passwordEncoder.encode(request.password()));
		resetToken.markUsed();
		tokenRepository.revokeUnusedByUserId(user.getId(), Instant.now());
		log.info("Senha redefinida com sucesso para {}", MaskUtil.maskEmail(user.getEmail()));
		return new MessageResponse(RESET_MESSAGE);
	}

	private void issueTokenAndNotify(User user, String maskedEmail) {
		Instant now = Instant.now();
		UUID userId = user.getId();
		tokenRepository.revokeUnusedByUserId(userId, now);
		String rawToken = UUID.randomUUID().toString();
		PasswordResetToken token = PasswordResetToken.create(
				userRepository.getReferenceById(userId),
				PasswordResetTokenHasher.hash(rawToken),
				now.plus(TOKEN_TTL));
		tokenRepository.save(token);
		String frontendBase = mailProperties.frontendBaseUrl().replaceAll("/$", "");
		log.info(
				"Token de reset gerado para {} (expira em {} min). Remetente={}, front={}, sender={}",
				maskedEmail,
				TOKEN_TTL.toMinutes(),
				mailProperties.from(),
				frontendBase,
				mailSender.getClass().getSimpleName());
		try {
			mailSender.sendPasswordReset(user.getEmail(), resetUrl(rawToken));
			log.info("Envio de e-mail de reset disparado para {}", maskedEmail);
		} catch (RuntimeException exception) {
			log.error("Falha ao enviar e-mail de reset para {}", maskedEmail, exception);
		}
	}

	private String resetUrl(String rawToken) {
		String base = mailProperties.frontendBaseUrl().replaceAll("/$", "");
		return base + "/redefinir-senha?token=" + rawToken;
	}
}
