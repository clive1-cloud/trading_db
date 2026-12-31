package com.clive.trading;

import com.clive.trading.service.CoinGeckoService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoinGeckoServiceTests {
    @Test
    void doesNotAskAgainForAPriceItAlreadyHas() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            boolean list = !exchange.getRequestURI().getQuery().contains("ids=");
            byte[] body = (list ? "[{\"id\":\"bitcoin\",\"name\":\"Bitcoin\",\"symbol\":\"btc\",\"current_price\":50000.5,\"extra\":1}]"
                    : "[]").getBytes();
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            CoinGeckoService coins = new CoinGeckoService("http://localhost:" + server.getAddress().getPort());
            coins.list(1, 10);
            coins.list(1, 10);
            assertEquals("50000.5", coins.byIds(List.of("bitcoin")).get(0).currentPrice().toString());
            assertEquals(1, calls.get());
            assertTrue(coins.byIds(List.of("unknown")).isEmpty());
            assertEquals(2, calls.get());
        } finally {
            server.stop(0);
        }
    }
}
