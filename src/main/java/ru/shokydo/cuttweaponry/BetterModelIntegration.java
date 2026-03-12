package ru.shokydo.cuttweaponry;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Integration helper for BetterModel.
 * Currently only checks if BetterModel is installed.
 * Packet handling is done through KeyBindManager.
 */
public class BetterModelIntegration {
    private final CuttWeaponry plugin;
    private boolean betterModelInstalled = false;

    public BetterModelIntegration(CuttWeaponry plugin) {
        this.plugin = plugin;
    }

    /**
     * Check if BetterModel is installed.
     */
    public void initialize() {
        Plugin betterModel = Bukkit.getPluginManager().getPlugin("BetterModel");
        if (betterModel == null) {
            plugin.debug("BetterModel not found");
            plugin.getLogger().info("BetterModel not found. Using standard packet handling.");
            return;
        }

        plugin.debug("BetterModel found");
        betterModelInstalled = true;
        plugin.getLogger().info("BetterModel found! Using standard packet handling with HIGHEST priority.");
        
        // Note: BetterModel from toxicity188 uses Display entities
        // and may handle interactions on client side.
        // Our packet listeners in KeyBindManager use HIGHEST priority
        // to catch packets before they might be cancelled.
    }

    public boolean isBetterModelInstalled() {
        return betterModelInstalled;
    }
}
