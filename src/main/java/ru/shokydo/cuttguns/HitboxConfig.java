package ru.shokydo.cuttguns;

import org.bukkit.Color;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;

public class HitboxConfig {
    private final boolean enabled;
    private final Map<String, Double> multipliers;
    private final Map<String, Hitbox> boxes;
    private final Map<String, HitParticle> hitParticles;
    private final boolean debug;

    public HitboxConfig(ConfigurationSection section) {
        if (section == null) {
            this.enabled = false;
            this.multipliers = new HashMap<>();
            this.boxes = new HashMap<>();
            this.hitParticles = new HashMap<>();
            this.debug = false;
            return;
        }

        this.enabled = section.getBoolean("enabled", true);
        this.debug = section.getBoolean("debug", false);

        // Загрузка множителей урона
        this.multipliers = new HashMap<>();
        ConfigurationSection multSection = section.getConfigurationSection("multipliers");
        if (multSection != null) {
            for (String key : multSection.getKeys(false)) {
                multipliers.put(key, multSection.getDouble(key, 1.0));
            }
        }

        // Загрузка хитбоксов
        this.boxes = new HashMap<>();
        ConfigurationSection boxesSection = section.getConfigurationSection("boxes");
        if (boxesSection != null) {
            for (String key : boxesSection.getKeys(false)) {
                ConfigurationSection boxSection = boxesSection.getConfigurationSection(key);
                if (boxSection != null) {
                    boxes.put(key, new Hitbox(boxSection));
                }
            }
        }

        // Загрузка эффектов попадания
        this.hitParticles = new HashMap<>();
        ConfigurationSection particlesSection = section.getConfigurationSection("hit-particles");
        if (particlesSection != null) {
            for (String key : particlesSection.getKeys(false)) {
                ConfigurationSection particleSection = particlesSection.getConfigurationSection(key);
                if (particleSection != null) {
                    hitParticles.put(key, new HitParticle(particleSection));
                }
            }
        }
    }

    public boolean isEnabled() { return enabled; }
    public Map<String, Double> getMultipliers() { return multipliers; }
    public Map<String, Hitbox> getBoxes() { return boxes; }
    public Map<String, HitParticle> getHitParticles() { return hitParticles; }
    public boolean isDebug() { return debug; }

    public double getMultiplier(String bodyPart) {
        return multipliers.getOrDefault(bodyPart, 1.0);
    }

    public Hitbox getBox(String bodyPart) {
        return boxes.get(bodyPart);
    }

    public HitParticle getHitParticle(String bodyPart) {
        return hitParticles.get(bodyPart);
    }

    public static class Hitbox {
        private final double width;
        private final double height;
        private final double depth;
        private final double offsetX;
        private final double offsetY;
        private final double offsetZ;

        public Hitbox(ConfigurationSection section) {
            this.width = section.getDouble("width", 0.5);
            this.height = section.getDouble("height", 0.5);
            this.depth = section.getDouble("depth", 0.5);
            this.offsetX = section.getDouble("offset-x", 0.0);
            this.offsetY = section.getDouble("offset-y", 0.0);
            this.offsetZ = section.getDouble("offset-z", 0.0);
        }

        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public double getDepth() { return depth; }
        public double getOffsetX() { return offsetX; }
        public double getOffsetY() { return offsetY; }
        public double getOffsetZ() { return offsetZ; }
    }

    public static class HitParticle {
        private final boolean enabled;
        private final String particleType;
        private final Color color;
        private final int amount;
        private final double speed;
        private final double size;
        private final double offsetX;
        private final double offsetY;
        private final double offsetZ;

        public HitParticle(ConfigurationSection section) {
            this.enabled = section.getBoolean("enabled", true);
            this.particleType = section.getString("particle", "REDSTONE");
            this.color = parseColor(section.getString("color", "255,0,0"));
            this.amount = section.getInt("amount", 10);
            this.speed = section.getDouble("speed", 0.5);
            this.size = section.getDouble("size", 1.0);
            this.offsetX = section.getDouble("offset-x", 0.0);
            this.offsetY = section.getDouble("offset-y", 0.0);
            this.offsetZ = section.getDouble("offset-z", 0.0);
        }

        private Color parseColor(String colorStr) {
            if (colorStr == null || colorStr.isEmpty()) {
                return Color.RED;
            }
            try {
                String[] parts = colorStr.split(",");
                if (parts.length >= 3) {
                    int r = Integer.parseInt(parts[0].trim());
                    int g = Integer.parseInt(parts[1].trim());
                    int b = Integer.parseInt(parts[2].trim());
                    return Color.fromRGB(r, g, b);
                }
            } catch (Exception e) {
                // Use default color
            }
            return Color.RED;
        }

        public boolean isEnabled() { return enabled; }
        public String getParticleType() { return particleType; }
        public Color getColor() { return color; }
        public int getAmount() { return amount; }
        public double getSpeed() { return speed; }
        public double getSize() { return size; }
        public double getOffsetX() { return offsetX; }
        public double getOffsetY() { return offsetY; }
        public double getOffsetZ() { return offsetZ; }
    }
}
