package com.clive.trading.repository;

import com.clive.trading.modal.Asset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssetRepository extends JpaRepository<Asset, Long> {
    List<Asset> findByUserIdOrderByIdAsc(Long userId);

    Optional<Asset> findByUserIdAndCoinId(Long userId, String coinId);
}
