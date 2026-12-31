package com.clive.trading.service;

import com.clive.trading.config.ApiException;
import com.clive.trading.domain.TransactionType;
import com.clive.trading.modal.Wallet;
import com.clive.trading.modal.WalletTransaction;
import com.clive.trading.repository.WalletRepository;
import com.clive.trading.repository.WalletTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WalletService {
    private static final BigDecimal MAX_DEPOSIT = new BigDecimal("100000");

    private final WalletRepository wallets;
    private final WalletTransactionRepository transactions;

    public Wallet get(Long userId) {
        return wallets.findByUserId(userId).orElseThrow(WalletService::missing);
    }

    public List<WalletTransaction> history(Long userId) {
        return transactions.findTop50ByWalletUserIdOrderByIdDesc(userId);
    }

    // Practice money only: no card or bank is charged
    @Transactional
    public Wallet deposit(Long userId, BigDecimal amount) {
        BigDecimal clean = money(amount);
        if (clean.compareTo(MAX_DEPOSIT) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can add up to $100,000 at a time");
        }
        return change(userId, clean, TransactionType.DEPOSIT, "Practice money added");
    }

    // Call only from inside a transaction: the wallet stays locked until it ends
    @Transactional
    public Wallet change(Long userId, BigDecimal amount, TransactionType type, String note) {
        Wallet wallet = lock(userId);
        BigDecimal balance = wallet.getBalance().add(amount);
        if (balance.signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Not enough money in your wallet");
        }
        wallet.setBalance(balance);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setWallet(wallet);
        transaction.setAmount(amount);
        transaction.setType(type);
        transaction.setNote(note);
        transactions.save(transaction);
        return wallet;
    }

    @Transactional
    public Wallet lock(Long userId) {
        return wallets.findByUserIdForUpdate(userId).orElseThrow(WalletService::missing);
    }

    static BigDecimal money(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter an amount above zero");
        }
        if (amount.precision() - amount.scale() > 12) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That amount is too large");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Use at most 2 decimal places");
        }
        return amount.setScale(2);
    }

    private static ApiException missing() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in again");
    }
}
