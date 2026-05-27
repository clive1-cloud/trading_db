package com.clive.trading.modal;

import lombok.Data;
@Data
public class TwoFactorAuth {
    private boolean isEnabled = false;
    private verificationType sendTo;
}
