package ru.shokydo.cuttweaponry;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public class ShootHandler {
   private final CuttWeaponry plugin;
   private final NamespacedKey damageAllowedKey;
   private final Map<UUID, BukkitRunnable> activeShootAnimations = new HashMap();
   private final Map<String, Double> throughBlocks = new HashMap();
   private final Map<UUID, Long> lastClickRelease = new HashMap();
   private final Map<UUID, Integer> chargeProgress = new HashMap();
   private final Map<UUID, BukkitTask> chargeTask = new HashMap();
   private final Map<UUID, Long> lastClickTime = new HashMap();
   private final Map<UUID, Long> lastShotTime = new HashMap();

   public ShootHandler(CuttWeaponry plugin) {
      this.plugin = plugin;
      this.damageAllowedKey = new NamespacedKey(plugin, "damage_allowed");
      this.reloadConfig();
   }

   private int getCurrentAmmo(Player player) {
      return this.plugin.getPlayerDataManager().getCurrentAmmo(player);
   }

   private void setCurrentAmmo(Player player, int ammo) {
      this.plugin.getPlayerDataManager().setCurrentAmmo(player, ammo);
   }

   private boolean hasAmmo(Player player) {
      return this.plugin.getPlayerDataManager().hasAmmo(player);
   }

   public void reloadConfig() {
      this.throughBlocks.clear();
      List<String> entries = this.plugin.getConfig().getStringList("through-blocks");
      Iterator var2 = entries.iterator();

      while(var2.hasNext()) {
         String entry = (String)var2.next();
         String[] parts = entry.split(":");
         if (parts.length == 2) {
            String material = parts[0].trim().toLowerCase();

            try {
               double multiplier = Double.parseDouble(parts[1].trim());
               this.throughBlocks.put(material, multiplier);
            } catch (NumberFormatException var8) {
            }
         }
      }

   }

   public void handleShoot(Player player, boolean isHeld) {
      CuttWeaponry var10000 = this.plugin;
      String var10001 = player.getName();
      var10000.debug("Handling shoot for " + var10001 + " (held: " + isHeld + ")");
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      Weapon weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
      var10000 = this.plugin;
      var10001 = pwd.getCurrentWeaponId();
      var10000.debug("Current weapon ID: " + var10001);
      this.plugin.debug("Weapon object: " + (weapon != null ? "exists" : "null"));
      if (weapon == null) {
         this.plugin.debug("No weapon found in hand");
      } else if (pwd.isReloading() && !weapon.getZoomConfig().isZoomReload()) {
         this.plugin.debug("Cannot shoot while reloading (zoom reload: " + weapon.getZoomConfig().isZoomReload() + ")");
      } else if (weapon.getShootConfig().getType() == ShootType.CHARGE_AUTO && !isHeld) {
         this.plugin.debug("Cannot handle CHARGE_AUTO without holding the button");
      } else if (!this.isHoldingValidWeapon(player, pwd)) {
         this.plugin.debug("Weapon in hand is not valid");
         this.resetPlayerState(pwd, player);
      } else {
         // Check equip cooldown - cannot shoot during equip animation
         long currentTick = (long)this.plugin.getServer().getCurrentTick();
         if (currentTick < pwd.getEquipCooldownTick()) {
            this.plugin.debug("Cannot shoot during equip animation (cooldown: " + (pwd.getEquipCooldownTick() - currentTick) + " ticks)");
            return;
         }
         
         // Check reload animation - cannot shoot during reload
         if (pwd.isReloading() || currentTick < pwd.getReloadEndTick()) {
            this.plugin.debug("Cannot shoot during reload animation");
            return;
         }

         // Check zoom animation - cannot shoot during zoom in animation
         if (currentTick < pwd.getZoomEndTick()) {
            this.plugin.debug("Cannot shoot during zoom animation");
            return;
         }

         // Check zoom-exit animation - cannot shoot during zoom out animation
         if (currentTick < pwd.getZoomExitEndTick()) {
            this.plugin.debug("Cannot shoot during zoom-exit animation");
            return;
         }

         this.plugin.debug("Weapon type: " + String.valueOf(weapon.getShootConfig().getType()));
         if (weapon.getShootConfig().getType() == ShootType.MULTI) {
            if (isHeld) {
               this.plugin.debug("MULTI shoot type, but button is held (should not happen)");
               return;
            }

            this.plugin.debug("Handling MULTI shoot");
            this.playShootAnimation(player, weapon);
            this.handleMultiShoot(player, weapon, pwd);
         } else if (weapon.getShootConfig().getType() != ShootType.SOLO && weapon.getShootConfig().getType() != ShootType.CHARGE_SOLO) {
            if (weapon.getShootConfig().getType() == ShootType.AUTO) {
               if (isHeld) {
                  this.plugin.debug("AUTO shoot type, but button is held (should not happen for single shot)");
                  return;
               }

               if (!this.hasAmmo(player)) {
                  this.plugin.debug("No ammo left, cannot fire AUTO shot");
                  return;
               }

               if (currentTick - pwd.getLastShotTick() < (long)weapon.getShootConfig().getShootDelay()) {
                  this.plugin.debug("Too soon to shoot again (cooldown)");
                  return;
               }

               this.plugin.debug("Handling AUTO shoot");
               this.handleSingleShoot(player, weapon, pwd);
            } else if (weapon.getShootConfig().getType() == ShootType.CHARGE_AUTO) {
               this.plugin.debug("Handling CHARGE_AUTO shoot");
               this.handleChargeWeapon(player, weapon, pwd, isHeld);
            }
         } else {
            if (isHeld) {
               this.plugin.debug("SOLO/CHARGE_SOLO shoot type, but button is held (should not happen)");
               return;
            }

            this.plugin.debug("Handling SOLO/CHARGE_SOLO shoot");
            this.playShootAnimation(player, weapon);
            this.handleSingleShoot(player, weapon, pwd);
         }

      }
   }

   private void handleChargeWeapon(Player player, Weapon weapon, PlayerWeaponData pwd, boolean isHeld) {
      Weapon.ShootConfig shootConfig = weapon.getShootConfig();
      int chargeSize = shootConfig.getChargeSize();
      int chargePerTick = shootConfig.getChargePerTick();
      int chargeDelayToDecay = shootConfig.getChargeDelayToDecay();
      int chargeDecayPerTick = shootConfig.getChargeDecayPerTick();
      boolean autoShoot = shootConfig.isAutoShoot();
      ShootType type = shootConfig.getType();
      this.plugin.debug("=== CHARGE WEAPON ===");
      CuttWeaponry var10000 = this.plugin;
      String var10001 = player.getName();
      var10000.debug("Player: " + var10001 + ", isHeld: " + isHeld);
      var10000 = this.plugin;
      int var15 = pwd.getChargeLevel();
      var10000.debug("Current charge: " + var15 + "/" + chargeSize);
      this.plugin.debug("autoShoot: " + autoShoot + ", type: " + String.valueOf(type));
      if (pwd.getChargeTask() != null) {
         pwd.getChargeTask().cancel();
         pwd.setChargeTask((BukkitTask)null);
      }

      if (pwd.getChargeLevel() >= chargeSize) {
         this.plugin.debug("Charge full");
         long currentTick;
         if (type == ShootType.CHARGE_AUTO || type == ShootType.CHARGE_SOLO && autoShoot || type == ShootType.CHARGE_MULTI && autoShoot) {
            this.plugin.debug("Firing AUTO shot (charge full)");
            if (!this.hasAmmo(player)) {
               this.plugin.debug("No ammo left");
               pwd.setChargeLevel(0);
               this.startChargeDecayDelayed(player, weapon, pwd, chargeDelayToDecay, chargeDecayPerTick);
               return;
            } else {
               currentTick = (long)this.plugin.getServer().getCurrentTick();
               if (currentTick - pwd.getLastShotTick() < (long)weapon.getShootConfig().getShootDelay()) {
                  this.plugin.debug("Too soon (shoot-delay)");
                  return;
               } else {
                  if (type == ShootType.CHARGE_MULTI) {
                     this.handleMultiShoot(player, weapon, pwd);
                  } else {
                     this.handleSingleShoot(player, weapon, pwd);
                  }

                  this.plugin.debug("Charge remains full for next shot");
                  this.startChargeDecayDelayed(player, weapon, pwd, chargeDelayToDecay, chargeDecayPerTick);
                  return;
               }
            }
         }

         if (type == ShootType.CHARGE_SOLO && !autoShoot) {
            this.plugin.debug("CHARGE_SOLO: Full charge, firing single shot");
            if (!this.hasAmmo(player)) {
               this.plugin.debug("No ammo left");
               pwd.setChargeLevel(0);
               this.startChargeDecayDelayed(player, weapon, pwd, chargeDelayToDecay, chargeDecayPerTick);
               return;
            }

            currentTick = (long)this.plugin.getServer().getCurrentTick();
            if (currentTick - pwd.getLastShotTick() < (long)weapon.getShootConfig().getShootDelay()) {
               this.plugin.debug("Too soon (shoot-delay)");
               return;
            }

            this.handleSingleShoot(player, weapon, pwd);
            pwd.setChargeLevel(0);
            this.plugin.debug("Charge reset to 0 after shot");
            return;
         }

         if (type == ShootType.CHARGE_MULTI && !autoShoot) {
            this.plugin.debug("CHARGE_MULTI: Full charge, firing multi shot");
            if (!this.hasAmmo(player)) {
               this.plugin.debug("No ammo left");
               pwd.setChargeLevel(0);
               this.startChargeDecayDelayed(player, weapon, pwd, chargeDelayToDecay, chargeDecayPerTick);
               return;
            }

            currentTick = (long)this.plugin.getServer().getCurrentTick();
            if (currentTick - pwd.getLastShotTick() < (long)weapon.getShootConfig().getShootDelay()) {
               this.plugin.debug("Too soon (shoot-delay)");
               return;
            }

            this.handleMultiShoot(player, weapon, pwd);
            pwd.setChargeLevel(0);
            this.plugin.debug("Charge reset to 0 after multi shot");
            return;
         }
      }

      this.plugin.debug("Adding charge");
      int newCharge = Math.min(chargeSize, pwd.getChargeLevel() + chargePerTick);
      pwd.setChargeLevel(newCharge);
      this.spawnChargeEffects(player, weapon, newCharge);
      this.startChargeDecayDelayed(player, weapon, pwd, chargeDelayToDecay, chargeDecayPerTick);
   }

   private void startChargeDecayDelayed(final Player player, Weapon weapon, final PlayerWeaponData pwd, final int chargeDelayToDecay, int chargeDecayPerTick) {
      if (pwd.getChargeTask() != null) {
         pwd.getChargeTask().cancel();
      }

      final long startTick = (long)this.plugin.getServer().getCurrentTick();
      final long lastShotTickAtStart = pwd.getLastShotTick();
      final int chargeAtStart = pwd.getChargeLevel();
      BukkitTask decayTask = (new BukkitRunnable() {
         public void run() {
            if (player.isOnline() && ShootHandler.this.isHoldingValidWeapon(player, pwd)) {
               long currentTick = (long)ShootHandler.this.plugin.getServer().getCurrentTick();
               long ticksPassed = currentTick - startTick;
               if (pwd.getLastShotTick() == lastShotTickAtStart && pwd.getChargeLevel() == chargeAtStart) {
                  if (ticksPassed >= (long)chargeDelayToDecay) {
                     ShootHandler.this.plugin.debug("Decay timeout - resetting charge to 0");
                     pwd.setChargeLevel(0);
                     this.cancel();
                  }

               } else {
                  ShootHandler.this.plugin.debug("Shot/charge detected, canceling decay");
                  this.cancel();
               }
            } else {
               pwd.setChargeLevel(0);
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
      pwd.setChargeTask(decayTask);
   }

   private void fireChargedShot(Player player, Weapon weapon, PlayerWeaponData pwd) {
      this.plugin.debug("Firing charged shot");
      Weapon.ShootConfig shootConfig = weapon.getShootConfig();
      AmmoType ammo = this.getSelectedAmmo(player, pwd, weapon);
      if (ammo == null) {
         this.plugin.debug("No ammo selected");
      } else {
         if (shootConfig.getType() == ShootType.CHARGE_MULTI) {
            this.plugin.debug("Firing CHARGE_MULTI shot");
            this.fireMultiChargeShot(player, weapon, pwd, ammo);
         } else {
            this.plugin.debug("Firing single charged shot");
            this.fireSingleShoot(player, weapon, pwd, ammo);
         }

      }
   }

   private void fireAutoChargeShot(final Player player, final Weapon weapon, final PlayerWeaponData pwd, final AmmoType ammo) {
      if (!this.hasAmmo(player)) {
         this.plugin.debug("No ammo left, cannot fire auto charge shot");
      } else {
         CuttWeaponry var10000 = this.plugin;
         int var10001 = this.getCurrentAmmo(player);
         var10000.debug("Firing auto charge shot (ammo: " + var10001 + ")");
         pwd.setLastShotTick((long)this.plugin.getServer().getCurrentTick());
         this.setCurrentAmmo(player, this.getCurrentAmmo(player) - 1);
         this.playShootSound(player, weapon);
         Vector direction = player.getEyeLocation().getDirection();
         Location start = player.getEyeLocation().clone().add(direction.clone().multiply(0.3));
         Location impact = start.clone().add(direction.clone().multiply(ammo.getMaxRange()));
         this.spawnTraceParticles(player, ammo, direction, ammo.getMaxRange(), start, impact);
         this.fireSingleShot(player, weapon, pwd, ammo);
         (new BukkitRunnable() {
            public void run() {
               if (player.isOnline() && ShootHandler.this.isHoldingValidWeapon(player, pwd) && ShootHandler.this.hasAmmo(player) && !pwd.isReloading()) {
                  ShootHandler.this.plugin.debug("Auto fire tick (ammo: " + ShootHandler.this.getCurrentAmmo(player) + ")");
                  pwd.setLastShotTick((long)ShootHandler.this.plugin.getServer().getCurrentTick());
                  ShootHandler.this.setCurrentAmmo(player, ShootHandler.this.getCurrentAmmo(player) - 1);
                  ShootHandler.this.playShootSound(player, weapon);
                  Vector direction = player.getEyeLocation().getDirection();
                  Location start = player.getEyeLocation().clone().add(direction.clone().multiply(0.3));
                  Location impact = start.clone().add(direction.clone().multiply(ammo.getMaxRange()));
                  ShootHandler.this.spawnTraceParticles(player, ammo, direction, ammo.getMaxRange(), start, impact);
                  ShootHandler.this.fireSingleShot(player, weapon, pwd, ammo);
               } else {
                  ShootHandler.this.plugin.debug("Stopping auto fire (player offline, weapon invalid, no ammo, or reloading)");
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, (long)weapon.getShootConfig().getShootDelay(), (long)weapon.getShootConfig().getChargeShootDelay());
      }
   }

   private void fireMultiChargeShot(final Player player, final Weapon weapon, final PlayerWeaponData pwd, final AmmoType ammo) {
      if (pwd.isReloading()) {
         this.plugin.debug("Cannot fire multi charge shot while reloading");
      } else {
         final int shotsToFire = Math.min(weapon.getShootConfig().getMultiShots(), this.getCurrentAmmo(player));
         if (shotsToFire <= 0) {
            this.plugin.debug("No ammo to fire multi charge shot");
         } else {
            this.plugin.debug("Firing multi charge shot (" + shotsToFire + " shots)");
            pwd.setLastShotTick((long)this.plugin.getServer().getCurrentTick());
            this.setCurrentAmmo(player, this.getCurrentAmmo(player) - shotsToFire);
            this.playShootSound(player, weapon);
            Map<String, Modifier.ModifierEffect> activeModifiers = this.plugin.getModifierManager().getActiveModifiersOnWeapon(player);
            this.plugin.debug("=== MULTI CHARGE SHOOT MODIFIERS DEBUG ===");
            CuttWeaponry var10000 = this.plugin;
            String var10001 = player.getName();
            var10000.debug("Player: " + var10001 + ", Weapon: " + weapon.getId());
            double baseRecoil = ammo.getRecoil() * weapon.getShootMultiplierConfig().getRecoil();
            final double recoilWithModifiers = this.plugin.getModifierManager().applyModifiers(baseRecoil, activeModifiers, "recoil");
            this.plugin.debug("Base recoil (ammo * weapon): " + baseRecoil + ", Final recoil with modifiers: " + recoilWithModifiers);
            this.plugin.debug("=== END MULTI CHARGE SHOOT MODIFIERS DEBUG ===");

            for(int shotIndex = 0; shotIndex < shotsToFire; ++shotIndex) {
               final int currentShot = shotIndex;
               (new BukkitRunnable() {
                  public void run() {
                     if (player.isOnline() && ShootHandler.this.isHoldingValidWeapon(player, pwd) && !pwd.isReloading()) {
                        int var10001 = currentShot + 1;
                        ShootHandler.this.plugin.debug("Firing shot " + var10001 + "/" + shotsToFire);
                        Vector direction = player.getEyeLocation().getDirection();
                        Location start = player.getEyeLocation().clone().add(direction.clone().multiply(0.3));
                        Location impact = start.clone().add(direction.clone().multiply(ammo.getMaxRange()));
                        ShootHandler.this.spawnTraceParticles(player, ammo, direction, ammo.getMaxRange(), start, impact);
                        ShootHandler.this.fireSingleShot(player, weapon, pwd, ammo);
                        if (currentShot == shotsToFire - 1) {
                           ShootHandler.this.applyRecoil(player, recoilWithModifiers);
                        }

                     } else {
                        ShootHandler.this.plugin.debug("Cannot fire shot " + (currentShot + 1) + " (player offline, weapon invalid, or reloading)");
                     }
                  }
               }).runTaskLater(this.plugin, (long)(currentShot * weapon.getShootConfig().getMultiDelay()));
            }

         }
      }
   }

   private void fireSingleShoot(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo) {
      if (pwd.isReloading()) {
         this.plugin.debug("Cannot fire single shot while reloading");
      } else if (!this.hasAmmo(player)) {
         this.plugin.debug("No ammo left, cannot fire single shot");
      } else {
         CuttWeaponry var10000 = this.plugin;
         int var10001 = this.getCurrentAmmo(player);
         var10000.debug("Firing single shot (ammo: " + var10001 + ")");
         pwd.setLastShotTick((long)this.plugin.getServer().getCurrentTick());
         this.setCurrentAmmo(player, this.getCurrentAmmo(player) - 1);
         this.playShootSound(player, weapon);
         this.fireSingleShot(player, weapon, pwd, ammo);
      }
   }

   private void fireFractionShot(Player player, Weapon weapon, PlayerWeaponData pwd) {
      if (pwd.isReloading()) {
         this.plugin.debug("Cannot fire fraction shot while reloading");
      } else {
         AmmoType ammo = this.getSelectedAmmo(player, pwd, weapon);
         if (ammo == null) {
            this.plugin.debug("No ammo selected for fraction shot");
         } else if (!this.hasAmmo(player)) {
            this.plugin.debug("No ammo left for fraction shot");
         } else {
            this.setCurrentAmmo(player, this.getCurrentAmmo(player) - 1);
            this.fireSingleShot(player, weapon, pwd, ammo);
         }
      }
   }

   public void handleClick(Player player) {
      UUID uid = player.getUniqueId();
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(uid);
      this.plugin.debug("=== HANDLE CLICK ===");
      this.plugin.debug("Player: " + player.getName());
      this.plugin.debug("Is reloading: " + pwd.isReloading());
      this.plugin.debug("Current weapon ID: " + pwd.getCurrentWeaponId());
      if (!this.isHoldingValidWeapon(player, pwd)) {
         this.plugin.debug("Invalid weapon, resetting state");
         this.resetPlayerState(pwd, player);
      } else if (pwd.isReloading()) {
         this.plugin.debug("Cannot shoot while reloading");
      } else {
         // Check equip cooldown - cannot shoot during equip animation
         long currentTick = (long)this.plugin.getServer().getCurrentTick();
         if (currentTick < pwd.getEquipCooldownTick()) {
            this.plugin.debug("Cannot shoot during equip animation (cooldown: " + (pwd.getEquipCooldownTick() - currentTick) + " ticks)");
            return;
         }

         // Check zoom animation - cannot shoot during zoom in animation
         if (currentTick < pwd.getZoomEndTick()) {
            this.plugin.debug("Cannot shoot during zoom animation");
            return;
         }

         // Check zoom-exit animation - cannot shoot during zoom out animation
         if (currentTick < pwd.getZoomExitEndTick()) {
            this.plugin.debug("Cannot shoot during zoom-exit animation");
            return;
         }

         Weapon weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
         if (weapon == null) {
            this.plugin.debug("Weapon is null");
         } else {
            this.plugin.debug("Weapon: " + weapon.getId());
            this.plugin.debug("Weapon type: " + String.valueOf(weapon.getShootConfig().getType()));
            ShootType type = weapon.getShootConfig().getType();
            long now;
            if (type == ShootType.SOLO || type == ShootType.MULTI || type == ShootType.CHARGE_SOLO) {
               now = System.currentTimeMillis();
               Long lastClick = (Long)this.lastClickTime.get(uid);
               if (lastClick != null && now - lastClick < 200L && (player.isHandRaised() || player.isBlocking())) {
                  this.plugin.debug("Button held for " + player.getName() + ", ignoring click (SOLO/MULTI requires tapping)");
                  return;
               }

               this.lastClickTime.put(uid, now);
            }

            now = (long)this.plugin.getServer().getCurrentTick();
            if (now - pwd.getLastShotTick() < (long)weapon.getShootConfig().getShootDelay()) {
               this.plugin.debug("Too soon to shoot again (shoot-delay)");
            } else {
               if (type == ShootType.MULTI) {
                  this.playShootAnimation(player, weapon);
                  this.handleMultiShoot(player, weapon, pwd);
               } else if (type == ShootType.CHARGE_AUTO) {
                  this.handleChargeWeapon(player, weapon, pwd, false);
               } else if (type == ShootType.CHARGE_SOLO) {
                  this.handleChargeWeapon(player, weapon, pwd, false);
               } else if (type == ShootType.CHARGE_MULTI) {
                  this.handleChargeWeapon(player, weapon, pwd, false);
               } else if (type == ShootType.AUTO || type == ShootType.SOLO) {
                  this.playShootAnimation(player, weapon);
                  this.handleSingleShoot(player, weapon, pwd);
               }

            }
         }
      }
   }

   private void handleMultiShoot(final Player player, final Weapon weapon, final PlayerWeaponData pwd) {
      if (pwd.isReloading()) {
         this.plugin.debug("Cannot multi shoot while reloading");
      } else {
         long currentTick = (long)this.plugin.getServer().getCurrentTick();
         if (currentTick - pwd.getLastShotTick() < (long)weapon.getShootConfig().getShootDelay()) {
            this.plugin.debug("MULTI: Too soon to shoot again (shoot-delay)");
         } else {
            final int shotsToFire = Math.min(weapon.getShootConfig().getMultiShots(), this.getCurrentAmmo(player));
            if (shotsToFire <= 0) {
               this.plugin.debug("No ammo to fire multi shot");
            } else {
               this.plugin.debug("Handling multi shoot (" + shotsToFire + " shots)");
               AmmoType ammo = this.getSelectedAmmo(player, pwd, weapon);
               if (ammo == null) {
                  this.plugin.debug("No ammo selected for multi shoot");
               } else {
                  pwd.setLastShotTick(currentTick);
                  this.playShootSound(player, weapon);
                  Map<String, Modifier.ModifierEffect> activeModifiers = this.plugin.getModifierManager().getActiveModifiersOnWeapon(player);
                  this.plugin.debug("=== MULTI SHOOT MODIFIERS DEBUG ===");
                  CuttWeaponry var10000 = this.plugin;
                  String var10001 = player.getName();
                  var10000.debug("Player: " + var10001 + ", Weapon: " + weapon.getId());
                  double baseRecoil = ammo.getRecoil() * weapon.getShootMultiplierConfig().getRecoil();
                  final double recoilWithModifiers = this.plugin.getModifierManager().applyModifiers(baseRecoil, activeModifiers, "recoil");
                  this.plugin.debug("Base recoil (ammo * weapon): " + baseRecoil + ", Final recoil with modifiers: " + recoilWithModifiers);
                  this.plugin.debug("=== END MULTI SHOOT MODIFIERS DEBUG ===");

                  for(int shotIndex = 0; shotIndex < shotsToFire; ++shotIndex) {
                     final int currentShot = shotIndex;
                     (new BukkitRunnable() {
                        public void run() {
                           if (player.isOnline() && ShootHandler.this.isHoldingValidWeapon(player, pwd)) {
                              if (!ShootHandler.this.hasAmmo(player)) {
                                 ShootHandler.this.plugin.debug("No ammo left for shot " + (currentShot + 1));
                              } else {
                                 int var10001 = currentShot + 1;
                                 ShootHandler.this.plugin.debug("Firing fraction shot " + var10001 + "/" + shotsToFire);
                                 ShootHandler.this.fireFractionShot(player, weapon, pwd);
                                 if (currentShot == shotsToFire - 1) {
                                    ShootHandler.this.applyRecoil(player, recoilWithModifiers);
                                 }

                              }
                           } else {
                              ShootHandler.this.plugin.debug("Cannot fire fraction shot " + (currentShot + 1) + " (player offline or weapon invalid)");
                           }
                        }
                     }).runTaskLater(this.plugin, (long)(currentShot * weapon.getShootConfig().getMultiDelay()));
                  }

               }
            }
         }
      }
   }

   private void handleSingleShoot(Player player, Weapon weapon, PlayerWeaponData pwd) {
      if (pwd.isReloading()) {
         this.plugin.debug("Cannot single shoot while reloading");
      } else {
         UUID uuid = player.getUniqueId();
         long currentTick = (long)this.plugin.getServer().getCurrentTick();
         long lastRelease = (Long)this.lastClickRelease.getOrDefault(uuid, 0L);
         if (currentTick - lastRelease < 2L) {
            this.plugin.debug("Too soon to shoot after release");
         } else {
            this.lastClickRelease.put(uuid, currentTick);
            AmmoType ammo = this.getSelectedAmmo(player, pwd, weapon);
            if (ammo == null) {
               this.plugin.debug("No ammo selected for single shoot");
            } else if (!this.hasAmmo(player)) {
               this.plugin.debug("No ammo left for single shoot");
            } else {
               this.plugin.debug("Handling single shoot");
               pwd.setLastShotTick(currentTick);
               this.setCurrentAmmo(player, this.getCurrentAmmo(player) - 1);
               this.fireSingleShot(player, weapon, pwd, ammo);
            }
         }
      }
   }

   private void fireSingleShot(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo) {
      CuttWeaponry var10000 = this.plugin;
      String var10001 = ammo.getId();
      var10000.debug("Firing single shot with ammo: " + var10001 + " (amount: " + ammo.getAmount() + ")");
      Vector direction = player.getEyeLocation().getDirection();
      boolean isSneaking = player.isSneaking();
      boolean isMoving = this.plugin.getMovementListener().isPlayerMoving(player.getUniqueId());
      double baseSpread;
      double baseRecoil;
      Weapon.ShootMultiplierConfig weaponMultipliers = weapon.getShootMultiplierConfig();
      if (pwd.isZoomed()) {
         baseSpread = ammo.getZoomSpread() * weaponMultipliers.getZoomSpread();
         baseRecoil = ammo.getZoomRecoil() * weaponMultipliers.getZoomRecoil();
      } else {
         baseSpread = ammo.getSpread() * weaponMultipliers.getSpread();
         baseRecoil = ammo.getRecoil() * weaponMultipliers.getRecoil();
      }

      double spreadMultiplier = 1.0;
      double recoilMultiplier = 1.0;
      if (isSneaking) {
         spreadMultiplier = ammo.getSneakSpreadMultiplier() * weaponMultipliers.getSneakSpread();
         recoilMultiplier = ammo.getSneakRecoilMultiplier() * weaponMultipliers.getSneakRecoil();
      } else if (isMoving) {
         spreadMultiplier = ammo.getWalkSpreadMultiplier() * weaponMultipliers.getWalkSpread();
         recoilMultiplier = ammo.getWalkRecoilMultiplier() * weaponMultipliers.getWalkRecoil();
      }

      double spread = baseSpread * spreadMultiplier;
      double recoil = baseRecoil * recoilMultiplier;
      Map<String, Modifier.ModifierEffect> activeModifiers = this.plugin.getModifierManager().getActiveModifiersOnWeapon(player);
      this.plugin.debug("=== MODIFIERS DEBUG ===");
      var10000 = this.plugin;
      var10001 = player.getName();
      var10000.debug("Player: " + var10001 + ", Weapon: " + weapon.getId());
      this.plugin.debug("Active modifiers count: " + activeModifiers.size());
      Iterator var21 = activeModifiers.entrySet().iterator();

      while(var21.hasNext()) {
         Map.Entry<String, Modifier.ModifierEffect> entry = (Map.Entry)var21.next();
         Modifier.ModifierEffect effect = (Modifier.ModifierEffect)entry.getValue();
         var10000 = this.plugin;
         var10001 = (String)entry.getKey();
         var10000.debug("  Modifier: " + var10001 + " -> type=" + effect.getType() + ", line=" + effect.getLine() + ", number=" + effect.getNumber());
      }

      spread = this.plugin.getModifierManager().applyModifiers(spread, activeModifiers, "spread");
      recoil = this.plugin.getModifierManager().applyModifiers(recoil, activeModifiers, "recoil");
      this.plugin.debug("FINAL spread: " + spread + ", FINAL recoil: " + recoil);
      this.plugin.debug("=== END MODIFIERS DEBUG ===");
      this.plugin.debug("Player state - Sneaking: " + isSneaking + ", Moving: " + isMoving + ", Zoomed: " + pwd.isZoomed());
      this.plugin.debug("Using spread: " + spread + " (base: " + baseSpread + " * mult: " + spreadMultiplier + ")");
      this.plugin.debug("Using recoil: " + recoil + " (base: " + baseRecoil + " * mult: " + recoilMultiplier + ")");
      double maxRange = ammo.getMaxRange();
      double spreadAngle;
      if (ammo.getAmount() <= 1) {
         if (spread > 0.0) {
            spreadAngle = Math.random() * spread * Math.PI * 2.0;
            double radius = Math.random() * spread;
            direction.add(new Vector(Math.cos(spreadAngle) * radius, (Math.random() - 0.5) * radius * 2.0, Math.sin(spreadAngle) * radius));
            direction.normalize();
         }

         Location start = player.getEyeLocation().clone().add(direction.clone().multiply(0.3));
         this.fireSingleProjectile(player, weapon, pwd, ammo, direction, start, maxRange);
      } else {
         spreadAngle = Math.toRadians(ammo.getAmountFov());

         for(int i = 0; i < ammo.getAmount(); ++i) {
            Vector shotDirection = direction.clone();
            if (i > 0) {
               double angle = Math.random() * Math.PI * 2.0;
               double pitchOffset = (Math.random() - 0.5) * spreadAngle;
               double yawOffset = (Math.random() - 0.5) * spreadAngle * 2.0;
               shotDirection.rotateAroundY(yawOffset);
               Vector cross = shotDirection.clone().crossProduct(new Vector(0, 1, 0)).normalize();
               shotDirection.rotateAroundAxis(cross, pitchOffset);
               shotDirection.normalize();
            }

            Location start = player.getEyeLocation().clone().add(shotDirection.clone().multiply(0.3));
            this.fireSingleProjectile(player, weapon, pwd, ammo, shotDirection, start, maxRange);
         }
      }

      this.applyRecoil(player, recoil);
      if (!ammo.getShootSound().isEmpty()) {
         player.playSound(player.getLocation(), ammo.getShootSound(), SoundCategory.PLAYERS, 1.0F, 1.0F);
      }

      this.plugin.getCrossbowAnimationHandler().onShoot(player);
   }

   private void fireSingleProjectile(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo, Vector direction, Location start, double maxRange) {
      this.plugin.debug("=== FIRE PROJECTILE ===");
      CuttWeaponry var10000 = this.plugin;
      double var10001 = start.getX();
      var10000.debug("Start: " + var10001 + ", " + start.getY() + ", " + start.getZ());
      var10000 = this.plugin;
      var10001 = direction.getX();
      var10000.debug("Direction: " + var10001 + ", " + direction.getY() + ", " + direction.getZ());
      this.plugin.debug("Max range: " + maxRange);
      RayTraceResult entityHit = this.rayTraceEntities(start, direction, maxRange, player);
      this.plugin.debug("Entity raytrace result: " + (entityHit != null ? "HIT" : "MISS"));
      if (entityHit != null) {
         this.plugin.debug("Hit entity: " + entityHit.getHitEntity().getType().getName());
         this.plugin.debug("Hit position: " + String.valueOf(entityHit.getHitPosition()));
      }

      Location impact = null;
      double distance = 0.0;
      boolean hitBlockFirst = false;
      double damageMultiplier = 1.0;
      boolean stoppedByBlock = false;
      Location currentStart = start.clone();
      double remainingRange = maxRange;

      double entityDistance;
      for(RayTraceResult blockHit = this.rayTraceBlocks(currentStart, direction, maxRange); blockHit != null; blockHit = this.rayTraceBlocks(currentStart, direction, remainingRange)) {
         entityDistance = blockHit.getHitPosition().distance(currentStart.toVector());
         if (entityDistance > remainingRange) {
            break;
         }

         Block block = blockHit.getHitBlock();
         if (block == null) {
            break;
         }

         String blockType = block.getType().name().toLowerCase();
         double totalDistance = maxRange - remainingRange + entityDistance;
         if (!this.throughBlocks.containsKey(blockType)) {
            stoppedByBlock = true;
            impact = blockHit.getHitPosition().toLocation(player.getWorld());
            distance = totalDistance;
            hitBlockFirst = true;
            this.plugin.debug("Hit solid block: " + blockType + " at distance " + totalDistance);
            RayTraceResult earlyEntityHit = this.rayTraceEntities(start, direction, totalDistance, player);
            if (earlyEntityHit != null && earlyEntityHit.getHitEntity() instanceof LivingEntity) {
               entityDistance = earlyEntityHit.getHitPosition().distance(start.toVector());
               if (entityDistance < totalDistance) {
                  impact = earlyEntityHit.getHitPosition().toLocation(player.getWorld());
                  distance = entityDistance;
                  hitBlockFirst = false;
                  stoppedByBlock = false;
                  this.plugin.debug("Entity is closer than block (" + entityDistance + " < " + totalDistance + "), dealing damage");
               }
            }
            break;
         }

         damageMultiplier *= (Double)this.throughBlocks.get(blockType);
         this.plugin.debug("Hit shoot-through block: " + blockType + " (multiplier: " + String.valueOf(this.throughBlocks.get(blockType)) + ")");
         currentStart = blockHit.getHitPosition().toLocation(player.getWorld()).add(direction.clone().multiply(0.1));
         remainingRange -= entityDistance;
      }

      if (!stoppedByBlock) {
         this.plugin.debug("Checking entity hit...");
         entityHit = this.rayTraceEntities(start, direction, maxRange, player);
         this.plugin.debug("Entity hit result: " + (entityHit != null ? "HIT" : "MISS"));
         if (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity) {
            entityDistance = entityHit.getHitPosition().distance(start.toVector());
            this.plugin.debug("Entity distance: " + entityDistance + " / Max range: " + maxRange);
            if (entityDistance <= maxRange) {
               impact = entityHit.getHitPosition().toLocation(player.getWorld());
               distance = entityDistance;
               hitBlockFirst = false;
               this.plugin.debug("Entity hit confirmed at distance " + entityDistance);
            }
         }

         if (impact == null) {
            this.plugin.debug("No entity hit, using max range impact");
            impact = start.clone().add(direction.clone().multiply(maxRange));
            distance = maxRange;
         }
      }

      if (distance > maxRange) {
         this.plugin.debug("Distance > maxRange, no damage");
         this.spawnTraceParticles(player, ammo, direction, maxRange, start, impact);
      } else {
         this.plugin.debug("=== CHECK DAMAGE CONDITIONS ===");
         this.plugin.debug("entityHit != null: " + (entityHit != null));
         boolean var30 = entityHit != null && entityHit.getHitEntity() instanceof LivingEntity;
         this.plugin.debug("entityHit.getHitEntity() instanceof LivingEntity: " + var30);
         this.plugin.debug("!hitBlockFirst: " + !hitBlockFirst);
         if (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity && !hitBlockFirst) {
            LivingEntity target = (LivingEntity)entityHit.getHitEntity();
            this.plugin.debug("=== HIT ENTITY ===");
            var10000 = this.plugin;
            String var31 = target.getType().getName();
            var10000.debug("Entity: " + var31 + " | Name: " + target.getCustomName());
            this.plugin.debug("Hit position: " + String.valueOf(entityHit.getHitPosition()));
            this.plugin.debug("Distance: " + distance + " / MaxRange: " + maxRange);
            this.plugin.debug("HitBlockFirst: " + hitBlockFirst);
            this.plugin.debug("DamageMultiplier: " + damageMultiplier);
            double baseDamage = ammo.getDamage() * weapon.getShootMultiplierConfig().getDamage();
            double damage = this.calculateDamage(weapon, distance, baseDamage, ammo) * damageMultiplier;
            this.plugin.debug("Base ammo damage with weapon multiplier: " + baseDamage);
            this.plugin.debug("Calculated damage (with range): " + damage);
            int ammoAmount = ammo.getAmount();
            if (ammoAmount > 1) {
               damage /= (double)ammoAmount;
               this.plugin.debug("Damage split between " + ammoAmount + " pellets: " + damage + " per pellet");
            }

            String bodyPart = this.detectBodyPart(target, entityHit.getHitPosition());
            entityDistance = this.getHitboxMultiplier(bodyPart);
            damage *= entityDistance;
            this.plugin.debug("Body part: " + bodyPart + " | Hitbox multiplier: " + entityDistance);
            this.plugin.debug("Damage after hitbox: " + damage);
            var10000 = this.plugin;
            var31 = bodyPart.toUpperCase();
            var10000.debug("[HITBOX] Hit " + var31 + " for " + damage + " damage");
            damage = this.applyDamageSettings(damage);
            this.plugin.debug("Damage after settings: " + damage);
            this.applyDamage(target, player, damage, entityHit.getHitPosition());
            this.spawnHitParticles(target, bodyPart, entityHit.getHitPosition());
            this.plugin.debug("==================");
         }

         this.spawnTraceParticles(player, ammo, direction, distance, start, impact);
      }
   }

   private void fireMultiShot(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo) {
      CuttWeaponry var10000 = this.plugin;
      String var10001 = ammo.getId();
      var10000.debug("Firing multi shot with ammo: " + var10001 + " (amount: " + ammo.getAmount() + ")");
      Vector direction = player.getEyeLocation().getDirection();
      double spreadAngle = Math.toRadians(ammo.getAmountFov());
      double maxRange = ammo.getMaxRange();

      for(int i = 0; i < ammo.getAmount(); ++i) {
         double angle = Math.random() * Math.PI * 2.0;
         double pitchOffset = (Math.random() - 0.5) * spreadAngle;
         double yawOffset = (Math.random() - 0.5) * spreadAngle * 2.0;
         Vector shotDirection = direction.clone();
         shotDirection.rotateAroundY(yawOffset);
         Vector cross = shotDirection.clone().crossProduct(new Vector(0, 1, 0)).normalize();
         shotDirection.rotateAroundAxis(cross, pitchOffset);
         shotDirection.normalize();
         Location start = player.getEyeLocation().clone().add(shotDirection.clone().multiply(0.3));
         RayTraceResult blockHit = this.rayTraceBlocks(start, shotDirection, maxRange);
         RayTraceResult entityHit = this.rayTraceEntities(start, shotDirection, maxRange, player);
         boolean hitBlockFirst = false;
         double damageMultiplier = 1.0;
         double distToBlock;
         if (blockHit != null) {
            distToBlock = blockHit.getHitPosition().distance(start.toVector());
            if (distToBlock > maxRange) {
               blockHit = null;
            }
         }

         if (entityHit != null) {
            distToBlock = entityHit.getHitPosition().distance(start.toVector());
            if (distToBlock > maxRange) {
               entityHit = null;
            }
         }

         Location impact;
         double distance;
         if (blockHit != null && entityHit != null) {
            distToBlock = blockHit.getHitPosition().distance(start.toVector());
            double distToEntity = entityHit.getHitPosition().distance(start.toVector());
            if (distToBlock < distToEntity) {
               impact = blockHit.getHitPosition().toLocation(player.getWorld());
               distance = distToBlock;
               hitBlockFirst = true;
               Block block = blockHit.getHitBlock();
               if (block != null) {
                  String blockType = block.getType().name().toLowerCase();
                  if (this.throughBlocks.containsKey(blockType)) {
                     damageMultiplier *= (Double)this.throughBlocks.get(blockType);
                     hitBlockFirst = false;
                  }
               }
            } else {
               impact = entityHit.getHitPosition().toLocation(player.getWorld());
               distance = distToEntity;
            }
         } else if (blockHit != null) {
            impact = blockHit.getHitPosition().toLocation(player.getWorld());
            distance = blockHit.getHitPosition().distance(start.toVector());
            hitBlockFirst = true;
            Block block = blockHit.getHitBlock();
            if (block != null) {
               String blockType = block.getType().name().toLowerCase();
               if (this.throughBlocks.containsKey(blockType)) {
                  damageMultiplier *= (Double)this.throughBlocks.get(blockType);
                  hitBlockFirst = false;
               }
            }
         } else if (entityHit != null) {
            impact = entityHit.getHitPosition().toLocation(player.getWorld());
            distance = entityHit.getHitPosition().distance(start.toVector());
         } else {
            impact = start.clone().add(shotDirection.clone().multiply(maxRange));
            distance = maxRange;
         }

         if (distance > maxRange) {
            this.plugin.debug("Target is out of range (" + distance + " > " + maxRange + "), no damage");
            this.spawnTraceParticles(player, ammo, shotDirection, maxRange, start, impact);
         } else {
            if (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity && !hitBlockFirst) {
               LivingEntity target = (LivingEntity)entityHit.getHitEntity();
               double baseDamage = ammo.getDamage() * weapon.getShootMultiplierConfig().getDamage();
               double damage = this.calculateDamage(weapon, distance, baseDamage, ammo) * damageMultiplier;
               this.plugin.debug("Hit entity " + target.getName() + " for " + damage + " damage at distance " + distance);
               target.damage(damage, player);
            }

            this.spawnTraceParticles(player, ammo, shotDirection, distance, start, impact);
         }
      }

   }

   private void spawnTraceParticles(Player player, AmmoType ammo, Vector direction, double trajectoryLength, Location start, Location impact) {
      this.plugin.debug("Spawning trace particles along trajectory (length: " + trajectoryLength + ")");
      Iterator var8 = ammo.getTraceParticles().iterator();

      while(var8.hasNext()) {
         AmmoType.TraceParticle particleConfig = (AmmoType.TraceParticle)var8.next();
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            double step = trajectoryLength / (double)particleConfig.getAmount();
            Particle particle = this.getValidParticle(particleConfig.getParticle());
            if (particle != null) {
               for(int i = 0; i < particleConfig.getAmount(); ++i) {
                  double distance = step * (double)i;
                  Location particleLocation = start.clone().add(direction.clone().multiply(distance + 0.3));
                  particleLocation.add(particleConfig.getOffset());

                  try {
                     Collection<Player> nearbyPlayers = (Collection)player.getWorld().getPlayers().stream().filter((pxx) -> {
                        return pxx.getLocation().distance(particleLocation) <= 50.0;
                     }).collect(Collectors.toList());
                     Iterator var18;
                     if (this.isColorParticle(particle)) {
                        var18 = particleConfig.getColors().iterator();

                        while(var18.hasNext()) {
                           String color = (String)var18.next();
                           Color colorRGB = Color.fromRGB(Integer.parseInt(color.substring(0, 2), 16), Integer.parseInt(color.substring(2, 4), 16), Integer.parseInt(color.substring(4, 6), 16));
                           Particle.DustOptions dustOptions = new Particle.DustOptions(colorRGB, particleConfig.getSize());
                           Iterator var22 = nearbyPlayers.iterator();

                           while(var22.hasNext()) {
                              Player p = (Player)var22.next();
                              p.spawnParticle(particle, particleLocation, 1, 0.0, 0.0, 0.0, 0.0, dustOptions);
                           }
                        }
                     } else {
                        var18 = nearbyPlayers.iterator();

                        while(var18.hasNext()) {
                           Player px = (Player)var18.next();
                           px.spawnParticle(particle, particleLocation, 1, 0.0, 0.0, 0.0, (double)((float)particleConfig.getSpeed()));
                        }
                     }
                  } catch (Exception var24) {
                     Logger var10000 = this.plugin.getLogger();
                     String var10001 = particleConfig.getParticle();
                     var10000.warning("Error spawning particle: " + var10001 + " - " + var24.getMessage());
                  }
               }

               if (particleConfig.getSpeed() > 0.0 && this.isColorParticle(particle)) {
                  this.createBulletTrailEffect(player, direction, trajectoryLength, start, impact, particleConfig, trajectoryLength);
               }

            }
         }, (long)particleConfig.getDelay());
      }

   }

   private Particle getValidParticle(String particleName) {
      String normalized = particleName.trim().toUpperCase();

      try {
         return Particle.valueOf(normalized);
      } catch (IllegalArgumentException var6) {
         switch (normalized) {
            case "DUST":
            case "REDSTONE":
               return Particle.valueOf("DUST");
            case "ITEM_CRACK":
               return Particle.valueOf("ITEM");
            case "BLOCK_CRACK":
            case "BLOCK_DUST":
               return Particle.valueOf("BLOCK");
            case "FIREWORKS_SPARK":
               return Particle.valueOf("FIREWORK");
            case "SMOKE":
               return Particle.valueOf("SMOKE");
            case "LAVA":
               return Particle.valueOf("LAVA");
            default:
               this.plugin.getLogger().warning("Invalid particle type: " + particleName);
               return null;
         }
      }
   }

   private boolean isColorParticle(Particle particle) {
      return particle == Particle.valueOf("DUST");
   }

   private void createBulletTrailEffect(final Player player, final Vector direction, double maxDistance, final Location start, Location impact, final AmmoType.TraceParticle particleConfig, double trajectoryLength) {
      final double actualDistance = Math.min(trajectoryLength, maxDistance);
      final int flightTicks = (int)(actualDistance / particleConfig.getSpeed());
      (new BukkitRunnable() {
         int currentTick = 0;

         public void run() {
            if (this.currentTick >= flightTicks) {
               this.cancel();
            } else {
               double distance = actualDistance * (double)this.currentTick / (double)flightTicks;
               Location bulletLocation = start.clone().add(direction.clone().multiply(distance + 0.3));
               bulletLocation.add(particleConfig.getOffset());

               try {
                  Particle particle = ShootHandler.this.getValidParticle(particleConfig.getParticle());
                  if (particle == null) {
                     return;
                  }

                  Collection<Player> nearbyPlayers = (Collection)player.getWorld().getPlayers().stream().filter((pxx) -> {
                     return pxx.getLocation().distance(bulletLocation) <= 50.0;
                  }).collect(Collectors.toList());
                  Iterator var6;
                  if (ShootHandler.this.isColorParticle(particle)) {
                     var6 = particleConfig.getColors().iterator();

                     while(var6.hasNext()) {
                        String color = (String)var6.next();
                        Color colorRGB = Color.fromRGB(Integer.parseInt(color.substring(0, 2), 16), Integer.parseInt(color.substring(2, 4), 16), Integer.parseInt(color.substring(4, 6), 16));
                        Particle.DustOptions dustOptions = new Particle.DustOptions(colorRGB, particleConfig.getSize());
                        Iterator var10 = nearbyPlayers.iterator();

                        while(var10.hasNext()) {
                           Player p = (Player)var10.next();
                           p.spawnParticle(particle, bulletLocation, 1, 0.0, 0.0, 0.0, 0.0, dustOptions);
                        }
                     }
                  } else {
                     var6 = nearbyPlayers.iterator();

                     while(var6.hasNext()) {
                        Player px = (Player)var6.next();
                        px.spawnParticle(particle, bulletLocation, 1, 0.0, 0.0, 0.0, (double)((float)particleConfig.getSpeed()));
                     }
                  }
               } catch (Exception var12) {
                  ShootHandler.this.plugin.getLogger().warning("Invalid particle type: " + particleConfig.getParticle());
               }

               ++this.currentTick;
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void spawnChargeEffects(Player player, Weapon weapon, int progress) {
      this.plugin.debug("Spawning charge effects (progress: " + progress + ")");
      Iterator var4 = weapon.getShootConfig().getChargeEffects().iterator();

      while(true) {
         Weapon.ChargeEffect effect;
         do {
            do {
               if (!var4.hasNext()) {
                  return;
               }

               effect = (Weapon.ChargeEffect)var4.next();
            } while(progress < effect.getMinCharge());
         } while(progress > effect.getMaxCharge());

         Location start = player.getEyeLocation();
         Vector direction = start.getDirection().normalize();
         double lineLength = effect.getLength();
         if (lineLength <= 0.0) {
            lineLength = 1.0;
         }

         int totalParticles = effect.getAmount();
         if (totalParticles < 1) {
            totalParticles = 1;
         }

         label61:
         for(int i = 0; i < totalParticles; ++i) {
            double distanceAlongLine = (double)i / (double)(totalParticles - 1) * lineLength;
            Location point = start.clone().add(direction.clone().multiply(distanceAlongLine));
            point.add(effect.getOffset());
            double offsetX = (Math.random() - 0.5) * (double)effect.getSize();
            double offsetY = (Math.random() - 0.5) * (double)effect.getSize();
            double offsetZ = (Math.random() - 0.5) * (double)effect.getSize();
            Location particleLoc = point.clone().add(offsetX, offsetY, offsetZ);

            try {
               Particle particle = Particle.valueOf(effect.getParticle().toUpperCase());
               Iterator var23 = effect.getColors().iterator();

               while(true) {
                  while(true) {
                     if (!var23.hasNext()) {
                        continue label61;
                     }

                     String color = (String)var23.next();
                     if (!"REDSTONE".equalsIgnoreCase(particle.name()) && !"DUST".equalsIgnoreCase(particle.name())) {
                        player.spawnParticle(particle, particleLoc, 1, 0.0, 0.0, 0.0, 0.0, (Object)null, true);
                     } else {
                        float r = (float)Integer.parseInt(color.substring(0, 2), 16) / 255.0F;
                        float g = (float)Integer.parseInt(color.substring(2, 4), 16) / 255.0F;
                        float b = (float)Integer.parseInt(color.substring(4, 6), 16) / 255.0F;
                        player.spawnParticle(particle, particleLoc, 1, (double)r, (double)g, (double)b, 0.0, (Object)null, true);
                     }
                  }
               }
            } catch (IllegalArgumentException var28) {
            }
         }
      }
   }

   private void playShootSound(Player player, Weapon weapon) {
      this.plugin.debug("Playing shoot sound");
      String sound = "minecraft:entity.generic.explode";
      if (weapon.getShootConfig().getType() == ShootType.FRACTION) {
         sound = "minecraft:entity.snowball.throw";
      }

      player.playSound(player.getLocation(), sound, SoundCategory.PLAYERS, 1.0F, 1.0F);
   }

   private AmmoType getSelectedAmmo(Player player, PlayerWeaponData pwd, Weapon weapon) {
      this.plugin.debug("Getting selected ammo for weapon: " + weapon.getId());

      // Get weapon UUID from player's main hand item
      ItemStack weaponItem = player.getInventory().getItemInMainHand();
      String weaponUuid = null;
      if (weaponItem != null && weaponItem.hasItemMeta()) {
         NamespacedKey uuidKey = new NamespacedKey(this.plugin, "gun_uuid");
         weaponUuid = weaponItem.getItemMeta().getPersistentDataContainer().get(uuidKey, PersistentDataType.STRING);
      }
      
      // Try to get player's selected ammo type (using weapon UUID if available)
      String selectedAmmoId = weaponUuid != null ? 
         this.plugin.getPlayerDataManager().getSelectedAmmoTypeForWeapon(player, weaponUuid) :
         this.plugin.getPlayerDataManager().getSelectedAmmoType(player, weapon.getId());
      this.plugin.debug("Player selected ammo: " + selectedAmmoId + " (weaponUuid: " + weaponUuid + ")");

      if (selectedAmmoId != null && weapon.isAmmoTypeValid(selectedAmmoId)) {
         AmmoType selectedAmmo = this.plugin.getWeaponManager().getAmmoType(selectedAmmoId);
         if (selectedAmmo != null) {
            this.plugin.debug("Using selected ammo: " + selectedAmmoId);
            return selectedAmmo;
         }
      }

      // Fallback to first available ammo type
      Iterator var3 = weapon.getAmmoConfig().getAmmoTypes().iterator();

      AmmoType ammo;
      do {
         if (!var3.hasNext()) {
            return null;
         }

         String ammoType = (String)var3.next();
         ammo = this.plugin.getWeaponManager().getAmmoType(ammoType);
      } while(ammo == null);

      this.plugin.debug("Using default ammo: " + ammo.getId());
      return ammo;
   }

   private boolean isHoldingValidWeapon(Player player, PlayerWeaponData pwd) {
      this.plugin.debug("Checking if holding valid weapon (Disguise-compatible)");
      if (pwd.getCurrentWeaponId() == null || pwd.getCurrentWeaponId().isEmpty()) {
         this.plugin.debug("No weapon ID set");
         return false;
      } else {
         // Check if weapon exists (works with BetterModel Disguise - item in hand may be disguised)
         Weapon weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
         if (weapon == null) {
            this.plugin.debug("Weapon not found: " + pwd.getCurrentWeaponId());
            return false;
         }
         this.plugin.debug("Valid weapon: " + pwd.getCurrentWeaponId());
         return true;
      }
   }

   private void resetPlayerState(PlayerWeaponData pwd, Player player) {
      this.plugin.debug("Resetting player state");
      pwd.setCurrentWeaponId("");
      pwd.setReloading(false);
      if (pwd.isZoomed()) {
         (new ZoomHandler(this.plugin)).forceCloseZoom(player);
      }

   }

   private double calculateDamage(Weapon weapon, double distance, double baseDamage, AmmoType ammo) {
      this.plugin.debug("Calculating damage (distance: " + distance + ", base: " + baseDamage + ")");
      List<AmmoType.DebuffRange> debuffRanges = ammo.getDebuffRanges();
      debuffRanges.sort(Comparator.comparingDouble(AmmoType.DebuffRange::getRange));
      double damageMultiplier = 1.0;
      boolean found = false;
      Iterator var11 = debuffRanges.iterator();

      while(var11.hasNext()) {
         AmmoType.DebuffRange debuff = (AmmoType.DebuffRange)var11.next();
         if (distance <= debuff.getRange()) {
            damageMultiplier = debuff.getMultiplier();
            this.plugin.debug("Applied damage debuff: " + damageMultiplier + " at range " + debuff.getRange());
            found = true;
            break;
         }
      }

      if (!found && !debuffRanges.isEmpty()) {
         damageMultiplier = ((AmmoType.DebuffRange)debuffRanges.get(debuffRanges.size() - 1)).getMultiplier();
         this.plugin.debug("Using last damage debuff: " + damageMultiplier);
      }

      double damage = baseDamage * damageMultiplier;
      this.plugin.debug("Calculated damage: " + damage + " (base: " + baseDamage + " * multiplier: " + damageMultiplier + ")");
      return damage;
   }

   private void applyRecoil(Player player, double recoil) {
      this.plugin.debug("Applying recoil (" + recoil + ")");
      Location loc = player.getLocation().clone();
      float currentPitch = loc.getPitch();
      float currentYaw = loc.getYaw();
      double vertical = -recoil * 8.0;
      double horizontal = (Math.random() - 0.5) * recoil * 4.0;
      float newPitch = currentPitch + (float)vertical;
      float newYaw = currentYaw + (float)horizontal;
      newPitch = Math.max(-90.0F, Math.min(90.0F, newPitch));
      loc.setPitch(newPitch);
      loc.setYaw(newYaw);
      player.teleport(loc, TeleportCause.PLUGIN);
   }

   private RayTraceResult rayTraceBlocks(Location start, Vector direction, double maxDistance) {
      try {
         return start.getWorld().rayTraceBlocks(start, direction, maxDistance, FluidCollisionMode.NEVER, true);
      } catch (NoSuchFieldError | NoSuchMethodError var6) {
         return start.getWorld().rayTraceBlocks(start, direction, maxDistance);
      }
   }

   private RayTraceResult rayTraceEntities(Location start, Vector direction, double maxDistance, Player exclude) {
      CuttWeaponry var10000 = this.plugin;
      double var10001 = start.getX();
      var10000.debug("RayTraceEntities: start=" + var10001 + "," + start.getY() + "," + start.getZ());
      var10000 = this.plugin;
      var10001 = direction.getX();
      var10000.debug("RayTraceEntities: direction=" + var10001 + "," + direction.getY() + "," + direction.getZ());
      this.plugin.debug("RayTraceEntities: maxDistance=" + maxDistance);
      this.plugin.debug("RayTraceEntities: exclude=" + exclude.getName());

      try {
         RayTraceResult result = start.getWorld().rayTraceEntities(start, direction, maxDistance, 0.0, (entity) -> {
            return entity != exclude && entity instanceof LivingEntity;
         });
         this.plugin.debug("RayTraceEntities result: " + (result != null ? "HIT" : "MISS"));
         return result;
      } catch (NoSuchFieldError | NoSuchMethodError var8) {
         RayTraceResult result = start.getWorld().rayTraceEntities(start, direction, maxDistance, (entity) -> {
            return entity != exclude && entity instanceof LivingEntity;
         });
         this.plugin.debug("RayTraceEntities result (fallback): " + (result != null ? "HIT" : "MISS"));
         return result;
      }
   }

   private void playShootAnimation(final Player player, Weapon weapon) {
      this.plugin.debug("=== playShootAnimation called for " + player.getName() + " ===");

      // Check if player has ammo - don't play animation if no ammo
      if (!this.hasAmmo(player)) {
         this.plugin.debug("No ammo left, skipping shoot animation");
         return;
      }

      // Block shoot animation during other animations (except walk)
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      if (pwd.isReloading() || pwd.isEquipping() || pwd.isZooming() || pwd.isZoomExiting()) {
         this.plugin.debug("Cannot play shoot animation during reload/equip/zoom animation");
         return;
      }

      // Stop walk animation if running
      if (pwd.isWalking()) {
         this.plugin.debug("Stopping walk animation for shoot");
         this.plugin.getMovementListener().stopWalkAnimation(player.getUniqueId());
      }

      String shootAnimId = weapon.getAnimationConfig().getShoot();
      this.plugin.debug("Shoot animation ID from config: " + shootAnimId);

      if (shootAnimId != null && !shootAnimId.isEmpty()) {
         final ShootAnimation anim = this.plugin.getWeaponManager().getShootAnimation(shootAnimId);
         this.plugin.debug("Shoot animation found: " + (anim != null));

         if (anim != null && !anim.getFrames().isEmpty()) {
            this.plugin.debug("Shoot animation has " + anim.getFrames().size() + " frames");

            int baseCMD = weapon.getCustomModelData();
            Integer zoomCMD = weapon.getZoomCustomModelData();
            boolean isZoomed = pwd != null && pwd.isZoomed();

            // Get current hand and apply visual preset from NBT first
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand != null && hand.hasItemMeta()) {
               ItemMeta meta = hand.getItemMeta();
               NamespacedKey presetKey = new NamespacedKey(this.plugin, "visual_preset");
               if (meta.getPersistentDataContainer().has(presetKey, PersistentDataType.STRING)) {
                  String presetId = meta.getPersistentDataContainer().get(presetKey, PersistentDataType.STRING);
                  this.plugin.debug("playShootAnimation: re-applying visual preset " + presetId + " before animation");
                  Map<String, String> modifiers = new HashMap();
                  for (NamespacedKey k : meta.getPersistentDataContainer().getKeys()) {
                     if (k.getKey().startsWith("modifier_")) {
                        String value = meta.getPersistentDataContainer().get(k, PersistentDataType.STRING);
                        modifiers.put(k.getKey().replace("modifier_", ""), value);
                     }
                  }
                  this.plugin.getModifierManager().applyVisualPreset(player, weapon.getId(), modifiers);
                  // Re-get hand after applying preset
                  hand = player.getInventory().getItemInMainHand();
               } else {
                  // No visual preset - restore base weapon state from config
                  this.plugin.debug("playShootAnimation: no visual preset, restoring base weapon state");
                  if (!hand.getType().equals(weapon.getMaterial())) {
                     hand.setType(weapon.getMaterial());
                  }
                  meta.setCustomModelData(weapon.getCustomModelData());
                  hand.setItemMeta(meta);
                  // Re-get hand after restoring
                  hand = player.getInventory().getItemInMainHand();
               }
            }
            
            // Save CURRENT weapon state (including visual preset from modifiers)
            final Material currentMaterial = hand != null ? hand.getType() : Material.WOODEN_SWORD;
            final int currentCMD = (hand != null && hand.hasItemMeta() && hand.getItemMeta().hasCustomModelData()) ? hand.getItemMeta().getCustomModelData() : baseCMD;
            final int originalCustomModelData = isZoomed && zoomCMD != null ? zoomCMD : currentCMD;
            this.plugin.debug("Current weapon state (with modifiers): material=" + currentMaterial + ", CMD=" + currentCMD + ", originalCMD=" + originalCustomModelData);

            // Get current hand state for animation comparison
            final ItemStack originalHand = hand != null ? hand.clone() : null;
            this.plugin.debug("Current hand state: material=" + currentMaterial + ", CMD=" + currentCMD);
            
            BukkitRunnable prevAnim = (BukkitRunnable)this.activeShootAnimations.get(player.getUniqueId());
            if (prevAnim != null) {
               this.plugin.debug("Cancelling previous shoot animation");
               prevAnim.cancel();
               this.activeShootAnimations.remove(player.getUniqueId());
            }

            BukkitRunnable animTask = new BukkitRunnable() {
               int frameIndex = 0;
               int tickCounter = 0;
               final int totalFrames = anim.getFrames().size();
               // Reference to original weapon state (with visual modifiers)
               final Material originalMaterial = currentMaterial;
               final int originalCustomModelDataRef = originalCustomModelData;

               {
                  ShootHandler.this.plugin.debug("Starting shoot animation task: " + totalFrames + " frames");
               }

               public void run() {
                  ShootHandler.this.plugin.debug("Shoot animation tick: frame=" + frameIndex + "/" + totalFrames);

                  // Check if player still has item in hand
                  ItemStack currentHand = player.getInventory().getItemInMainHand();
                  if (currentHand == null || !currentHand.hasItemMeta()) {
                     ShootHandler.this.plugin.debug("Shoot animation cancelled: no item in hand");
                     this.resetModel();
                     this.cancel();
                     ShootHandler.this.activeShootAnimations.remove(player.getUniqueId());
                     return;
                  }
                  
                  // Check if player switched weapon by UUID
                  String currentWeaponUuid = ShootHandler.this.plugin.getPlayerDataManager().getItemUuid(currentHand);
                  String originalWeaponUuid = ShootHandler.this.plugin.getPlayerDataManager().getItemUuid(originalHand);
                  if (originalWeaponUuid != null && !originalWeaponUuid.equals(currentWeaponUuid)) {
                     ShootHandler.this.plugin.debug("Shoot animation cancelled: weapon UUID changed from " + originalWeaponUuid + " to " + currentWeaponUuid);
                     this.resetModel();
                     this.cancel();
                     ShootHandler.this.activeShootAnimations.remove(player.getUniqueId());
                     return;
                  }
                  
                  // Check if player switched weapon by ID
                  PlayerWeaponData pwd = ShootHandler.this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
                  if (pwd == null || pwd.getCurrentWeaponId() == null || pwd.getCurrentWeaponId().isEmpty()) {
                     ShootHandler.this.plugin.debug("Shoot animation cancelled: no weapon ID");
                     this.resetModel();
                     this.cancel();
                     ShootHandler.this.activeShootAnimations.remove(player.getUniqueId());
                     return;
                  }

                  if (this.frameIndex >= this.totalFrames) {
                     ShootHandler.this.plugin.debug("Shoot animation complete: resetting model");
                     this.resetModel();
                     this.cancel();
                     ShootHandler.this.activeShootAnimations.remove(player.getUniqueId());
                  } else {
                     try {
                        AnimationFrame frame = (AnimationFrame)anim.getFrames().get(this.frameIndex);
                        ShootHandler.this.plugin.debug("Playing shoot frame " + this.frameIndex + "/" + this.totalFrames + ": material=" + frame.getMaterial() + ", CMD=" + frame.getCustomModelData());

                        // Update material if specified in frame
                        if (frame.getMaterial() != null && !currentHand.getType().equals(frame.getMaterial())) {
                           currentHand.setType(frame.getMaterial());
                           ShootHandler.this.plugin.debug("Changed material to " + frame.getMaterial());
                        }

                        ItemMeta currentMeta = currentHand.getItemMeta();
                        currentMeta.setCustomModelData(frame.getCustomModelData());
                        currentHand.setItemMeta(currentMeta);
                        player.getInventory().setItemInMainHand(currentHand);
                        ++this.tickCounter;
                        if (this.tickCounter >= frame.getDuration()) {
                           ++this.frameIndex;
                           this.tickCounter = 0;
                        }
                     } catch (Exception var4) {
                        ShootHandler.this.plugin.debug("Error updating shoot animation: " + var4.getMessage());
                        this.resetModel();
                        this.cancel();
                        ShootHandler.this.activeShootAnimations.remove(player.getUniqueId());
                     }
                  }
               }

               private void resetModel() {
                  if (player.isOnline()) {
                     ItemStack currentHand = player.getInventory().getItemInMainHand();
                     if (currentHand != null && currentHand.hasItemMeta()) {
                        ItemMeta currentMeta = currentHand.getItemMeta();
                        if (currentMeta != null) {
                           int baseWeaponCMD = weapon.getCustomModelData();
                           // Apply visual preset from NBT
                           NamespacedKey presetKey = new NamespacedKey(ShootHandler.this.plugin, "visual_preset");
                           if (currentMeta.getPersistentDataContainer().has(presetKey, PersistentDataType.STRING)) {
                              String presetId = (String)currentMeta.getPersistentDataContainer().get(presetKey, PersistentDataType.STRING);
                              ShootHandler.this.plugin.debug("Reset shoot animation: found visual preset " + presetId + " in NBT");
                              // Re-apply the visual preset appearance using ModifierManager
                              Map<String, String> modifiers = new HashMap();
                              for (NamespacedKey k : currentMeta.getPersistentDataContainer().getKeys()) {
                                 if (k.getKey().startsWith("modifier_")) {
                                    String value = (String)currentMeta.getPersistentDataContainer().get(k, PersistentDataType.STRING);
                                    modifiers.put(k.getKey().replace("modifier_", ""), value);
                                 }
                              }
                              ShootHandler.this.plugin.getModifierManager().applyVisualPreset(player, weapon.getId(), modifiers);
                              // Re-read the item after applying preset
                              currentHand = player.getInventory().getItemInMainHand();
                              currentMeta = currentHand.getItemMeta();
                              // If preset didn't set CMD, restore base weapon CMD
                              if (!currentMeta.hasCustomModelData() || currentMeta.getCustomModelData() == 0) {
                                 currentMeta.setCustomModelData(baseWeaponCMD);
                                 currentHand.setItemMeta(currentMeta);
                                 ShootHandler.this.plugin.debug("Reset shoot animation: restored base CMD=" + baseWeaponCMD);
                              }
                           } else {
                              // No visual preset - restore base weapon state from config
                              ShootHandler.this.plugin.debug("Reset shoot animation: no visual preset, restoring base weapon state");
                              if (!currentHand.getType().equals(weapon.getMaterial())) {
                                 currentHand.setType(weapon.getMaterial());
                              }
                              currentMeta.setCustomModelData(baseWeaponCMD);
                              currentHand.setItemMeta(currentMeta);
                           }
                           ShootHandler.this.plugin.debug("Reset shoot animation: material=" + currentHand.getType() + ", CMD=" + currentMeta.getCustomModelData());
                        }
                     }
                  }
               }
            };
            this.activeShootAnimations.put(player.getUniqueId(), animTask);
            animTask.runTaskTimer(this.plugin, 0L, 1L);
         }
      }
   }

   private double applyDamageSettings(double damage) {
      DamageConfig dmgConfig = this.plugin.getDamageConfig();
      if (!dmgConfig.isEnabled()) {
         return damage;
      } else {
         if (damage < dmgConfig.getMinDamage()) {
            damage = dmgConfig.getMinDamage();
         }

         if (damage > dmgConfig.getMaxDamage()) {
            damage = dmgConfig.getMaxDamage();
         }

         return damage;
      }
   }

   private void applyDamage(LivingEntity target, Player attacker, double damage, Vector hitPosition) {
      DamageConfig dmgConfig = this.plugin.getDamageConfig();
      this.plugin.debug("=== APPLY DAMAGE ===");
      CuttWeaponry var10000 = this.plugin;
      String var10001 = target.getType().getName();
      var10000.debug("Target: " + var10001 + " (" + target.getCustomName() + ")");
      this.plugin.debug("Target UUID: " + String.valueOf(target.getUniqueId()));
      this.plugin.debug("Attacker: " + attacker.getName());
      this.plugin.debug("Base damage: " + damage);
      var10000 = this.plugin;
      double var7 = target.getHealth();
      var10000.debug("Target health before: " + var7 + " / " + target.getMaxHealth());
      this.plugin.debug("Target isDead: " + target.isDead());
      var10000 = this.plugin;
      int var8 = target.getNoDamageTicks();
      var10000.debug("NoDamageTicks: " + var8 + " / " + target.getMaximumNoDamageTicks());
      this.plugin.debug("Invulnerable: " + target.isInvulnerable());
      target.setNoDamageTicks(0);
      this.plugin.debug("Setting damage_allowed flag on attacker");
      attacker.getPersistentDataContainer().set(this.damageAllowedKey, PersistentDataType.BOOLEAN, true);
      this.plugin.debug("Calling target.damage(" + damage + ", " + attacker.getName() + ")");
      target.damage(damage, attacker);
      attacker.getPersistentDataContainer().remove(this.damageAllowedKey);
      this.plugin.debug("Removed damage_allowed flag from attacker");
      this.plugin.debug("Target health after: " + target.getHealth());
      this.plugin.debug("==================");
   }

   private String detectBodyPart(LivingEntity entity, Vector hitPosition) {
      if (!this.plugin.getHitboxConfig().isEnabled()) {
         this.plugin.debug("Hitbox system disabled, returning torso");
         return "torso";
      } else {
         Location entityLoc = entity.getLocation();
         double relativeY = hitPosition.getY() - entityLoc.getY();
         double relativeX = hitPosition.getX() - entityLoc.getX();
         double relativeZ = hitPosition.getZ() - entityLoc.getZ();
         this.plugin.debug("=== DETECT BODY PART ===");
         CuttWeaponry var10000 = this.plugin;
         double var10001 = hitPosition.getX();
         var10000.debug("Hit position: " + var10001 + ", " + hitPosition.getY() + ", " + hitPosition.getZ());
         var10000 = this.plugin;
         var10001 = entityLoc.getX();
         var10000.debug("Entity location: " + var10001 + ", " + entityLoc.getY() + ", " + entityLoc.getZ());
         this.plugin.debug("Relative position: X=" + relativeX + ", Y=" + relativeY + ", Z=" + relativeZ);
         Map<String, HitboxConfig.Hitbox> boxes = this.plugin.getHitboxConfig().getBoxes();
         HitboxConfig.Hitbox headBox = (HitboxConfig.Hitbox)boxes.get("head");
         if (headBox != null && this.isInBox(relativeX, relativeY, relativeZ, headBox)) {
            this.plugin.debug("Hit HEAD");
            return "head";
         } else {
            HitboxConfig.Hitbox neckBox = (HitboxConfig.Hitbox)boxes.get("neck");
            if (neckBox != null && this.isInBox(relativeX, relativeY, relativeZ, neckBox)) {
               this.plugin.debug("Hit NECK");
               return "neck";
            } else {
               HitboxConfig.Hitbox torsoBox = (HitboxConfig.Hitbox)boxes.get("torso");
               if (torsoBox != null && this.isInBox(relativeX, relativeY, relativeZ, torsoBox)) {
                  this.plugin.debug("Hit TORSO");
                  return "torso";
               } else {
                  HitboxConfig.Hitbox leftArmBox = (HitboxConfig.Hitbox)boxes.get("left_arm");
                  if (leftArmBox != null && this.isInBox(relativeX, relativeY, relativeZ, leftArmBox)) {
                     this.plugin.debug("Hit LEFT ARM");
                     return "left_arm";
                  } else {
                     HitboxConfig.Hitbox rightArmBox = (HitboxConfig.Hitbox)boxes.get("right_arm");
                     if (rightArmBox != null && this.isInBox(relativeX, relativeY, relativeZ, rightArmBox)) {
                        this.plugin.debug("Hit RIGHT ARM");
                        return "right_arm";
                     } else {
                        HitboxConfig.Hitbox leftLegBox = (HitboxConfig.Hitbox)boxes.get("left_leg");
                        if (leftLegBox != null && this.isInBox(relativeX, relativeY, relativeZ, leftLegBox)) {
                           this.plugin.debug("Hit LEFT LEG");
                           return "left_leg";
                        } else {
                           HitboxConfig.Hitbox rightLegBox = (HitboxConfig.Hitbox)boxes.get("right_leg");
                           if (rightLegBox != null && this.isInBox(relativeX, relativeY, relativeZ, rightLegBox)) {
                              this.plugin.debug("Hit RIGHT LEG");
                              return "right_leg";
                           } else {
                              this.plugin.debug("No body part matched, returning TORSO");
                              return "torso";
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private boolean isInBox(double relativeX, double relativeY, double relativeZ, HitboxConfig.Hitbox box) {
      double halfWidth = box.getWidth() / 2.0;
      double halfDepth = box.getDepth() / 2.0;
      return relativeX >= box.getOffsetX() - halfWidth && relativeX <= box.getOffsetX() + halfWidth && relativeY >= box.getOffsetY() && relativeY <= box.getOffsetY() + box.getHeight() && relativeZ >= box.getOffsetZ() - halfDepth && relativeZ <= box.getOffsetZ() + halfDepth;
   }

   private double getHitboxMultiplier(String bodyPart) {
      return this.plugin.getHitboxConfig().getMultiplier(bodyPart);
   }

   private void spawnHitParticles(LivingEntity target, String bodyPart, Vector hitPosition) {
      HitboxConfig.HitParticle hitParticle = this.plugin.getHitboxConfig().getHitParticle(bodyPart);
      if (hitParticle != null && hitParticle.isEnabled()) {
         Location hitLoc = hitPosition.toLocation(target.getWorld());
         hitLoc.add(hitParticle.getOffsetX(), hitParticle.getOffsetY(), hitParticle.getOffsetZ());

         Particle particle;
         try {
            particle = Particle.valueOf(hitParticle.getParticleType());
         } catch (IllegalArgumentException var8) {
            particle = Particle.DUST;
         }

         if (particle == Particle.DUST) {
            target.getWorld().spawnParticle(Particle.DUST, hitLoc, hitParticle.getAmount(), 0.3, 0.3, 0.3, hitParticle.getSpeed(), new Particle.DustOptions(hitParticle.getColor(), (float)hitParticle.getSize()));
         } else {
            target.getWorld().spawnParticle(particle, hitLoc, hitParticle.getAmount(), 0.3, 0.3, 0.3, hitParticle.getSpeed());
         }

      } else {
         if (this.plugin.getHitboxConfig().isDebug()) {
            this.spawnHitboxDebugParticles(target, bodyPart);
         }

      }
   }

   private void spawnHitboxDebugParticles(LivingEntity target, String bodyPart) {
      Location loc = target.getLocation().clone();
      Color color;
      switch (bodyPart) {
         case "head":
            color = Color.RED;
            break;
         case "neck":
            color = Color.ORANGE;
            break;
         case "torso":
            color = Color.YELLOW;
            break;
         case "left_arm":
         case "right_arm":
            color = Color.GREEN;
            break;
         case "left_leg":
         case "right_leg":
            color = Color.BLUE;
            break;
         default:
            color = Color.WHITE;
      }

      for(int i = 0; i < 10; ++i) {
         double offsetX = (Math.random() - 0.5) * 0.5;
         double offsetY = (Math.random() - 0.5) * 0.5;
         double offsetZ = (Math.random() - 0.5) * 0.5;
         Location particleLoc = loc.clone().add(offsetX, offsetY, offsetZ);
         particleLoc.getWorld().spawnParticle(Particle.DUST, particleLoc, 1, new Particle.DustOptions(color, 1.0F));
      }

   }
}
