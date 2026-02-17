package ru.shokydo.cuttguns;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

public class ReloadAnimation {
    private final int reloadTicks;
    private final List<Integer> frames = new ArrayList<>();

    public ReloadAnimation(ConfigurationSection section) {
        this.reloadTicks = section.getInt("reload-ticks", 2);
        if (section.contains("reload-anim")) {
            for (Object obj : section.getList("reload-anim", new ArrayList<>())) {
                if (obj instanceof ConfigurationSection) {
                    ConfigurationSection frameSec = (ConfigurationSection) obj;
                    if (frameSec.contains("custom_model_data")) {
                        frames.add(frameSec.getInt("custom_model_data"));
                    }
                }
            }
        }
    }

    public int getReloadTicks() { return reloadTicks; }
    public List<Integer> getFrames() { return frames; }
}