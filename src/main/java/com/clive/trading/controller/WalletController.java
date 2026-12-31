package com.clive.trading.controller;

import com.clive.trading.dto.AmountRequest;
import com.clive.trading.modal.Wallet;
import com.clive.trading.modal.WalletTransaction;
import com.clive.trading.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {
    private final WalletService wallets;

    @GetMapping
    public Wallet wallet(@AuthenticationPrincipal Jwt jwt) {
        return wallets.get(Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/transactions")
    public List<WalletTransaction> history(@AuthenticationPrincipal Jwt jwt) {
        return wallets.history(Long.valueOf(jwt.getSubject()));
    }

    @PostMapping("/deposit")
    public Wallet deposit(@AuthenticationPrincipal Jwt jwt, @RequestBody AmountRequest request) {
        return wallets.deposit(Long.valueOf(jwt.getSubject()), request.amount());
    }
}
