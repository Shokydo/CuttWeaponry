package ru.shokydo.cuttweaponry;

import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.scheduler.BukkitTask;

public class PlayerWeaponData {
   private UUID uuid;
   private String currentWeaponId;
   private int currentAmmo;
   private boolean reloading;
   private int reloadTicks;
   private boolean zoomed;
   private boolean zooming;
   private boolean zoomExiting;
   private boolean equipping;
   private long reloadEndTick;
   private long zoomEndTick;
   private long zoomExitEndTick;
   private long equipEndTick;
   private BukkitTask zoomEffectTask;
   private long lastShotTick;
   private int chargeLevel;
   private boolean isCharging;
   private long chargeReleaseTick;
   private long chargeCooldownTick;
   private BukkitTask chargeTask;
   private long equipCooldownTick;
   
   // Walk animation state
   private Material walkOriginalMaterial;
   private int walkOriginalCMD;
   private boolean isWalking;

   public PlayerWeaponData() {
      this(UUID.randomUUID());
   }

   public PlayerWeaponData(UUID uuid) {
      this.uuid = uuid;
      this.currentWeaponId = "";
      this.currentAmmo = 0;
      this.reloading = false;
      this.reloadTicks = 0;
      this.zoomed = false;
      this.zoomEffectTask = null;
      this.lastShotTick = 0L;
      this.equipCooldownTick = 0L;
   }

   public UUID getUuid() {
      return this.uuid;
   }

   public String getCurrentWeaponId() {
      return this.currentWeaponId;
   }

   public void setCurrentWeaponId(String currentWeaponId) {
      // If weapon changed, clear walk animation state
      if (this.currentWeaponId != null && !this.currentWeaponId.equals(currentWeaponId) && this.isWalking) {
         this.walkOriginalMaterial = null;
         this.walkOriginalCMD = 0;
         this.isWalking = false;
      }
      this.currentWeaponId = currentWeaponId;
   }

   public int getCurrentAmmo() {
      return this.currentAmmo;
   }

   public void setCurrentAmmo(int currentAmmo) {
      this.currentAmmo = currentAmmo;
   }

   public boolean isReloading() {
      return this.reloading;
   }

   public void setReloading(boolean reloading) {
      this.reloading = reloading;
   }

   public int getReloadTicks() {
      return this.reloadTicks;
   }

   public void setReloadTicks(int reloadTicks) {
      this.reloadTicks = reloadTicks;
   }

   public boolean isZoomed() {
      return this.zoomed;
   }

   public void setZoomed(boolean zoomed) {
      this.zoomed = zoomed;
   }

   public boolean isZooming() {
      return this.zooming;
   }

   public void setZooming(boolean zooming) {
      this.zooming = zooming;
   }

   public boolean isZoomExiting() {
      return this.zoomExiting;
   }

   public void setZoomExiting(boolean zoomExiting) {
      this.zoomExiting = zoomExiting;
   }

   public boolean isEquipping() {
      return this.equipping;
   }

   public void setEquipping(boolean equipping) {
      this.equipping = equipping;
   }

   public long getReloadEndTick() {
      return this.reloadEndTick;
   }

   public void setReloadEndTick(long reloadEndTick) {
      this.reloadEndTick = reloadEndTick;
   }

   public long getZoomEndTick() {
      return this.zoomEndTick;
   }

   public void setZoomEndTick(long zoomEndTick) {
      this.zoomEndTick = zoomEndTick;
   }

   public long getZoomExitEndTick() {
      return this.zoomExitEndTick;
   }

   public void setZoomExitEndTick(long zoomExitEndTick) {
      this.zoomExitEndTick = zoomExitEndTick;
   }

   public long getEquipEndTick() {
      return this.equipEndTick;
   }

   public void setEquipEndTick(long equipEndTick) {
      this.equipEndTick = equipEndTick;
   }

   public BukkitTask getZoomEffectTask() {
      return this.zoomEffectTask;
   }

   public void setZoomEffectTask(BukkitTask zoomEffectTask) {
      this.zoomEffectTask = zoomEffectTask;
   }

   public long getLastShotTick() {
      return this.lastShotTick;
   }

   public void setLastShotTick(long lastShotTick) {
      this.lastShotTick = lastShotTick;
   }

   public int getChargeLevel() {
      return this.chargeLevel;
   }

   public void setChargeLevel(int chargeLevel) {
      this.chargeLevel = chargeLevel;
   }

   public boolean isCharging() {
      return this.isCharging;
   }

   public void setCharging(boolean charging) {
      this.isCharging = charging;
   }

   public long getChargeReleaseTick() {
      return this.chargeReleaseTick;
   }

   public void setChargeReleaseTick(long chargeReleaseTick) {
      this.chargeReleaseTick = chargeReleaseTick;
   }

   public long getChargeCooldownTick() {
      return this.chargeCooldownTick;
   }

   public void setChargeCooldownTick(long chargeCooldownTick) {
      this.chargeCooldownTick = chargeCooldownTick;
   }

   public BukkitTask getChargeTask() {
      return this.chargeTask;
   }

   public void setChargeTask(BukkitTask chargeTask) {
      this.chargeTask = chargeTask;
   }

   public long getEquipCooldownTick() {
      return this.equipCooldownTick;
   }

   public void setEquipCooldownTick(long equipCooldownTick) {
      this.equipCooldownTick = equipCooldownTick;
   }

   // Walk animation methods
   public Material getWalkOriginalMaterial() {
      return this.walkOriginalMaterial;
   }

   public void setWalkOriginalMaterial(Material walkOriginalMaterial) {
      this.walkOriginalMaterial = walkOriginalMaterial;
   }

   public int getWalkOriginalCMD() {
      return this.walkOriginalCMD;
   }

   public void setWalkOriginalCMD(int walkOriginalCMD) {
      this.walkOriginalCMD = walkOriginalCMD;
   }

   public boolean isWalking() {
      return this.isWalking;
   }

   public void setWalking(boolean walking) {
      this.isWalking = walking;
   }

   public void saveWalkOriginalState(Material material, int cmd) {
      this.walkOriginalMaterial = material;
      this.walkOriginalCMD = cmd;
      this.isWalking = true;
   }

   public void clearWalkOriginalState() {
      this.walkOriginalMaterial = null;
      this.walkOriginalCMD = 0;
      this.isWalking = false;
   }

   public Material getOriginalMaterial() {
      // If walking, return the material before walk animation started
      if (this.isWalking && this.walkOriginalMaterial != null) {
         return this.walkOriginalMaterial;
      }
      // Otherwise return null (animation should use current state)
      return null;
   }

   public int getOriginalCMD() {
      // If walking, return the CMD before walk animation started
      if (this.isWalking && this.walkOriginalMaterial != null) {
         return this.walkOriginalCMD;
      }
      // Otherwise return -1 (animation should use current state)
      return -1;
   }
}
