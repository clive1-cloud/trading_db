package com.clive.trading.repository;

import com.clive.trading.modal.WalletTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {
    List<WalletTransaction> findTop50ByWalletUserIdOrderByIdDesc(Long userId);
}
