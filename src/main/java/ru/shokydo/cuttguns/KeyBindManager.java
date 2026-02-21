package ru.shokydo.cuttguns;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import ru.shokydo.cuttguns.ShootType;

import java.lang.reflect.Method;

public class KeyBindManager implements Listener {
    private final CuttGuns plugin;
    private final String shootKey;
    private final String zoomKey;
    private final String reloadKey;

    public KeyBindManager(CuttGuns plugin) {
        this.plugin = plugin;
        plugin.getConfig().options().copyDefaults(true);
        plugin.getConfig().addDefault("shoot-key", "right");
        plugin.getConfig().addDefault("zoom-key", "left");
        plugin.getConfig().addDefault("reload-key", "swap");
        plugin.getConfig().addDefault("undropable", true);
        plugin.getConfig().addDefault("unswapable", true);
        plugin.getConfig().addDefault("through-blocks", java.util.List.of("glass:0.8", "glass_pane:0.7", "oak_fence:0.6", "iron_bars:0.5", "cobweb:0.9", "water:0.4", "lava:0.3"));
        plugin.saveConfig();
        this.shootKey = plugin.getConfig().getString("shoot-key", "right");
        this.zoomKey = plugin.getConfig().getString("zoom-key", "left");
        this.reloadKey = plugin.getConfig().getString("reload-key", "swap");
        registerPacketListeners();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    private void registerPacketListeners() {
        ProtocolLibrary.getProtocolManager().addPacketListener(
                new PacketAdapter(plugin, ListenerPriority.NORMAL, PacketType.Play.Client.USE_ENTITY) {
                    @Override
                    public void onPacketReceiving(PacketEvent event) {
                        if (event.getPacketType() == PacketType.Play.Client.USE_ENTITY) {
                            int action = event.getPacket().getIntegers().read(0);
                            if (action == 2) {
                                handleLeftClick(event.getPlayer());
                            }
                        }
                    }
                }
        );
        ProtocolLibrary.getProtocolManager().addPacketListener(
                new PacketAdapter(plugin, ListenerPriority.NORMAL, PacketType.Play.Client.ARM_ANIMATION) {
                    @Override
                    public void onPacketReceiving(PacketEvent event) {
                        handleLeftClick(event.getPlayer());
                    }
                }
        );
        // Отслеживаем отпускание use (RELEASE_USE_ITEM) для корректного завершения удержания
        ProtocolLibrary.getProtocolManager().addPacketListener(
                new PacketAdapter(plugin, ListenerPriority.NORMAL, PacketType.Play.Client.BLOCK_DIG) {
                    @Override
                    public void onPacketReceiving(PacketEvent event) {
                        try {
                            Object digType = event.getPacket().getEnumModifier(com.comphenix.protocol.wrappers.EnumWrappers.PlayerDigType.class, 0).read(0);
                            if (digType != null && "RELEASE_USE_ITEM".equals(digType.toString())) {
                                // отпустили кнопку использования — считаем isHeld = false
                                PlayerWeaponData pwd = ((CuttGuns) plugin).getPlayerDataManager().getPlayerData(event.getPlayer().getUniqueId());
                                if (pwd.isReloading()) return;
                                handleShoot(event.getPlayer(), false);
                            }
                        } catch (Exception ignored) {}
                    }
                }
        );
    }

    private void handleLeftClick(Player player) {
        if (player.getGameMode() == GameMode.SPECTATOR) return;

        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (pwd.isReloading()) return;

        // Проверяем тип оружия
        Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
        boolean isChargeAuto = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_AUTO;

        // Для CHARGE_AUTO используем handleShoot с isHeld=true
        if ("left".equals(shootKey)) {
            if (isChargeAuto) {
                // Для CHARGE_AUTO на ЛКМ — ничего не делаем (ЛКМ не для зарядки)
                return;
            } else {
                plugin.getShootHandler().handleClick(player);
            }
        }
        if ("left".equals(zoomKey)) handleZoom(player);
        if ("sneak_left".equals(shootKey) && player.isSneaking()) {
            if (isChargeAuto) {
                // Для CHARGE_AUTO на SNEAK+ЛКМ — ничего не делаем
                return;
            } else {
                handleShoot(player, true);
            }
        }
        if ("sneak_left".equals(zoomKey) && player.isSneaking()) handleZoom(player);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
            if (pwd.isReloading()) return;

            // Проверяем тип оружия
            Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
            boolean isChargeAuto = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_AUTO;
            boolean isChargeSolo = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_SOLO;
            boolean isChargeMulti = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_MULTI;
            
            plugin.debug("onInteract: weapon=" + (weapon != null ? weapon.getId() : "null") + ", isChargeAuto=" + isChargeAuto + ", isChargeSolo=" + isChargeSolo + ", isChargeMulti=" + isChargeMulti);

            // Для CHARGE_AUTO, CHARGE_SOLO и CHARGE_MULTI - используем handleClick (каждый клик = заряд/выстрел)
            if ("right".equals(shootKey)) {
                if (isChargeAuto || isChargeSolo || isChargeMulti) {
                    plugin.debug("CHARGE weapon: calling handleClick");
                    plugin.getShootHandler().handleClick(e.getPlayer());
                } else {
                    plugin.debug("Not CHARGE: calling handleClick");
                    plugin.getShootHandler().handleClick(e.getPlayer());
                }
            }
            if ("right".equals(zoomKey)) handleZoom(e.getPlayer());
            if ("sneak_right".equals(shootKey) && e.getPlayer().isSneaking()) {
                handleShoot(e.getPlayer(), true);
            }
            if ("sneak_right".equals(zoomKey) && e.getPlayer().isSneaking()) handleZoom(e.getPlayer());
        }
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if ("swap".equals(reloadKey)) handleReload(e.getPlayer());
        if ("sneak_swap".equals(reloadKey) && e.getPlayer().isSneaking()) handleReload(e.getPlayer());
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if ("drop".equals(reloadKey)) handleReload(e.getPlayer());
        if ("sneak_drop".equals(reloadKey) && e.getPlayer().isSneaking()) handleReload(e.getPlayer());
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking()) return;
        if ("sneak_left".equals(zoomKey) || "sneak_right".equals(zoomKey) ||
                "sneak_swap".equals(reloadKey) || "sneak_drop".equals(reloadKey)) {
            PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
            if (pwd.isZoomed()) handleZoom(e.getPlayer());
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getEntity().getUniqueId());
        pwd.setZoomed(false);
        pwd.setReloading(false);
    }

    @EventHandler
    public void onGameModeChange(PlayerGameModeChangeEvent e) {
        if (e.getNewGameMode() == GameMode.SPECTATOR) {
            PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
            pwd.setZoomed(false);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
        pwd.setZoomed(false);
        pwd.setReloading(false);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
        pwd.setZoomed(false);
        // Останавливаем позу зарядки арбалета
        plugin.getCrossbowAnimationHandler().onPlayerQuit(e.getPlayer());
    }

    private void handleShoot(Player player, boolean isHeld) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (pwd.isReloading() && !plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId()).getZoomConfig().isZoomReload()) return;

        if (!isHoldingValidWeapon(player, pwd)) {
            resetPlayerState(pwd, player);
            return;
        }

        if (org.bukkit.Bukkit.isPrimaryThread()) {
            plugin.getShootHandler().handleShoot(player, isHeld);
        } else {
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () ->
                    plugin.getShootHandler().handleShoot(player, isHeld)
            );
        }
    }

    private void handleZoom(Player player) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (pwd.isReloading()) return;

        if (org.bukkit.Bukkit.isPrimaryThread()) {
            new ZoomHandler(plugin).toggleZoom(player);
        } else {
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () ->
                    new ZoomHandler(plugin).toggleZoom(player)
            );
        }
    }

    private void handleReload(Player player) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (pwd.isReloading()) return;

        if (org.bukkit.Bukkit.isPrimaryThread()) {
            new ReloadHandler(plugin).startReload(player);
        } else {
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () ->
                    new ReloadHandler(plugin).startReload(player)
            );
        }
    }

    private boolean isHoldingValidWeapon(Player player, PlayerWeaponData pwd) {
        if (pwd.getCurrentWeaponId().isEmpty()) return false;
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || !hand.hasItemMeta()) return false;
        ItemMeta meta = hand.getItemMeta();
        if (meta == null) return false;
        NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
        if (!meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) return false;
        String gid = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return pwd.getCurrentWeaponId().equals(gid);
    }

    private void resetPlayerState(PlayerWeaponData pwd, Player player) {
        pwd.setCurrentWeaponId("");
        pwd.setCurrentAmmo(0);
        pwd.setReloading(false);
        if (pwd.isZoomed()) {
            new ZoomHandler(plugin).forceCloseZoom(player);
        }
    }
}