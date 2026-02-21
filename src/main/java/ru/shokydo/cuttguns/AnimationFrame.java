package ru.shokydo.cuttguns;

import org.bukkit.configuration.ConfigurationSection;

public class AnimationFrame {
    private final int customModelData;
    private final int duration;

    public AnimationFrame(ConfigurationSection section) {
        this.customModelData = section.getInt("custom_model_data", 0);
        this.duration = section.getInt("duration", 1);
    }

    public int getCustomModelData() {
        return customModelData;
    }

    public int getDuration() {
        return duration;
    }
}
