package ru.shokydo.cuttguns;

import java.util.UUID;
import org.bukkit.scheduler.BukkitTask;

public class PlayerWeaponData {
   private UUID uuid;
   private String currentWeaponId;
   private int currentAmmo;
   private boolean reloading;
   private int reloadTicks;
   private boolean zoomed;
   private BukkitTask zoomEffectTask;
   private long lastShotTick;
   private int chargeLevel;
   private boolean isCharging;
   private long chargeReleaseTick;
   private long chargeCooldownTick;
   private BukkitTask chargeTask;
   private long previewCooldownTick;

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
      this.previewCooldownTick = 0L;
   }

   public UUID getUuid() {
      return this.uuid;
   }

   public String getCurrentWeaponId() {
      return this.currentWeaponId;
   }

   public void setCurrentWeaponId(String currentWeaponId) {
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

   public long getPreviewCooldownTick() {
      return this.previewCooldownTick;
   }

   public void setPreviewCooldownTick(long previewCooldownTick) {
      this.previewCooldownTick = previewCooldownTick;
   }
}
