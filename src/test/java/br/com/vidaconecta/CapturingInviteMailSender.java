package br.com.vidaconecta;

import br.com.vidaconecta.identity.application.InviteMailSender;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Primary
class CapturingInviteMailSender implements InviteMailSender {

	private final AtomicReference<String> lastPasswordResetUrl = new AtomicReference<>();

	@Override
	public void sendDoctorInvite(String to, String doctorName, String inviteUrl) {
		// convites de médico não precisam ser capturados nestes testes
	}

	@Override
	public void sendPasswordReset(String to, String resetUrl) {
		lastPasswordResetUrl.set(resetUrl);
	}

	void clear() {
		lastPasswordResetUrl.set(null);
	}

	Optional<String> lastPasswordResetToken() {
		String url = lastPasswordResetUrl.get();
		if (url == null) {
			return Optional.empty();
		}
		int index = url.indexOf("token=");
		if (index < 0) {
			return Optional.empty();
		}
		return Optional.of(url.substring(index + "token=".length()));
	}
}
