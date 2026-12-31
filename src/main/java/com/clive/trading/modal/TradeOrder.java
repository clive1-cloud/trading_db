package com.clive.trading.modal;

import com.clive.trading.domain.OrderSide;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "trade_orders")
@Getter
@Setter
public class TradeOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderSide side;

    @Column(nullable = false)
    private String coinId;
    private String name;
    private String symbol;
    private String image;

    @Column(nullable = false, precision = 38, scale = 8)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 38, scale = 12)
    private BigDecimal price;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal total;

    // Average price paid, filled in for sales
    @Column(precision = 38, scale = 12)
    private BigDecimal buyPrice;

    // Filled in for sales
    @Column(precision = 19, scale = 2)
    private BigDecimal profit;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();
}
