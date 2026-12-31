package com.clive.trading.service;

import com.clive.trading.dto.Coin;

import java.util.List;
import java.util.Map;

public interface CoinService {
    List<Coin> list(int page, int perPage);

    List<Coin> byIds(List<String> ids);

    Map<String, Object> details(String coinId);

    Map<String, Object> chart(String coinId, int days);

    Map<String, Object> search(String keyword);
}
