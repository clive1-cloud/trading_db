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
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

// Live prices from CoinGecko. The free service allows only a few calls per minute, so answers are reused for a minute,
// and a coin that already came in one list is not asked for again.
@Service
public class CoinGeckoService implements CoinService {
    private static final Duration FRESH = Duration.ofMinutes(1);
    // An old price may be shown, but never traded on, after this long
    private static final Duration MAX_AGE = Duration.ofMinutes(5);

    private record Saved(Object value, Instant at) {
    }

    private final RestClient http;
    private final Map<String, Saved> saved = new ConcurrentHashMap<>();
    private final Map<String, Saved> savedCoins = new ConcurrentHashMap<>();
    // Two people asking for the same thing at once share one call
    private final Object[] locks = Stream.generate(Object::new).limit(64).toArray();

    public CoinGeckoService(@Value("${app.coingecko-url}") String url) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.http = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    @Override
    public List<Coin> list(int page, int perPage) {
        return markets("/coins/markets?vs_currency=usd&per_page={n}&page={p}", perPage, page);
    }

    @Override
    public List<Coin> byIds(List<String> ids) {
        List<String> missing = ids.stream().filter(id -> savedCoin(id, FRESH) == null).toList();
        if (!missing.isEmpty()) {
            try {
                markets("/coins/markets?vs_currency=usd&per_page=250&ids={ids}", String.join(",", missing));
            } catch (ApiException e) {
                if (missing.stream().anyMatch(id -> savedCoin(id, MAX_AGE) == null)) {
                    throw e;
                }
            }
        }
        return ids.stream().map(id -> savedCoin(id, MAX_AGE)).filter(Objects::nonNull).toList();
    }

    private List<Coin> markets(String path, Object... values) {
        Saved result = get(new ParameterizedTypeReference<List<Coin>>() {
        }, path, values);
        @SuppressWarnings("unchecked")
        List<Coin> coins = (List<Coin>) result.value();
        if (savedCoins.size() > 5000) {
            savedCoins.clear();
        }
        // Keep whichever price is newer
        coins.forEach(c -> savedCoins.merge(c.id(), new Saved(c, result.at()),
                (a, b) -> a.at().isAfter(b.at()) ? a : b));
        return coins;
    }

    private Coin savedCoin(String id, Duration maxAge) {
        Saved coin = savedCoins.get(id);
        return coin != null && coin.at().plus(maxAge).isAfter(Instant.now()) ? (Coin) coin.value() : null;
    }

    @Override
    public Map<String, Object> chart(String coinId, int days) {
        return map("/coins/{id}/market_chart?vs_currency=usd&days={days}", coinId, days);
    }

    @Override
    public Map<String, Object> search(String keyword) {
        return map("/search?query={q}", keyword);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(String path, Object... values) {
        return (Map<String, Object>) get(new ParameterizedTypeReference<Map<String, Object>>() {
        }, path, values).value();
    }

    private Saved get(ParameterizedTypeReference<?> type, String path, Object... values) {
        String key = path + List.of(values);
        synchronized (locks[Math.floorMod(key.hashCode(), locks.length)]) {
            Saved old = saved.get(key);
            Instant now = Instant.now();
            if (old != null && old.at().plus(FRESH).isAfter(now)) {
                return old;
            }
            try {
                Object value = http.get().uri(path, values).retrieve().body(type);
                if (value == null) {
                    throw new RestClientException("Empty answer");
                }
                if (saved.size() > 500) {
                    saved.clear();
                }
                Saved fresh = new Saved(value, now);
                saved.put(key, fresh);
                return fresh;
            } catch (HttpClientErrorException.NotFound e) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Coin not found");
            } catch (RestClientException e) {
                if (old != null && old.at().plus(MAX_AGE).isAfter(now)) {
                    return old;
                }
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Live prices are busy. Try again in a minute");
            }
        }
    }
}
