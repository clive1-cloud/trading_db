package com.clive.trading.service;

import com.clive.trading.config.ApiException;
import com.clive.trading.domain.OrderSide;
import com.clive.trading.domain.TransactionType;
import com.clive.trading.dto.AssetView;
import com.clive.trading.dto.Coin;
import com.clive.trading.dto.OrderRequest;
import com.clive.trading.modal.Asset;
import com.clive.trading.modal.TradeOrder;
import com.clive.trading.modal.User;
import com.clive.trading.repository.AssetRepository;
import com.clive.trading.repository.TradeOrderRepository;
import com.clive.trading.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final CoinService coins;
    private final WalletService wallets;
    private final UserRepository users;
    private final AssetRepository assets;
    private final TradeOrderRepository orders;
    private final TransactionTemplate transaction;

    public TradeOrder place(Long userId, OrderRequest request) {
        if (request.side() == null || request.coinId() == null || !request.coinId().matches("[A-Za-z0-9._-]{1,100}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a coin, and buy or sell");
        }
        // The price always comes from the server, never from the browser.
        // It is fetched first so that the wallet is not locked while we wait.
        Coin coin = coins.byIds(List.of(request.coinId())).stream().findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Coin not found"));
        if (coin.currentPrice() == null || coin.currentPrice().signum() <= 0) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "This coin has no price right now");
        }
        return transaction.execute(status -> request.side() == OrderSide.BUY
                ? buy(userId, coin, request.amount())
                : sell(userId, coin, request.quantity()));
    }

    private TradeOrder buy(Long userId, Coin coin, BigDecimal amount) {
        BigDecimal total = WalletService.money(amount);
        BigDecimal quantity = total.divide(coin.currentPrice(), 8, RoundingMode.DOWN);
        if (quantity.signum() == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That amount is too small for this coin");
        }
        wallets.change(userId, total.negate(), TransactionType.BUY, "Bought " + coin.name());

        User user = users.getReferenceById(userId);
        Asset asset = assets.findByUserIdAndCoinId(userId, coin.id()).orElseGet(Asset::new);
        BigDecimal paidBefore = asset.getQuantity().multiply(asset.getBuyPrice());
        BigDecimal newQuantity = asset.getQuantity().add(quantity);
        asset.setUser(user);
        asset.setCoinId(coin.id());
        asset.setName(coin.name());
        asset.setSymbol(coin.symbol());
        asset.setImage(coin.image());
        asset.setBuyPrice(paidBefore.add(total).divide(newQuantity, 12, RoundingMode.HALF_UP));
        asset.setQuantity(newQuantity);
        assets.save(asset);

        return save(user, coin, OrderSide.BUY, quantity, total, null, null);
    }

    private TradeOrder sell(Long userId, Coin coin, BigDecimal quantity) {
        if (quantity == null || quantity.signum() <= 0 || quantity.stripTrailingZeros().scale() > 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter how many coins to sell, with at most 8 decimal places");
        }
        wallets.lock(userId);
        Asset asset = assets.findByUserIdAndCoinId(userId, coin.id())
                .filter(a -> a.getQuantity().compareTo(quantity) >= 0)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "You do not have that many coins"));

        BigDecimal total = quantity.multiply(coin.currentPrice()).setScale(2, RoundingMode.DOWN);
        if (total.signum() == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That quantity is worth less than one cent");
        }
        BigDecimal cost = quantity.multiply(asset.getBuyPrice()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal buyPrice = asset.getBuyPrice();
        BigDecimal left = asset.getQuantity().subtract(quantity);
        if (left.signum() == 0) {
            assets.delete(asset);
        } else {
            asset.setQuantity(left);
        }
        wallets.change(userId, total, TransactionType.SELL, "Sold " + coin.name());

        return save(users.getReferenceById(userId), coin, OrderSide.SELL, quantity, total, buyPrice, total.subtract(cost));
    }

    private TradeOrder save(User user, Coin coin, OrderSide side, BigDecimal quantity, BigDecimal total,
                            BigDecimal buyPrice, BigDecimal profit) {
        TradeOrder order = new TradeOrder();
        order.setUser(user);
        order.setSide(side);
        order.setCoinId(coin.id());
        order.setName(coin.name());
        order.setSymbol(coin.symbol());
        order.setImage(coin.image());
        order.setQuantity(quantity);
        order.setPrice(coin.currentPrice());
        order.setTotal(total);
        order.setBuyPrice(buyPrice);
        order.setProfit(profit);
        return orders.save(order);
    }

    public List<TradeOrder> history(Long userId) {
        return orders.findTop100ByUserIdOrderByIdDesc(userId);
    }

    public List<AssetView> portfolio(Long userId) {
        List<Asset> owned = assets.findByUserIdOrderByIdAsc(userId);
        Map<String, Coin> prices;
        try {
            prices = coins.byIds(owned.stream().map(Asset::getCoinId).sorted().toList()).stream()
                    .collect(Collectors.toMap(Coin::id, Function.identity()));
        } catch (ApiException e) {
            prices = Map.of();
        }
        Map<String, Coin> found = prices;
        return owned.stream().map(a -> {
            Coin coin = found.get(a.getCoinId());
            BigDecimal price = coin == null ? null : coin.currentPrice();
            BigDecimal value = price == null ? null : a.getQuantity().multiply(price).setScale(2, RoundingMode.HALF_UP);
            BigDecimal cost = a.getQuantity().multiply(a.getBuyPrice()).setScale(2, RoundingMode.HALF_UP);
            return new AssetView(a.getCoinId(), a.getName(), a.getSymbol(), a.getImage(), a.getQuantity(),
                    a.getBuyPrice(), price, value, value == null ? null : value.subtract(cost));
        }).toList();
    }
}
