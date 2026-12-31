package com.clive.trading.controller;

import com.clive.trading.config.ApiException;
import com.clive.trading.dto.Coin;
import com.clive.trading.service.CoinService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/coins")
@RequiredArgsConstructor
public class CoinController {
    private final CoinService coins;

    @GetMapping
    public List<Coin> list(@RequestParam(defaultValue = "1") int page) {
        return coins.list(Math.min(Math.max(page, 1), 100), 10);
    }

    @GetMapping("/top50")
    public List<Coin> top50() {
        return coins.list(1, 50);
    }

    @GetMapping("/search")
    public Map<String, Object> search(@RequestParam String q) {
        return coins.search(q);
    }

    @GetMapping({"/{coinId}", "/details/{coinId}"})
    public Coin details(@PathVariable String coinId) {
        return coins.byIds(List.of(coinId)).stream().findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Coin not found"));
    }

    @GetMapping("/{coinId}/chart")
    public Map<String, Object> chart(@PathVariable String coinId, @RequestParam(defaultValue = "7") int days) {
        return coins.chart(coinId, Math.min(Math.max(days, 1), 365));
    }
}
