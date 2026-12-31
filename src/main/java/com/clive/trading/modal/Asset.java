package com.clive.trading.modal;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

// One coin that a user owns
@Entity
@Table(name = "assets", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "coinId"}))
@Getter
@Setter
public class Asset {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false)
    private String coinId;
    private String name;
    private String symbol;
    private String image;

    @Column(nullable = false, precision = 38, scale = 8)
    private BigDecimal quantity = BigDecimal.ZERO;

    // Average price paid per coin
    @Column(nullable = false, precision = 38, scale = 12)
    private BigDecimal buyPrice = BigDecimal.ZERO;
}
