package com.clive.trading.modal;

import com.clive.trading.domain.verificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Data;

@Data
@Embeddable
public class TwoFactorAuth {
    @Column(name = "two_factor_enabled", nullable = false)
    private boolean enabled = false;

    @Enumerated(EnumType.STRING)
    private verificationType sendTo;
}
