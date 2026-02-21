package ru.shokydo.cuttguns;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BaseAnimation {
    protected final String id;
    protected final String type;
    protected final int duration;
    protected final List<AnimationFrame> frames = new ArrayList<>();

    public BaseAnimation(String id, ConfigurationSection section) {
        this.id = id;
        this.type = section.getString("type", "custom_model_data");
        this.duration = section.getInt("duration", 20);

        ConfigurationSection framesSection = section.getConfigurationSection("frames");
        if (framesSection != null) {
            for (String frameKey : framesSection.getKeys(false)) {
                ConfigurationSection frameSec = framesSection.getConfigurationSection(frameKey);
                if (frameSec != null) {
                    frames.add(new AnimationFrame(frameSec));
                }
            }
        }
    }

    public String getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public int getDuration() {
        return duration;
    }

    public List<AnimationFrame> getFrames() {
        return frames;
    }

    public int getFrameCount() {
        return frames.size();
    }
}
