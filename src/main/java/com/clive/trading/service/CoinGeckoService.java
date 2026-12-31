package com.clive.trading.service;

import com.clive.trading.config.ApiException;
import com.clive.trading.dto.Coin;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Live prices from CoinGecko. The free service allows few calls per minute, so answers are reused for a minute.
@Service
public class CoinGeckoService implements CoinService {
    private static final Duration FRESH = Duration.ofMinutes(1);
    // An old price may be shown, but never traded on, after this long
    private static final Duration MAX_AGE = Duration.ofMinutes(5);

    private record Saved(Object value, Instant at) {
    }

    private final RestClient http;
    private final Map<String, Saved> saved = new ConcurrentHashMap<>();

    public CoinGeckoService(@Value("${app.coingecko-url}") String url) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.http = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    @Override
    public List<Coin> list(int page, int perPage) {
        return get(new ParameterizedTypeReference<>() {
        }, "/coins/markets?vs_currency=usd&per_page={n}&page={p}", perPage, page);
    }

    @Override
    public List<Coin> byIds(List<String> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return get(new ParameterizedTypeReference<>() {
        }, "/coins/markets?vs_currency=usd&per_page=250&ids={ids}", String.join(",", ids));
    }

    @Override
    public Map<String, Object> details(String coinId) {
        return get(new ParameterizedTypeReference<>() {
        }, "/coins/{id}?localization=false&tickers=false&community_data=false&developer_data=false", coinId);
    }

    @Override
    public Map<String, Object> chart(String coinId, int days) {
        return get(new ParameterizedTypeReference<>() {
        }, "/coins/{id}/market_chart?vs_currency=usd&days={days}", coinId, days);
    }

    @Override
    public Map<String, Object> search(String keyword) {
        return get(new ParameterizedTypeReference<>() {
        }, "/search?query={q}", keyword);
    }

    @SuppressWarnings("unchecked")
    private <T> T get(ParameterizedTypeReference<T> type, String path, Object... values) {
        String key = path + List.of(values);
        Saved old = saved.get(key);
        Instant now = Instant.now();
        if (old != null && old.at().plus(FRESH).isAfter(now)) {
            return (T) old.value();
        }
        try {
            T value = http.get().uri(path, values).retrieve().body(type);
            if (value == null) {
                throw new RestClientException("Empty answer");
            }
            if (saved.size() > 500) {
                saved.clear();
            }
            saved.put(key, new Saved(value, now));
            return value;
        } catch (HttpClientErrorException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Coin not found");
        } catch (RestClientException e) {
            if (old != null && old.at().plus(MAX_AGE).isAfter(now)) {
                return (T) old.value();
            }
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Live prices are busy. Try again in a minute");
        }
    }
}
