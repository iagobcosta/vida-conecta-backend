package br.com.vidaconecta.identity.web;

import br.com.vidaconecta.identity.application.InviteMailSender;
import br.com.vidaconecta.identity.application.MailProperties;
import br.com.vidaconecta.identity.infrastructure.LoggingInviteMailSender;
import br.com.vidaconecta.identity.infrastructure.SesInviteMailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ses.SesClient;

@Configuration
public class MailConfig {

	private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

	@Bean
	@ConditionalOnProperty(prefix = "vida-conecta.mail", name = "ses-enabled", havingValue = "true")
	SesClient sesClient(MailProperties properties) {
		return SesClient.builder().region(Region.of(properties.awsRegion())).build();
	}

	@Bean
	@ConditionalOnProperty(prefix = "vida-conecta.mail", name = "ses-enabled", havingValue = "true")
	InviteMailSender sesInviteMailSender(SesClient sesClient, MailProperties properties) {
		log.info(
				"E-mail transacional via SES (região={}, remetente={})",
				properties.awsRegion(),
				properties.from());
		return new SesInviteMailSender(sesClient, properties);
	}

	@Bean
	@ConditionalOnMissingBean(InviteMailSender.class)
	InviteMailSender loggingInviteMailSender() {
		log.warn("E-mail transacional DESLIGADO (vida-conecta.mail.ses-enabled=false). Convites e reset não saem por e-mail.");
		return new LoggingInviteMailSender();
	}
}
