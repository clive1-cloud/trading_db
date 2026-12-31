package com.clive.trading.service;

import com.clive.trading.config.ApiException;
import com.clive.trading.dto.AuthResponse;
import com.clive.trading.dto.SigninRequest;
import com.clive.trading.dto.SignupRequest;
import com.clive.trading.modal.User;
import com.clive.trading.modal.Wallet;
import com.clive.trading.repository.UserRepository;
import com.clive.trading.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final WalletRepository wallets;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        String email = cleanEmail(request.email());
        String fullName = request.fullName() == null ? "" : request.fullName().trim();
        String password = request.password() == null ? "" : request.password();

        if (fullName.isEmpty() || fullName.length() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter your name");
        }
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || email.length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid email");
        }
        // BCrypt accepts at most 72 bytes
        if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must have 8 to 72 characters");
        }
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "This email already has an account");
        }

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        users.save(user);

        Wallet wallet = new Wallet();
        wallet.setUser(user);
        wallets.save(wallet);

        return new AuthResponse(createToken(user), "Account created");
    }

    public AuthResponse signin(SigninRequest request) {
        String password = request.password() == null ? "" : request.password();
        User user = users.findByEmail(cleanEmail(request.email()))
                .filter(u -> passwordEncoder.matches(password, u.getPassword()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Wrong email or password"));
        return new AuthResponse(createToken(user), "Signed in");
    }

    private String createToken(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofHours(24)))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private String cleanEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
