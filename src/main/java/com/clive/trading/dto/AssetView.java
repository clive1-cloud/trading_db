package com.clive.trading.dto;

import java.math.BigDecimal;

// currentPrice, value and profit are null when live prices cannot be reached
public record AssetView(String coinId, String name, String symbol, String image, BigDecimal quantity,
                        BigDecimal buyPrice, BigDecimal currentPrice, BigDecimal value, BigDecimal profit) {
}
