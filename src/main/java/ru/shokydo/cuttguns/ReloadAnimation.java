package ru.shokydo.cuttguns;

import org.bukkit.configuration.ConfigurationSection;

public class ReloadAnimation extends BaseAnimation {

    public ReloadAnimation(String id, ConfigurationSection section) {
        super(id, section);
    }

    /**
     * Возвращает среднюю длительность кадра в тиках
     * Используется для анимации перезарядки
     */
    public int getReloadTicks() {
        if (frames.isEmpty()) {
            return 1;
        }
        // Возвращаем длительность первого кадра как базовую
        return frames.get(0).getDuration();
    }
}
