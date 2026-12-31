package com.clive.trading;

import com.clive.trading.dto.Coin;
import com.clive.trading.service.CoinService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TradingApplicationTests {
    static volatile BigDecimal price;

    @TestConfiguration
    static class FakePrices {
        @Bean
        @Primary
        CoinService fakeCoins() {
            return new CoinService() {
                Coin bitcoin() {
                    return new Coin("bitcoin", "Bitcoin", "btc", "x.png", price, null, null, null, null, null, null);
                }

                public List<Coin> list(int page, int perPage) {
                    return List.of(bitcoin());
                }

                public List<Coin> byIds(List<String> ids) {
                    return ids.contains("bitcoin") ? List.of(bitcoin()) : List.of();
                }

                public Map<String, Object> details(String id) {
                    return Map.of("id", id);
                }

                public Map<String, Object> chart(String id, int days) {
                    return Map.of("prices", List.of());
                }

                public Map<String, Object> search(String q) {
                    return Map.of("coins", List.of());
                }
            };
        }
    }

    @Value("${local.server.port}")
    int port;
    final HttpClient http = HttpClient.newHttpClient();
    String email;
    String token;

    HttpRequest request(String method, String path, String body, String jwt) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
        if (jwt != null) {
            b.header("Authorization", "Bearer " + jwt);
        }
        return b.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build();
    }

    String call(int expected, String method, String path, String body, String jwt) throws Exception {
        HttpResponse<String> r = http.send(request(method, path, body, jwt), HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, r.statusCode(), method + " " + path + " " + r.body());
        return r.body();
    }

    double number(String json, String path) {
        return ((Number) JsonPath.read(json, path)).doubleValue();
    }

    double balance() throws Exception {
        return number(call(200, "GET", "/api/wallet", null, token), "$.balance");
    }

    @BeforeEach
    void newUser() throws Exception {
        price = new BigDecimal("50000");
        email = UUID.randomUUID() + "@example.com";
        token = JsonPath.read(call(201, "POST", "/auth/signup",
                "{\"fullName\":\"Test User\",\"email\":\"" + email + "\",\"password\":\"password123\",\"role\":\"ROLE_ADMIN\"}",
                null), "$.jwt");
    }

    @Test
    void signsInAndShowsProfile() throws Exception {
        String jwt = JsonPath.read(call(200, "POST", "/auth/signin",
                "{\"email\":\"" + email.toUpperCase() + "\",\"password\":\"password123\"}", null), "$.jwt");
        String profile = call(200, "GET", "/api/users/profile", null, jwt);
        assertEquals("Test User", JsonPath.read(profile, "$.fullName"));
        assertEquals("ROLE_CUSTOMER", JsonPath.read(profile, "$.role"));
        assertFalse(profile.contains("password"), "the password must never be sent out");
    }

    @Test
    void refusesBadLogins() throws Exception {
        call(401, "POST", "/auth/signin", "{\"email\":\"" + email + "\",\"password\":\"wrong-one\"}", null);
        call(401, "GET", "/api/wallet", null, null);
        call(409, "POST", "/auth/signup",
                "{\"fullName\":\"Copy\",\"email\":\"" + email + "\",\"password\":\"password123\"}", null);
        call(400, "POST", "/auth/signup", "{\"fullName\":\"Short\",\"email\":\"a@b.co\",\"password\":\"123\"}", null);
    }

    @Test
    void buysAndSells() throws Exception {
        call(200, "POST", "/api/wallet/deposit", "{\"amount\":1000}", token);
        String buy = call(201, "POST", "/api/orders", "{\"coinId\":\"bitcoin\",\"side\":\"BUY\",\"amount\":500}", token);
        assertEquals(0.01, number(buy, "$.quantity"));
        assertEquals(500, balance());

        price = new BigDecimal("60000");
        String assets = call(200, "GET", "/api/assets", null, token);
        assertEquals(600, number(assets, "$[0].value"));
        assertEquals(100, number(assets, "$[0].profit"));

        call(400, "POST", "/api/orders", "{\"coinId\":\"bitcoin\",\"side\":\"SELL\",\"quantity\":0.02}", token);
        String sale = call(201, "POST", "/api/orders", "{\"coinId\":\"bitcoin\",\"side\":\"SELL\",\"quantity\":0.01}", token);
        assertEquals(100, number(sale, "$.profit"));
        assertEquals(1100, balance());
        assertEquals("[]", call(200, "GET", "/api/assets", null, token));
        assertEquals(2, (int) JsonPath.read(call(200, "GET", "/api/orders", null, token), "$.length()"));
        assertEquals(3, (int) JsonPath.read(call(200, "GET", "/api/wallet/transactions", null, token), "$.length()"));
    }

    @Test
    void refusesBadTrades() throws Exception {
        call(400, "POST", "/api/wallet/deposit", "{\"amount\":-5}", token);
        call(400, "POST", "/api/orders", "{\"coinId\":\"bitcoin\",\"side\":\"BUY\",\"amount\":500}", token);
        call(404, "POST", "/api/orders", "{\"coinId\":\"no-such-coin\",\"side\":\"BUY\",\"amount\":5}", token);
        call(400, "POST", "/api/orders", "{\"coinId\":\"bitcoin\",\"side\":\"HOLD\",\"amount\":5}", token);
        assertEquals(0, balance());
    }

    @Test
    void cannotSpendTheSameMoneyTwice() throws Exception {
        call(200, "POST", "/api/wallet/deposit", "{\"amount\":100}", token);
        HttpRequest buy = request("POST", "/api/orders", "{\"coinId\":\"bitcoin\",\"side\":\"BUY\",\"amount\":100}", token);
        List<CompletableFuture<HttpResponse<String>>> all = IntStream.range(0, 5)
                .mapToObj(i -> http.sendAsync(buy, HttpResponse.BodyHandlers.ofString())).toList();
        assertEquals(1, all.stream().filter(f -> f.join().statusCode() == 201).count());
        assertEquals(0, balance());
    }

    @Test
    void anyoneCanSeeCoins() throws Exception {
        assertEquals("bitcoin", JsonPath.read(call(200, "GET", "/coins?page=1", null, null), "$[0].id"));
        assertEquals(50000, number(call(200, "GET", "/coins/top50", null, null), "$[0].current_price"));
        call(200, "GET", "/coins/bitcoin/chart?days=7", null, null);
        call(200, "GET", "/coins/details/bitcoin", null, null);
    }
}
