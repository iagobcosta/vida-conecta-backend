package br.com.vidaconecta.identity.application;

public interface InviteMailSender {

	void sendDoctorInvite(String to, String doctorName, String inviteUrl);

	void sendPasswordReset(String to, String resetUrl);
}
