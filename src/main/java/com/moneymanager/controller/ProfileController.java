package com.moneymanager.controller;

import com.moneymanager.dto.AuthDTO;
import com.moneymanager.dto.ProfileDTO;
import com.moneymanager.service.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @Value("${money.manager.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    @PostMapping("/register")
    public ResponseEntity<ProfileDTO> registerProfile(@RequestBody ProfileDTO profileDTO) {
        ProfileDTO registeredProfile = profileService.registerProfile(profileDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(registeredProfile);
    }

    @GetMapping(value = "/activate", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> activateProfile(@RequestParam String token) {
        boolean isActivated = profileService.activateProfile(token);

        if (isActivated) {
            String successHtml = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8" />
                    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                    <title>Account Activated - Money Manager</title>
                    <style>
                        * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Segoe UI', system-ui, sans-serif; }
                        body { min-height: 100vh; display: flex; align-items: center; justify-content: center; background: linear-gradient(135deg, #f5f3ff 0%, #ede9fe 100%); padding: 20px; }
                        .card { background: #ffffff; max-width: 440px; width: 100%; padding: 40px 32px; border-radius: 16px; box-shadow: 0 20px 40px rgba(109, 40, 217, 0.12); text-align: center; }
                        .icon { width: 68px; height: 68px; margin: 0 auto 20px; border-radius: 50%; background: #ecfdf5; color: #059669; display: flex; align-items: center; justify-content: center; font-size: 34px; font-weight: bold; }
                        h1 { font-size: 24px; color: #0f172a; margin-bottom: 10px; }
                        p { font-size: 15px; color: #475569; line-height: 1.6; margin-bottom: 28px; }
                        .btn { display: inline-block; width: 100%; padding: 13px 20px; background: #7e22ce; color: #ffffff; text-decoration: none; font-weight: 600; font-size: 15px; border-radius: 10px; transition: background 0.2s; }
                        .btn:hover { background: #6b21a8; }
                        .brand { margin-top: 24px; font-size: 12px; color: #94a3b8; }
                    </style>
                </head>
                <body>
                    <div class="card">
                        <div class="icon">✓</div>
                        <h1>Account Activated!</h1>
                        <p>Your Money Manager profile has been verified successfully. You can now sign in and start tracking your finances.</p>
                        <a href="__FRONTEND_URL__/login" class="btn">Go to Login</a>
                        <div class="brand">Money Manager</div>
                    </div>
                </body>
                </html>
                """.replace("__FRONTEND_URL__", frontendUrl);

            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_HTML)
                    .body(successHtml);
        } else {
            String errorHtml = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8" />
                    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                    <title>Activation Failed - Money Manager</title>
                    <style>
                        * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Segoe UI', system-ui, sans-serif; }
                        body { min-height: 100vh; display: flex; align-items: center; justify-content: center; background: linear-gradient(135deg, #fef2f2 0%, #fee2e2 100%); padding: 20px; }
                        .card { background: #ffffff; max-width: 440px; width: 100%; padding: 40px 32px; border-radius: 16px; box-shadow: 0 20px 40px rgba(185, 28, 28, 0.1); text-align: center; }
                        .icon { width: 68px; height: 68px; margin: 0 auto 20px; border-radius: 50%; background: #fef2f2; color: #dc2626; display: flex; align-items: center; justify-content: center; font-size: 32px; font-weight: bold; }
                        h1 { font-size: 24px; color: #0f172a; margin-bottom: 10px; }
                        p { font-size: 15px; color: #475569; line-height: 1.6; margin-bottom: 28px; }
                        .btn { display: inline-block; width: 100%; padding: 13px 20px; background: #7e22ce; color: #ffffff; text-decoration: none; font-weight: 600; font-size: 15px; border-radius: 10px; transition: background 0.2s; }
                        .btn:hover { background: #6b21a8; }
                        .brand { margin-top: 24px; font-size: 12px; color: #94a3b8; }
                    </style>
                </head>
                <body>
                    <div class="card">
                        <div class="icon">✕</div>
                        <h1>Activation Link Invalid</h1>
                        <p>This activation token was not found or has already been used. Try logging in or creating a new account.</p>
                        <a href="__FRONTEND_URL__/login" class="btn">Back to Login</a>
                        <div class="brand">Money Manager</div>
                    </div>
                </body>
                </html>
                """.replace("__FRONTEND_URL__", frontendUrl);

            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.TEXT_HTML)
                    .body(errorHtml);
        }
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody AuthDTO authDTO)  {
        try {
            if (!profileService.isAccountActive(authDTO.getEmail())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                        Map.of("message", "Account is not active. Please activate your account first.")
                );
            }
            Map<String, Object> response = profileService.authenticateAndGenerateToken(authDTO);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    Map.of("message", e.getMessage())
            );
        }
    }

    @GetMapping("/profile")
    public ResponseEntity<ProfileDTO> getPublicProfile() {
        ProfileDTO profileDTO = profileService.getPublicProfile(null);
        return ResponseEntity.ok(profileDTO);
    }
}