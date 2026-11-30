package br.com.vidaconecta.identity.web;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import br.com.vidaconecta.identity.api.CurrentUser;
import br.com.vidaconecta.identity.application.AdminStaffService;
import br.com.vidaconecta.identity.application.AuthService;
import br.com.vidaconecta.identity.application.PasswordResetService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AdminStaffService adminStaffService;
    private final PasswordResetService passwordResetService;

    public AuthController(
            AuthService authService,
            AdminStaffService adminStaffService,
            PasswordResetService passwordResetService) {
        this.authService = authService;
        this.adminStaffService = adminStaffService;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/register/admin")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminRegisterResponse registerAdmin(@Valid @RequestBody RegisterAdminRequest request) {
        return adminStaffService.registerAdmin(request);
    }

    @PostMapping("/register/doctor")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse registerDoctor(@Valid @RequestBody CompleteDoctorRequest request) {
        return adminStaffService.completeDoctor(request);
    }

    @GetMapping("/invites/{token}")
    public DoctorInvitePreviewResponse previewInvite(@PathVariable UUID token) {
        return adminStaffService.previewInvite(token);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/forgot-password")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return passwordResetService.requestReset(request);
    }

    @PostMapping("/reset-password")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return passwordResetService.resetPassword(request);
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal CurrentUser currentUser) {
        return authService.me(currentUser);
    }

    @PatchMapping("/me")
    public MeResponse updateProfile(@AuthenticationPrincipal CurrentUser currentUser, @Valid @RequestBody UpdateProfileRequest request) {
        return authService.updateProfile(currentUser, request);
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@AuthenticationPrincipal CurrentUser currentUser) {
        authService.deleteAccount(currentUser);
    }
}
