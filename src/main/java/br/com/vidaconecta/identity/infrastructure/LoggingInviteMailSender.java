package br.com.vidaconecta.identity.infrastructure;

import br.com.vidaconecta.identity.application.InviteMailSender;
import br.com.vidaconecta.shared.infrastructure.MaskUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LoggingInviteMailSender implements InviteMailSender {

	private static final Logger log = LoggerFactory.getLogger(LoggingInviteMailSender.class);

	@Override
	public void sendDoctorInvite(String to, String doctorName, String inviteUrl) {
		log.warn(
				"SES desabilitado (vida-conecta.mail.ses-enabled=false). Convite de médico NÃO foi enviado para {}.",
				MaskUtil.maskEmail(to));
	}

	@Override
	public void sendPasswordReset(String to, String resetUrl) {
		log.warn(
				"SES desabilitado (vida-conecta.mail.ses-enabled=false). E-mail de reset NÃO foi enviado para {}.",
				MaskUtil.maskEmail(to));
	}
}
