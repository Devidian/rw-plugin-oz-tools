package de.omegazirkel.risingworld.tools.bridge;

import static org.junit.Assert.*;

import org.junit.Test;

public class WalletBridgeTest {
    @Test public void unavailableWalletNeverReturnsAnUnverifiedCurrencyOrCallsTheSelector() {
        var bridge = new WalletBridge(null);
        assertNull(bridge.resolveCurrency(""));
        assertNull(bridge.resolveCurrency("UNKNOWN"));
        assertNull(bridge.migrationCurrencyIdentifier());
        assertTrue(bridge.listCurrencies().isEmpty());
        assertFalse(bridge.selectCurrency(null, "RWC", true, ignored -> fail(), () -> fail()));
    }
}
