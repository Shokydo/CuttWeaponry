package ru.shokydo.cuttguns;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.PacketType.Play.Client;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.EnumWrappers;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class KeyBindManager implements Listener {
   private final CuttGuns plugin;
   private final String shootKey;
   private final String zoomKey;
   private final String reloadKey;
   private final String ammoSwapKey;

   public KeyBindManager(CuttGuns plugin) {
      this.plugin = plugin;
      plugin.getConfig().options().copyDefaults(true);
      plugin.getConfig().addDefault("shoot-key", "right");
      plugin.getConfig().addDefault("zoom-key", "left");
      plugin.getConfig().addDefault("reload-key", "swap");
      plugin.getConfig().addDefault("ammo-swap-key", "COMMAND_ONLY");
      plugin.getConfig().addDefault("undropable", true);
      plugin.getConfig().addDefault("unswapable", true);
      plugin.getConfig().addDefault("through-blocks", List.of("glass:0.8", "glass_pane:0.7", "oak_fence:0.6", "iron_bars:0.5", "cobweb:0.9", "water:0.4", "lava:0.3"));
      plugin.saveConfig();
      this.shootKey = plugin.getConfig().getString("shoot-key", "right");
      this.zoomKey = plugin.getConfig().getString("zoom-key", "left");
      this.reloadKey = plugin.getConfig().getString("reload-key", "swap");
      this.ammoSwapKey = plugin.getConfig().getString("ammo-swap-key", "COMMAND_ONLY");
      this.registerPacketListeners();
      plugin.getServer().getPluginManager().registerEvents(this, plugin);
   }

   private void registerPacketListeners() {
      ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(this.plugin, ListenerPriority.NORMAL, new PacketType[]{Client.BLOCK_DIG}) {
         public void onPacketReceiving(PacketEvent event) {
            try {
               Object digType = event.getPacket().getEnumModifier(EnumWrappers.PlayerDigType.class, 0).read(0);
               if (digType != null && "RELEASE_USE_ITEM".equals(digType.toString())) {
                  PlayerWeaponData pwd = ((CuttGuns)this.plugin).getPlayerDataManager().getPlayerData(event.getPlayer().getUniqueId());
                  if (pwd.isReloading()) {
                     return;
                  }

                  KeyBindManager.this.handleShoot(event.getPlayer(), false);
               }
            } catch (Exception var4) {
            }

         }
      });
   }

   @EventHandler
   public void onInteract(PlayerInteractEvent e) {
      Action action = e.getAction();
      boolean isLeftClick = action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK;
      boolean isRightClick = action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
      
      if (isLeftClick) {
         PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
         if (pwd.isReloading()) {
            return;
         }

         Weapon weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
         boolean isChargeAuto = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_AUTO;
         
         if ("left".equals(this.shootKey)) {
            if (isChargeAuto) {
               return;
            }
            this.plugin.getShootHandler().handleClick(e.getPlayer());
         }

         if ("left".equals(this.zoomKey)) {
            this.handleZoom(e.getPlayer());
         }

         if ("sneak_left".equals(this.shootKey) && e.getPlayer().isSneaking()) {
            if (isChargeAuto) {
               return;
            }
            this.handleShoot(e.getPlayer(), true);
         }

         if ("sneak_left".equals(this.zoomKey) && e.getPlayer().isSneaking()) {
            this.handleZoom(e.getPlayer());
         }
      }
      
      if (isRightClick) {
         PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
         if (pwd.isReloading()) {
            return;
         }

         Weapon weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
         boolean isChargeAuto = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_AUTO;
         boolean isChargeSolo = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_SOLO;
         boolean isChargeMulti = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_MULTI;
         this.plugin.debug("onInteract: weapon=" + (weapon != null ? weapon.getId() : "null") + ", isChargeAuto=" + isChargeAuto + ", isChargeSolo=" + isChargeSolo + ", isChargeMulti=" + isChargeMulti);
         if ("right".equals(this.shootKey)) {
            if (!isChargeAuto && !isChargeSolo && !isChargeMulti) {
               this.plugin.debug("Not CHARGE: calling handleClick");
               this.plugin.getShootHandler().handleClick(e.getPlayer());
            } else {
               this.plugin.debug("CHARGE weapon: calling handleClick");
               this.plugin.getShootHandler().handleClick(e.getPlayer());
            }
         }

         if ("right".equals(this.zoomKey)) {
            this.handleZoom(e.getPlayer());
         }

         if ("sneak_right".equals(this.shootKey) && e.getPlayer().isSneaking()) {
            this.handleShoot(e.getPlayer(), true);
         }

         if ("sneak_right".equals(this.zoomKey) && e.getPlayer().isSneaking()) {
            this.handleZoom(e.getPlayer());
         }

         if ("left".equals(this.ammoSwapKey)) {
            this.handleAmmoSwap(e.getPlayer());
         }

         if ("sneak_left".equals(this.ammoSwapKey) && e.getPlayer().isSneaking()) {
            this.handleAmmoSwap(e.getPlayer());
         }
      }

      if (isRightClick) {
         PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
         if (pwd.isReloading()) {
            return;
         }

         Weapon weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
         boolean isChargeAuto = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_AUTO;
         boolean isChargeSolo = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_SOLO;
         boolean isChargeMulti = weapon != null && weapon.getShootConfig().getType() == ShootType.CHARGE_MULTI;
         this.plugin.debug("onInteract: weapon=" + (weapon != null ? weapon.getId() : "null") + ", isChargeAuto=" + isChargeAuto + ", isChargeSolo=" + isChargeSolo + ", isChargeMulti=" + isChargeMulti);
         if ("right".equals(this.shootKey)) {
            if (!isChargeAuto && !isChargeSolo && !isChargeMulti) {
               this.plugin.debug("Not CHARGE: calling handleClick");
               this.plugin.getShootHandler().handleClick(e.getPlayer());
            } else {
               this.plugin.debug("CHARGE weapon: calling handleClick");
               this.plugin.getShootHandler().handleClick(e.getPlayer());
            }
         }

         if ("right".equals(this.zoomKey)) {
            this.handleZoom(e.getPlayer());
         }

         if ("sneak_right".equals(this.shootKey) && e.getPlayer().isSneaking()) {
            this.handleShoot(e.getPlayer(), true);
         }

         if ("sneak_right".equals(this.zoomKey) && e.getPlayer().isSneaking()) {
            this.handleZoom(e.getPlayer());
         }

         if ("right".equals(this.ammoSwapKey)) {
            this.handleAmmoSwap(e.getPlayer());
         }

         if ("sneak_right".equals(this.ammoSwapKey) && e.getPlayer().isSneaking()) {
            this.handleAmmoSwap(e.getPlayer());
         }
      }

   }

   private void handleAmmoSwap(Player player) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      if (pwd.isReloading()) {
         return;
      }

      ItemStack hand = player.getInventory().getItemInMainHand();
      if (hand == null || !hand.hasItemMeta()) {
         return;
      }

      NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
      String gunId = (String)hand.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
      if (gunId == null || gunId.isEmpty()) {
         return;
      }

      if (!this.plugin.getConfig().getBoolean("more-ammo", false)) {
         return;
      }

      Weapon weapon = this.plugin.getWeaponManager().getWeapon(gunId);
      if (weapon == null || weapon.getAmmoConfig().getAmmoTypes().size() <= 1) {
         return;
      }

      AmmoSwapMenu menu = new AmmoSwapMenu(this.plugin, player, gunId);
      menu.open();
   }

   @EventHandler
   public void onSwap(PlayerSwapHandItemsEvent e) {
      if ("swap".equals(this.reloadKey)) {
         this.handleReload(e.getPlayer());
      }

      if ("sneak_swap".equals(this.reloadKey) && e.getPlayer().isSneaking()) {
         this.handleReload(e.getPlayer());
      }

      if ("swap".equals(this.ammoSwapKey)) {
         this.handleAmmoSwap(e.getPlayer());
      }

      if ("sneak_swap".equals(this.ammoSwapKey) && e.getPlayer().isSneaking()) {
         this.handleAmmoSwap(e.getPlayer());
      }

   }

   @EventHandler
   public void onDrop(PlayerDropItemEvent e) {
      if ("drop".equals(this.reloadKey)) {
         this.handleReload(e.getPlayer());
      }

      if ("sneak_drop".equals(this.reloadKey) && e.getPlayer().isSneaking()) {
         this.handleReload(e.getPlayer());
      }

   }

   @EventHandler
   public void onSneak(PlayerToggleSneakEvent e) {
      if (!e.isSneaking()) {
         if ("sneak_left".equals(this.zoomKey) || "sneak_right".equals(this.zoomKey) || "sneak_drop".equals(this.reloadKey)) {
            PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
            if (pwd.isZoomed()) {
               this.handleZoom(e.getPlayer());
            }
         }

      }
   }

   @EventHandler
   public void onDeath(PlayerDeathEvent e) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getEntity().getUniqueId());
      pwd.setZoomed(false);
      pwd.setReloading(false);
   }

   @EventHandler
   public void onGameModeChange(PlayerGameModeChangeEvent e) {
      if (e.getNewGameMode() == GameMode.SPECTATOR) {
         PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
         pwd.setZoomed(false);
      }

   }

   @EventHandler
   public void onRespawn(PlayerRespawnEvent e) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
      pwd.setZoomed(false);
      pwd.setReloading(false);
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
      pwd.setZoomed(false);
      this.plugin.getCrossbowAnimationHandler().onPlayerQuit(e.getPlayer());
   }

   private void handleShoot(Player player, boolean isHeld) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      if (!pwd.isReloading() || this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId()).getZoomConfig().isZoomReload()) {
         if (!this.isHoldingValidWeapon(player, pwd)) {
            this.resetPlayerState(pwd, player);
         } else {
            if (Bukkit.isPrimaryThread()) {
               this.plugin.getShootHandler().handleShoot(player, isHeld);
            } else {
               Bukkit.getScheduler().runTask(this.plugin, () -> {
                  this.plugin.getShootHandler().handleShoot(player, isHeld);
               });
            }

         }
      }
   }

   private void handleZoom(Player player) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      if (!pwd.isReloading()) {
         if (Bukkit.isPrimaryThread()) {
            (new ZoomHandler(this.plugin)).toggleZoom(player);
         } else {
            Bukkit.getScheduler().runTask(this.plugin, () -> {
               (new ZoomHandler(this.plugin)).toggleZoom(player);
            });
         }

      }
   }

   private void handleReload(Player player) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      if (!pwd.isReloading()) {
         if (Bukkit.isPrimaryThread()) {
            (new ReloadHandler(this.plugin)).startReload(player);
         } else {
            Bukkit.getScheduler().runTask(this.plugin, () -> {
               (new ReloadHandler(this.plugin)).startReload(player);
            });
         }

      }
   }

   private boolean isHoldingValidWeapon(Player player, PlayerWeaponData pwd) {
      if (pwd.getCurrentWeaponId().isEmpty()) {
         return false;
      } else {
         ItemStack hand = player.getInventory().getItemInMainHand();
         if (hand != null && hand.hasItemMeta()) {
            ItemMeta meta = hand.getItemMeta();
            if (meta == null) {
               return false;
            } else {
               NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
               if (!meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) {
                  return false;
               } else {
                  String gid = (String)meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
                  return pwd.getCurrentWeaponId().equals(gid);
               }
            }
         } else {
            return false;
         }
      }
   }

   private void resetPlayerState(PlayerWeaponData pwd, Player player) {
      pwd.setCurrentWeaponId("");
      pwd.setCurrentAmmo(0);
      pwd.setReloading(false);
      if (pwd.isZoomed()) {
         (new ZoomHandler(this.plugin)).forceCloseZoom(player);
      }

   }
}
