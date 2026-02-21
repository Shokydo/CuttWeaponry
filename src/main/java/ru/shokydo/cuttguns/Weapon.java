package ru.shokydo.cuttguns;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Weapon {
    public static ShootType ShootType;
    private final String id;
    private final String name;
    private final List<String> lore;
    private final Material material;
    private final int customModelData;
    private final Integer zoomCustomModelData;
    private final AnimationConfig animationConfig;
    private final ReloadConfig reloadConfig;
    private final ShootConfig shootConfig;
    private final ZoomConfig zoomConfig;
    private final RangeConfig rangeConfig;
    private final AmmoConfig ammoConfig;

    public Weapon(String id, ConfigurationSection section) {
        this.id = id;
        this.name = parseColors(section.getString("name", ""));
        this.lore = parseLore(section.getStringList("lore"));
        this.material = Material.getMaterial(section.getString("material", "STICK").toUpperCase());
        this.customModelData = section.getInt("custom_model_data", 0);
        this.zoomCustomModelData = section.contains("zoom_custom_model_data") ? section.getInt("zoom_custom_model_data") : null;
        this.animationConfig = new AnimationConfig(section.getConfigurationSection("animations"));
        this.reloadConfig = new ReloadConfig(section.getConfigurationSection("reload"));
        this.shootConfig = new ShootConfig(section.getConfigurationSection("shoot"));
        this.zoomConfig = new ZoomConfig(section.getConfigurationSection("zoom"));
        this.rangeConfig = new RangeConfig(section.getConfigurationSection("range-config"));
        this.ammoConfig = new AmmoConfig(section.getConfigurationSection("ammo"));
    }

    private List<String> parseLore(List<String> lore) {
        List<String> parsed = new ArrayList<>();
        for (String line : lore) {
            parsed.add(parseColors(line));
        }
        return parsed;
    }

    private String parseColors(String input) {
        if (input == null) return "";

        // HEX цвета
        Pattern hexPattern = Pattern.compile("<#([A-Fa-f0-9]{6})>");
        Matcher hexMatcher = hexPattern.matcher(input);
        StringBuffer sb = new StringBuffer();
        while (hexMatcher.find()) {
            String hex = hexMatcher.group(1);
            hexMatcher.appendReplacement(sb, "§x§" + hex.charAt(0) + "§" + hex.charAt(1) + "§" + hex.charAt(2) + "§" + hex.charAt(3) + "§" + hex.charAt(4) + "§" + hex.charAt(5));
        }
        hexMatcher.appendTail(sb);

        return sb.toString();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public List<String> getLore() { return lore; }
    public Material getMaterial() { return material; }
    public int getCustomModelData() { return customModelData; }
    public Integer getZoomCustomModelData() { return zoomCustomModelData; }
    public AnimationConfig getAnimationConfig() { return animationConfig; }
    public ReloadConfig getReloadConfig() { return reloadConfig; }
    public ShootConfig getShootConfig() { return shootConfig; }
    public ZoomConfig getZoomConfig() { return zoomConfig; }
    public RangeConfig getRangeConfig() { return rangeConfig; }
    public AmmoConfig getAmmoConfig() { return ammoConfig; }

    public ItemStack toItemStack() {
        return toItemStack(true);
    }

    public ItemStack toItemStack(boolean generateNewUuid) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            // Оставляем лор как у конфигурации (без скрытых строк)
            meta.setLore(lore != null ? new ArrayList<>(lore) : Collections.emptyList());

            // Записываем gun_id в PersistentDataContainer (чтобы не плодить видимые строки)
            NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, id);
            
            // Добавляем уникальный UUID для каждого экземпляра оружия
            NamespacedKey uuidKey = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_uuid");
            if (generateNewUuid || !meta.getPersistentDataContainer().has(uuidKey, PersistentDataType.STRING)) {
                String uniqueId = UUID.randomUUID().toString();
                meta.getPersistentDataContainer().set(uuidKey, PersistentDataType.STRING, uniqueId);
            }
            
            meta.setCustomModelData(customModelData);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_UNBREAKABLE);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static class ReloadConfig {
        private final String reloadSound;
        private final int reloadDuration;

        public ReloadConfig(ConfigurationSection section) {
            if (section == null) {
                this.reloadSound = "";
                this.reloadDuration = 40;
                return;
            }

            this.reloadSound = section.getString("reload-sound", "");
            this.reloadDuration = section.getInt("reload-duration", 40);
        }

        public String getReloadSound() { return reloadSound; }
        public int getReloadDuration() { return reloadDuration; }
    }

    public static class AnimationConfig {
        private final String shoot;
        private final String reload;
        private final String zoom;
        private final String walk;
        private final String jump;

        public AnimationConfig(ConfigurationSection section) {
            if (section == null) {
                this.shoot = "";
                this.reload = "";
                this.zoom = "";
                this.walk = "";
                this.jump = "";
                return;
            }

            this.shoot = section.getString("shoot", "");
            this.reload = section.getString("reload", "");
            this.zoom = section.getString("zoom", "");
            this.walk = section.getString("walk", "");
            this.jump = section.getString("jump", "");
        }

        public String getShoot() { return shoot; }
        public String getReload() { return reload; }
        public String getZoom() { return zoom; }
        public String getWalk() { return walk; }
        public String getJump() { return jump; }
    }

    public static class ShootConfig {
        private final ShootType type;
        private final int shootDelay;
        private final int multiDelay;
        private final int multiShots;
        private final int chargeDelay;
        private final int chargeShootDelay;
        private final boolean chargeAutoShoot;
        private final int chargeSize;
        private final int chargePerTick;
        private final int chargeDelayToDecay;
        private final int chargeDecayPerTick;
        private final List<ChargeEffect> chargeEffects;
        private final boolean autoShoot;

        public ShootConfig(ConfigurationSection section) {
            ShootType initType;
            int initShootDelay;
            int initMultiDelay;
            int initMultiShots;
            int initChargeDelay;
            int initChargeShootDelay;
            boolean initChargeAutoShoot;
            int initChargeSize;
            int initChargePerTick;
            int initChargeDelayToDecay;
            int initChargeDecayPerTick;
            List<ChargeEffect> initChargeEffects;
            boolean initAutoShoot;

            if (section == null) {
                initType = ShootType.SOLO;
                initShootDelay = 10;
                initMultiDelay = 0;
                initMultiShots = 1;
                initChargeDelay = 40;
                initChargeShootDelay = 1;
                initChargeAutoShoot = false;
                initChargeSize = 100;
                initChargePerTick = 1;
                initChargeDelayToDecay = 20;
                initChargeDecayPerTick = 1;
                initChargeEffects = new ArrayList<>();
                initAutoShoot = false;
            } else {
                String typeStr = section.getString("type", "solo").toUpperCase().replace("-", "_");
                try {
                    initType = ShootType.valueOf(typeStr);
                } catch (IllegalArgumentException e) {
                    initType = ShootType.SOLO;
                }
                initShootDelay = section.getInt("shoot-delay", 10);
                initMultiDelay = section.getInt("multi-delay", 0);
                initMultiShots = section.getInt("multi-shots", 1);
                initChargeDelay = section.getInt("charge-delay", 40);
                initChargeShootDelay = section.getInt("charge-shoot-delay", 1);
                initChargeAutoShoot = section.getBoolean("charge-auto-shoot", false);
                initChargeSize = section.getInt("charge-size", 100);
                initChargePerTick = section.getInt("charge-per-tick", 1);
                initChargeDelayToDecay = section.getInt("charge-delay-to-decay", 20);
                initChargeDecayPerTick = section.getInt("charge-decay-per-tick", 1);
                initAutoShoot = section.getBoolean("auto-shoot", false);

                // Загрузка charge-effect
                initChargeEffects = new ArrayList<>();
                if (section.contains("charge-effect")) {
                    ConfigurationSection effectsSection = section.getConfigurationSection("charge-effect");
                    if (effectsSection != null) {
                        for (String key : effectsSection.getKeys(false)) {
                            ConfigurationSection effectSection = effectsSection.getConfigurationSection(key);
                            if (effectSection != null) {
                                initChargeEffects.add(new ChargeEffect(effectSection));
                            }
                        }
                    }
                }
            }

            this.type = initType;
            this.shootDelay = initShootDelay;
            this.multiDelay = initMultiDelay;
            this.multiShots = initMultiShots;
            this.chargeDelay = initChargeDelay;
            this.chargeShootDelay = initChargeShootDelay;
            this.chargeAutoShoot = initChargeAutoShoot;
            this.chargeSize = initChargeSize;
            this.chargePerTick = initChargePerTick;
            this.chargeDelayToDecay = initChargeDelayToDecay;
            this.chargeDecayPerTick = initChargeDecayPerTick;
            this.chargeEffects = initChargeEffects;
            this.autoShoot = initAutoShoot;
        }

        public ShootType getType() { return type; }
        public int getShootDelay() { return shootDelay; }
        public int getMultiDelay() { return multiDelay; }
        public int getMultiShots() { return multiShots; }
        public int getChargeDelay() { return chargeDelay; }
        public int getChargeShootDelay() { return chargeShootDelay; }
        public boolean isChargeAutoShoot() { return chargeAutoShoot; }
        public int getChargeSize() { return chargeSize; }
        public int getChargePerTick() { return chargePerTick; }
        public int getChargeDelayToDecay() { return chargeDelayToDecay; }
        public int getChargeDecayPerTick() { return chargeDecayPerTick; }
        public List<ChargeEffect> getChargeEffects() { return chargeEffects; }
        public boolean isAutoShoot() { return autoShoot; }
    }

    public static class ZoomConfig {
        private final int zoomEffect;
        private final boolean zoomReload;
        private final String zoomSound;

        public ZoomConfig(ConfigurationSection section) {
            if (section == null) {
                this.zoomEffect = 0;
                this.zoomReload = false;
                this.zoomSound = "minecraft:item.spyglass.use";
                return;
            }

            this.zoomEffect = section.getInt("zoom-effect", 0);
            this.zoomReload = section.getBoolean("zoom-reload", false);
            this.zoomSound = section.getString("zoom-sound", "minecraft:item.spyglass.use");
        }

        public int getZoomEffect() { return zoomEffect; }
        public boolean isZoomReload() { return zoomReload; }
        public String getZoomSound() { return zoomSound; }
    }

    public static class RangeConfig {
        private final double maxRange;
        private final List<DebuffRange> debuffRanges;

        public RangeConfig(ConfigurationSection section) {
            if (section == null) {
                this.maxRange = 192.0;
                this.debuffRanges = Collections.emptyList();
                return;
            }

            this.maxRange = section.getDouble("max-range", 192.0);
            this.debuffRanges = new ArrayList<>();

            // Поддержка формата:
            // debuff-ranges:
            //  - range: 20.0
            //    multiplier: 1.0
            List<Map<?, ?>> list = section.getMapList("debuff-ranges");
            if (list != null) {
                for (Map<?, ?> entry : list) {
                    try {
                        double range = 0.0;
                        double multiplier = 1.0;
                        if (entry.containsKey("range")) {
                            Object r = entry.get("range");
                            range = r instanceof Number ? ((Number) r).doubleValue() : Double.parseDouble(String.valueOf(r));
                        }
                        if (entry.containsKey("multiplier")) {
                            Object m = entry.get("multiplier");
                            multiplier = m instanceof Number ? ((Number) m).doubleValue() : Double.parseDouble(String.valueOf(m));
                        }
                        debuffRanges.add(new DebuffRange(range, multiplier));
                    } catch (Exception ignored) {}
                }
            }
        }

        public double getMaxRange() { return maxRange; }
        public List<DebuffRange> getDebuffRanges() { return debuffRanges; }

        public static class DebuffRange {
            private final double range;
            private final double multiplier;

            public DebuffRange(double range, double multiplier) {
                this.range = range;
                this.multiplier = multiplier;
            }

            public double getRange() { return range; }
            public double getMultiplier() { return multiplier; }
        }
    }

    public static class AmmoConfig {
        private final int maxAmmo;
        private final List<String> ammoTypes;

        public AmmoConfig(ConfigurationSection section) {
            if (section == null) {
                this.maxAmmo = 1;
                this.ammoTypes = Collections.singletonList("default");
                return;
            }

            this.maxAmmo = section.getInt("max-ammo", 1);
            String types = section.getString("ammo-type", "default");
            this.ammoTypes = new ArrayList<>();

            if (!"false".equalsIgnoreCase(types)) {
                for (String type : types.split(",")) {
                    ammoTypes.add(type.trim());
                }
            }
        }

        public int getMaxAmmo() { return maxAmmo; }
        public List<String> getAmmoTypes() { return ammoTypes; }
    }

    public static class ChargeEffect {
        private final int minCharge;
        private final int maxCharge;
        private final String particle;
        private final List<String> colors;
        private final float size;
        private final int duration;
        private final int amount;
        private final double length;
        private final Vector offset;
        private final boolean onCenter;

        public ChargeEffect(ConfigurationSection section) {
            this.minCharge = section.getInt("min-charge", 0);
            this.maxCharge = section.getInt("max-charge", 100);
            this.particle = section.getString("particle", "smoke");
            this.colors = parseColors(section.getString("color", "FFFFFF"));
            this.size = (float) section.getDouble("size", 1.0);
            this.duration = section.getInt("duration", 1);
            this.amount = section.getInt("amount", 100);
            this.length = section.getDouble("long", 0);
            this.offset = parseVector(section.getString("offset", "0,0,0"));
            this.onCenter = section.getBoolean("on-center", false);
        }

        private List<String> parseColors(String input) {
            List<String> colors = new ArrayList<>();
            for (String color : input.split(",")) {
                colors.add(color.trim());
            }
            return colors;
        }

        private Vector parseVector(String input) {
            String[] parts = input.split(",");
            if (parts.length != 3) return new Vector(0, 0, 0);
            try {
                double x = Double.parseDouble(parts[0].trim());
                double y = Double.parseDouble(parts[1].trim());
                double z = Double.parseDouble(parts[2].trim());
                return new Vector(x, y, z);
            } catch (NumberFormatException e) {
                return new Vector(0, 0, 0);
            }
        }

        public int getMinCharge() { return minCharge; }
        public int getMaxCharge() { return maxCharge; }
        public String getParticle() { return particle; }
        public List<String> getColors() { return colors; }
        public float getSize() { return size; }
        public int getDuration() { return duration; }
        public int getAmount() { return amount; }
        public double getLength() { return length; }
        public Vector getOffset() { return offset; }
        public boolean isOnCenter() { return onCenter; }
    }
    public boolean isAmmoTypeValid(String ammoTypeId) {
        return ammoConfig.getAmmoTypes().contains(ammoTypeId);
    }
    public boolean matchesCustomModelData(int cmd) {
        return cmd == customModelData ||
                (zoomCustomModelData != null && cmd == zoomCustomModelData);
    }

}