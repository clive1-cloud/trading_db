package com.clive.trading.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

// Names match what the React app reads
public record Coin(
        String id,
        String name,
        String symbol,
        String image,
        @JsonProperty("current_price") BigDecimal currentPrice,
        @JsonProperty("market_cap") BigDecimal marketCap,
        @JsonProperty("total_volume") BigDecimal totalVolume,
        @JsonProperty("high_24h") BigDecimal high24h,
        @JsonProperty("low_24h") BigDecimal low24h,
        @JsonProperty("price_change_24h") BigDecimal priceChange24h,
        @JsonProperty("price_change_percentage_24h") BigDecimal priceChangePercentage24h) {
}
