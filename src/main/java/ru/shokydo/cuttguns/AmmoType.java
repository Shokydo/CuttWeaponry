package ru.shokydo.cuttguns;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AmmoType {
    private final String id;
    private final String name;
    private final List<String> lore;
    private final Material material;
    private final int customModelData;
    private final int maxStack;

    // Параметры стрельбы
    private final double damage;
    private final double recoil;
    private final double spread;
    private final int amount;
    private final double amountFov;
    private final double zoomRecoil;
    private final double zoomSpread;
    // Множители для движения и приседа
    private final double walkRecoilMultiplier;
    private final double walkSpreadMultiplier;
    private final double sneakRecoilMultiplier;
    private final double sneakSpreadMultiplier;
    private final String shootSound;

    // Трейсеры
    private final List<TraceParticle> traceParticles;

    public AmmoType(ConfigurationSection config) {
        this.id = config.getName();
        this.name = config.getString("name", "Unnamed Ammo");
        this.lore = config.getStringList("lore");
        this.material = Material.valueOf(config.getString("material", "ARROW"));
        this.customModelData = config.getInt("custom_model_data", 0);
        this.maxStack = config.getInt("max-stack", 64);

        // Загрузка параметров стрельбы
        ConfigurationSection shootConfig = config.getConfigurationSection("shoot");
        if (shootConfig != null) {
            this.damage = shootConfig.getDouble("damage", 10.0);
            this.recoil = shootConfig.getDouble("recoil", 0.25);
            this.spread = shootConfig.getDouble("spread", 0.05);
            this.amount = shootConfig.getInt("amount", 1);
            this.amountFov = shootConfig.getDouble("amount-fov", 30.0);
            this.zoomRecoil = shootConfig.getDouble("zoom-recoil", 0.08);
            this.zoomSpread = shootConfig.getDouble("zoom-spread", 0.01);
            // Загружаем множители (по умолчанию 1.0 — без изменения)
            this.walkRecoilMultiplier = shootConfig.getDouble("walk-recoil", 1.0);
            this.walkSpreadMultiplier = shootConfig.getDouble("walk-spread", 1.0);
            this.sneakRecoilMultiplier = shootConfig.getDouble("sneak-recoil", 1.0);
            this.sneakSpreadMultiplier = shootConfig.getDouble("sneak-spread", 1.0);
            this.shootSound = shootConfig.getString("shoot-sound", "");
        } else {
            this.damage = 10.0;
            this.recoil = 0.25;
            this.spread = 0.05;
            this.amount = 1;
            this.amountFov = 30.0;
            this.zoomRecoil = 0.08;
            this.zoomSpread = 0.01;
            this.walkRecoilMultiplier = 1.0;
            this.walkSpreadMultiplier = 1.0;
            this.sneakRecoilMultiplier = 1.0;
            this.sneakSpreadMultiplier = 1.0;
            this.shootSound = "";
        }

        // Загрузка трейсеров
        this.traceParticles = new ArrayList<>();
        ConfigurationSection traceParticlesSection = config.getConfigurationSection("trace-particle");
        if (traceParticlesSection != null) {
            for (String effectId : traceParticlesSection.getKeys(false)) {
                ConfigurationSection effectSection = traceParticlesSection.getConfigurationSection(effectId);

                String particle = effectSection.getString("particle", "smoke");
                List<String> colors = effectSection.getStringList("color");
                if (colors.isEmpty()) {
                    String colorStr = effectSection.getString("color", "FFFFFF");
                    colors = Arrays.asList(colorStr.split(","));
                }

                float size = (float) effectSection.getDouble("size", 1.0);
                int duration = effectSection.getInt("duration", 0);
                int amount = effectSection.getInt("amount", 100);
                double speed = effectSection.getDouble("speed", 1.0);

                // Обработка offset
                String offsetStr = effectSection.getString("offset", "0,0,0");
                Vector offset = parseVector(offsetStr);

                int delay = effectSection.getInt("delay", 0);

                this.traceParticles.add(new TraceParticle(
                        effectId, particle, colors, size, duration, amount, speed, offset, delay
                ));
            }
        }
    }

    private Vector parseVector(String vectorStr) {
        String[] parts = vectorStr.split(",");
        if (parts.length != 3) {
            return new Vector(0, 0, 0);
        }

        try {
            double x = Double.parseDouble(parts[0].trim());
            double y = Double.parseDouble(parts[1].trim());
            double z = Double.parseDouble(parts[2].trim());
            return new Vector(x, y, z);
        } catch (NumberFormatException e) {
            return new Vector(0, 0, 0);
        }
    }

    public ItemStack toItemStack() {
        ItemStack item = new ItemStack(material, 1);
        try {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                // Поддержка HEX в названии
                meta.setDisplayName(parseColors(name));

                // Поддержка HEX в lore
                List<String> processedLore = new ArrayList<>();
                for (String line : lore) {
                    processedLore.add(parseColors(line));
                }
                meta.setLore(processedLore);

                meta.setCustomModelData(customModelData);
                meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
                meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_UNBREAKABLE);
                item.setItemMeta(meta);
            }
        } catch (Exception e) {
            // Используем рефлексию для работы с современными версиями
            try {
                Object itemMeta = item.getItemMeta();
                if (itemMeta != null) {
                    Class<?> metaClass = itemMeta.getClass();

                    java.lang.reflect.Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
                    hasCustomModelData.setAccessible(true);

                    java.lang.reflect.Method getCustomModelData = metaClass.getMethod("getCustomModelData");
                    getCustomModelData.setAccessible(true);

                    java.lang.reflect.Method setCustomModelData = metaClass.getMethod("setCustomModelData", int.class);
                    setCustomModelData.setAccessible(true);

                    setCustomModelData.invoke(itemMeta, customModelData);

                    java.lang.reflect.Method setDisplayName = metaClass.getMethod("setDisplayName", String.class);
                    setDisplayName.setAccessible(true);
                    setDisplayName.invoke(itemMeta, name);

                    java.lang.reflect.Method setLore = metaClass.getMethod("setLore", List.class);
                    setLore.setAccessible(true);
                    setLore.invoke(itemMeta, lore);

                    java.lang.reflect.Method addItemFlags = metaClass.getMethod("addItemFlags", org.bukkit.inventory.ItemFlag[].class);
                    addItemFlags.setAccessible(true);
                    addItemFlags.invoke(itemMeta, new Object[]{new org.bukkit.inventory.ItemFlag[]{
                            org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES,
                            org.bukkit.inventory.ItemFlag.HIDE_UNBREAKABLE
                    }});

                    item.setItemMeta((ItemMeta) itemMeta);
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
        return item;
    }

    // Новая утилита для парсинга HEX-цветов как в Weapon.parseColors
    private String parseColors(String input) {
        if (input == null) return "";
        java.util.regex.Pattern hexPattern = java.util.regex.Pattern.compile("<#([A-Fa-f0-9]{6})>");
        java.util.regex.Matcher hexMatcher = hexPattern.matcher(input);
        StringBuffer sb = new StringBuffer();
        while (hexMatcher.find()) {
            String hex = hexMatcher.group(1);
            hexMatcher.appendReplacement(sb, "§x§" + hex.charAt(0) + "§" + hex.charAt(1) + "§" + hex.charAt(2) + "§" + hex.charAt(3) + "§" + hex.charAt(4) + "§" + hex.charAt(5));
        }
        hexMatcher.appendTail(sb);
        return sb.toString().replace("&", "§");
    }

    // Геттеры
    public String getId() { return id; }
    public String getName() { return name; }
    public List<String> getLore() { return lore; }
    public Material getMaterial() { return material; }
    public int getCustomModelData() { return customModelData; }
    public int getMaxStack() { return maxStack; }

    // Геттеры параметров стрельбы
    public double getDamage() { return damage; }
    public double getRecoil() { return recoil; }
    public double getSpread() { return spread; }
    public int getAmount() { return amount; }
    public double getAmountFov() { return amountFov; }
    public double getZoomRecoil() { return zoomRecoil; }
    public double getZoomSpread() { return zoomSpread; }
    public double getWalkRecoilMultiplier() { return walkRecoilMultiplier; }
    public double getWalkSpreadMultiplier() { return walkSpreadMultiplier; }
    public double getSneakRecoilMultiplier() { return sneakRecoilMultiplier; }
    public double getSneakSpreadMultiplier() { return sneakSpreadMultiplier; }
    public String getShootSound() { return shootSound; }

    // Геттеры трейсеров
    public List<TraceParticle> getTraceParticles() { return traceParticles; }

    // Вложенный класс для трейсеров
    public static class TraceParticle {
        private final String id;
        private final String particle;
        private final List<String> colors;
        private final float size;
        private final int duration;
        private final int amount;
        private final double speed;
        private final Vector offset;
        private final int delay;

        public TraceParticle(String id, String particle, List<String> colors, float size, int duration,
                             int amount, double speed, Vector offset, int delay) {
            this.id = id;
            this.particle = particle;
            this.colors = colors;
            this.size = size;
            this.duration = duration;
            this.amount = amount;
            this.speed = speed;
            this.offset = offset;
            this.delay = delay;
        }

        // Геттеры
        public String getId() { return id; }
        public String getParticle() { return particle; }
        public List<String> getColors() { return colors; }
        public float getSize() { return size; }
        public int getDuration() { return duration; }
        public int getAmount() { return amount; }
        public double getSpeed() { return speed; }
        public Vector getOffset() { return offset; }
        public int getDelay() { return delay; }
    }
}