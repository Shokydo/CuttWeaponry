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
}