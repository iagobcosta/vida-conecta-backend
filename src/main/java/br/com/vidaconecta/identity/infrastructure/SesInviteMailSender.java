package br.com.vidaconecta.identity.infrastructure;

import br.com.vidaconecta.identity.application.InviteMailSender;
import br.com.vidaconecta.identity.application.MailProperties;
import br.com.vidaconecta.shared.infrastructure.MaskUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.Body;
import software.amazon.awssdk.services.ses.model.Content;
import software.amazon.awssdk.services.ses.model.Destination;
import software.amazon.awssdk.services.ses.model.Message;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;
import software.amazon.awssdk.services.ses.model.SendEmailResponse;
import software.amazon.awssdk.services.ses.model.SesException;

public class SesInviteMailSender implements InviteMailSender {

	private static final Logger log = LoggerFactory.getLogger(SesInviteMailSender.class);

	private final SesClient sesClient;
	private final MailProperties mailProperties;

	public SesInviteMailSender(SesClient sesClient, MailProperties mailProperties) {
		this.sesClient = sesClient;
		this.mailProperties = mailProperties;
	}

	@Override
	public void sendDoctorInvite(String to, String doctorName, String inviteUrl) {
		String subject = "Convite para a equipe Vida Conecta";
		String html = """
				<p>Olá, %s.</p>
				<p>Você foi convidado(a) para atuar como médico(a) na plataforma Vida Conecta.</p>
				<p>Para concluir o cadastro (CRM, especialidade e senha), acesse:</p>
				<p><a href="%s">%s</a></p>
				<p>Se você não esperava este convite, ignore esta mensagem.</p>
				""".formatted(doctorName, inviteUrl, inviteUrl);
		try {
			SendEmailResponse response = sesClient.sendEmail(SendEmailRequest.builder()
					.source(mailProperties.from())
					.destination(Destination.builder().toAddresses(to).build())
					.message(Message.builder()
							.subject(Content.builder().data(subject).charset("UTF-8").build())
							.body(Body.builder()
									.html(Content.builder().data(html).charset("UTF-8").build())
									.build())
							.build())
					.build());
			log.info("SES aceitou convite de médico para {} (messageId={})", MaskUtil.maskEmail(to), response.messageId());
		} catch (SesException exception) {
			log.error(
					"SES recusou convite de médico para {}: {}",
					MaskUtil.maskEmail(to),
					exception.awsErrorDetails() == null ? exception.getMessage() : exception.awsErrorDetails().errorMessage(),
					exception);
			throw exception;
		} catch (RuntimeException exception) {
			log.error("Falha ao enviar convite via SES para {}", MaskUtil.maskEmail(to), exception);
			throw exception;
		}
	}

	@Override
	public void sendPasswordReset(String to, String resetUrl) {
		String subject = "Redefinição de senha — Vida Conecta";
		String html = """
				<p>Recebemos um pedido para redefinir a senha da sua conta Vida Conecta.</p>
				<p>Se foi você, clique no botão abaixo. O link é único e expira em 5 minutos.</p>
				<p><a href="%s" style="display:inline-block;padding:12px 20px;background:#0f766e;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600;">Redefinir senha</a></p>
				<p>Ou copie e cole este endereço no navegador:</p>
				<p><a href="%s">%s</a></p>
				<p>Se você não pediu esta alteração, ignore esta mensagem.</p>
				""".formatted(resetUrl, resetUrl, resetUrl);
		try {
			SendEmailResponse response = sesClient.sendEmail(SendEmailRequest.builder()
					.source(mailProperties.from())
					.destination(Destination.builder().toAddresses(to).build())
					.message(Message.builder()
							.subject(Content.builder().data(subject).charset("UTF-8").build())
							.body(Body.builder()
									.html(Content.builder().data(html).charset("UTF-8").build())
									.build())
							.build())
					.build());
			log.info("SES aceitou e-mail de reset para {} (messageId={})", MaskUtil.maskEmail(to), response.messageId());
		} catch (SesException exception) {
			log.error(
					"SES recusou e-mail de reset para {}: {}",
					MaskUtil.maskEmail(to),
					exception.awsErrorDetails() == null ? exception.getMessage() : exception.awsErrorDetails().errorMessage(),
					exception);
			throw exception;
		} catch (RuntimeException exception) {
			log.error("Falha ao enviar reset de senha via SES para {}", MaskUtil.maskEmail(to), exception);
			throw exception;
		}
	}
}
