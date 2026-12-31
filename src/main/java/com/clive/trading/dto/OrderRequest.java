package com.clive.trading.dto;

import com.clive.trading.domain.OrderSide;

import java.math.BigDecimal;

// BUY uses amount (dollars to spend). SELL uses quantity (coins to sell).
public record OrderRequest(String coinId, OrderSide side, BigDecimal amount, BigDecimal quantity) {
}
