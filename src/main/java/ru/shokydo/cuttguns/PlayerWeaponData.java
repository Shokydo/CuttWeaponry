package ru.shokydo.cuttguns;

import org.bukkit.scheduler.BukkitTask;
import java.util.UUID;

public class PlayerWeaponData {
    private UUID uuid;
    private String currentWeaponId;
    private int currentAmmo;
    private boolean reloading;
    private int reloadTicks;
    private boolean zoomed;
    private BukkitTask zoomEffectTask;
    private long lastShotTick;
    
    // Зарядная система
    private int chargeLevel;           // Текущий уровень заряда (0 - chargeSize)
    private boolean isCharging;        // Заряжается ли сейчас
    private long chargeReleaseTick;    // Тик когда отпущена кнопка
    private long chargeCooldownTick;   // Тик начала КД после отпускания кнопки
    private BukkitTask chargeTask;     // Задача зарядки/разрядки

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
        this.lastShotTick = 0;
    }

    // Геттеры и сеттеры
    public UUID getUuid() { return uuid; }
    public String getCurrentWeaponId() { return currentWeaponId; }
    public void setCurrentWeaponId(String currentWeaponId) { this.currentWeaponId = currentWeaponId; }
    public int getCurrentAmmo() { return currentAmmo; }
    public void setCurrentAmmo(int currentAmmo) { this.currentAmmo = currentAmmo; }
    public boolean isReloading() { return reloading; }
    public void setReloading(boolean reloading) { this.reloading = reloading; }
    public int getReloadTicks() { return reloadTicks; }
    public void setReloadTicks(int reloadTicks) { this.reloadTicks = reloadTicks; }
    public boolean isZoomed() { return zoomed; }
    public void setZoomed(boolean zoomed) { this.zoomed = zoomed; }
    public BukkitTask getZoomEffectTask() { return zoomEffectTask; }
    public void setZoomEffectTask(BukkitTask zoomEffectTask) { this.zoomEffectTask = zoomEffectTask; }
    public long getLastShotTick() { return lastShotTick; }
    public void setLastShotTick(long lastShotTick) { this.lastShotTick = lastShotTick; }
    
    // Зарядная система - геттеры и сеттеры
    public int getChargeLevel() { return chargeLevel; }
    public void setChargeLevel(int chargeLevel) { this.chargeLevel = chargeLevel; }
    public boolean isCharging() { return isCharging; }
    public void setCharging(boolean charging) { isCharging = charging; }
    public long getChargeReleaseTick() { return chargeReleaseTick; }
    public void setChargeReleaseTick(long chargeReleaseTick) { this.chargeReleaseTick = chargeReleaseTick; }
    public long getChargeCooldownTick() { return chargeCooldownTick; }
    public void setChargeCooldownTick(long chargeCooldownTick) { this.chargeCooldownTick = chargeCooldownTick; }
    public BukkitTask getChargeTask() { return chargeTask; }
    public void setChargeTask(BukkitTask chargeTask) { this.chargeTask = chargeTask; }
}