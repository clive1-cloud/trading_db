package com.clive.trading.controller;

import com.clive.trading.dto.AssetView;
import com.clive.trading.dto.OrderRequest;
import com.clive.trading.modal.TradeOrder;
import com.clive.trading.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orders;

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public TradeOrder place(@AuthenticationPrincipal Jwt jwt, @RequestBody OrderRequest request) {
        return orders.place(Long.valueOf(jwt.getSubject()), request);
    }

    @GetMapping("/orders")
    public List<TradeOrder> history(@AuthenticationPrincipal Jwt jwt) {
        return orders.history(Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/assets")
    public List<AssetView> portfolio(@AuthenticationPrincipal Jwt jwt) {
        return orders.portfolio(Long.valueOf(jwt.getSubject()));
    }
}
