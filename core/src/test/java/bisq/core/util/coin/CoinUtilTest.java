/*
 * This file is part of Bisq.
 *
 * Bisq is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at
 * your option) any later version.
 *
 * Bisq is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with Bisq. If not, see <http://www.gnu.org/licenses/>.
 */

package bisq.core.util.coin;

import bisq.core.monetary.Price;

import org.bitcoinj.core.Coin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

public class CoinUtilTest {

    @Test
    public void testGetFeePerBtc() {
        assertEquals(Coin.parseCoin("1"), CoinUtil.getFeePerBtc(Coin.parseCoin("1"), Coin.parseCoin("1")));
        assertEquals(Coin.parseCoin("0.1"), CoinUtil.getFeePerBtc(Coin.parseCoin("0.1"), Coin.parseCoin("1")));
        assertEquals(Coin.parseCoin("0.01"), CoinUtil.getFeePerBtc(Coin.parseCoin("0.1"), Coin.parseCoin("0.1")));
        assertEquals(Coin.parseCoin("0.015"), CoinUtil.getFeePerBtc(Coin.parseCoin("0.3"), Coin.parseCoin("0.05")));
    }

    @Test
    public void testMinCoin() {
        assertEquals(Coin.parseCoin("1"), CoinUtil.minCoin(Coin.parseCoin("1"), Coin.parseCoin("1")));
        assertEquals(Coin.parseCoin("0.1"), CoinUtil.minCoin(Coin.parseCoin("0.1"), Coin.parseCoin("1")));
        assertEquals(Coin.parseCoin("0.01"), CoinUtil.minCoin(Coin.parseCoin("0.1"), Coin.parseCoin("0.01")));
        assertEquals(Coin.parseCoin("0"), CoinUtil.minCoin(Coin.parseCoin("0"), Coin.parseCoin("0.05")));
        assertEquals(Coin.parseCoin("0"), CoinUtil.minCoin(Coin.parseCoin("0.05"), Coin.parseCoin("0")));
    }

    @Test
    public void testMaxCoin() {
        assertEquals(Coin.parseCoin("1"), CoinUtil.maxCoin(Coin.parseCoin("1"), Coin.parseCoin("1")));
        assertEquals(Coin.parseCoin("1"), CoinUtil.maxCoin(Coin.parseCoin("0.1"), Coin.parseCoin("1")));
        assertEquals(Coin.parseCoin("0.1"), CoinUtil.maxCoin(Coin.parseCoin("0.1"), Coin.parseCoin("0.01")));
        assertEquals(Coin.parseCoin("0.05"), CoinUtil.maxCoin(Coin.parseCoin("0"), Coin.parseCoin("0.05")));
        assertEquals(Coin.parseCoin("0.05"), CoinUtil.maxCoin(Coin.parseCoin("0.05"), Coin.parseCoin("0")));
    }

    @Test
    public void testGetAdjustedAmount() {
        Coin result = CoinUtil.getAdjustedAmount(
                Coin.valueOf(100_000),
                Price.valueOf("USD", 1000_0000),
                20_000_000,
                1);
        assertEquals(
                "0.001 BTC",
                result.toFriendlyString(),
                "Minimum trade amount allowed should be adjusted to the smallest trade allowed."
        );

        try {
            CoinUtil.getAdjustedAmount(
                    Coin.ZERO,
                    Price.valueOf("USD", 1000_0000),
                    20_000_000,
                    1);
            fail("Expected IllegalArgumentException to be thrown when amount is too low.");
        } catch (IllegalArgumentException iae) {
            assertEquals(
                    "amount needs to be above minimum of 10k satoshis",
                    iae.getMessage(),
                    "Unexpected exception message."
            );
        }

        result = CoinUtil.getAdjustedAmount(
                Coin.valueOf(1_000_000),
                Price.valueOf("USD", 1000_0000),
                20_000_000,
                1);
        assertEquals(
                "0.01 BTC",
                result.toFriendlyString(),
                "Minimum allowed trade amount should not be adjusted."
        );

        result = CoinUtil.getAdjustedAmount(
                Coin.valueOf(100_000),
                Price.valueOf("USD", 1000_0000),
                1_000_000,
                1);
        assertEquals(
                "0.001 BTC",
                result.toFriendlyString(),
                "Minimum trade amount allowed should respect maxTradeLimit and factor, if possible."
        );

        // TODO(chirhonul): The following seems like it should raise an exception or otherwise fail.
        // We are asking for the smallest allowed BTC trade when price is 1000 USD each, and the
        // max trade limit is 5k sat = 0.00005 BTC. But the returned amount 0.00005 BTC, or
        // 0.05 USD worth, which is below the factor of 1 USD, but does respect the maxTradeLimit.
        // Basically the given constraints (maxTradeLimit vs factor) are impossible to both fulfill..
        result = CoinUtil.getAdjustedAmount(
                Coin.valueOf(100_000),
                Price.valueOf("USD", 1000_0000),
                5_000,
                1);
        assertEquals(
                "0.00005 BTC",
                result.toFriendlyString(),
                "Minimum trade amount allowed with low maxTradeLimit should still respect that limit, even if result does not respect the factor specified."
        );
    }

    @Test
    public void testGetAdjustedAmountWithCoarseRoundingFactors() {
        // 0.03017 BTC at 10000 USD/BTC is 301.70 USD. With factor 50 we expect rounding to
        // 300 USD, which is 0.03 BTC.
        Coin result = CoinUtil.getAdjustedAmount(
                Coin.valueOf(3_017_000),
                Price.valueOf("USD", 10000_0000),
                1_000_000_000,
                50);
        assertEquals(
                "0.03 BTC",
                result.toFriendlyString(),
                "Amount should get rounded to a volume of a multiple of 50 USD."
        );

        // 0.0298 BTC at 10000 USD/BTC is 298 USD. With factor 5 we expect rounding to
        // 300 USD, which is 0.03 BTC.
        result = CoinUtil.getAdjustedAmount(
                Coin.valueOf(2_980_000),
                Price.valueOf("USD", 10000_0000),
                1_000_000_000,
                5);
        assertEquals(
                "0.03 BTC",
                result.toFriendlyString(),
                "Amount should get rounded up to a volume of a multiple of 5 USD."
        );

        // 0.001 BTC at 10000 USD/BTC is 10 USD, which is below the smallest allowed volume of
        // 50 USD. We expect the amount to get adjusted up to a volume of 50 USD, which is 0.005 BTC.
        result = CoinUtil.getAdjustedAmount(
                Coin.valueOf(100_000),
                Price.valueOf("USD", 10000_0000),
                1_000_000_000,
                50);
        assertEquals(
                "0.005 BTC",
                result.toFriendlyString(),
                "Amount below the smallest allowed volume should get adjusted up to one factor unit."
        );
    }
}
