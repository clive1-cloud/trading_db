package com.clive.trading.repository;

import com.clive.trading.modal.TradeOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TradeOrderRepository extends JpaRepository<TradeOrder, Long> {
    List<TradeOrder> findTop100ByUserIdOrderByIdDesc(Long userId);
}
