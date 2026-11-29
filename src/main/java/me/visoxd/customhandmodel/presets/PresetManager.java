package me.visoxd.customhandmodel.presets;

import me.visoxd.customhandmodel.config.ConfigManager;
import me.visoxd.customhandmodel.config.HandModelConfig;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PresetManager {
    private static final Path PRESETS_DIR = FabricLoader.getInstance().getConfigDir().resolve("customhandmodel_presets");

    private static void ensureDir() {
        if (!Files.exists(PRESETS_DIR)) {
            try {
                Files.createDirectories(PRESETS_DIR);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public static List<String> getPresetNames() {
        ensureDir();
        List<String> names = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(PRESETS_DIR, "*.json")) {
            for (Path path : stream) {
                String filename = path.getFileName().toString();
                names.add(filename.substring(0, filename.length() - 5));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        Collections.sort(names);
        return names;
    }

    public static void savePreset(String name) {
        if (name == null || name.isBlank()) return;
        ensureDir();
        Path file = PRESETS_DIR.resolve(name + ".json");
        try (Writer writer = Files.newBufferedWriter(file)) {
            ConfigManager.GSON.toJson(ConfigManager.get(), writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void loadPreset(String name) {
        if (name == null || name.isBlank()) return;
        Path file = PRESETS_DIR.resolve(name + ".json");
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                HandModelConfig loaded = ConfigManager.GSON.fromJson(reader, HandModelConfig.class);
                if (loaded != null) {
                    ConfigManager.get().copyFrom(loaded);
                    ConfigManager.save();
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public static void deletePreset(String name) {
        if (name == null || name.isBlank()) return;
        Path file = PRESETS_DIR.resolve(name + ".json");
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static boolean exportToClipboard(net.minecraft.client.Minecraft client) {
        try {
            String json = ConfigManager.GSON.toJson(ConfigManager.get());
            String base64 = java.util.Base64.getEncoder().encodeToString(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            client.keyboardHandler.setClipboard("CHM:" + base64);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public static boolean importFromClipboard(net.minecraft.client.Minecraft client) {
        try {
            String clip = client.keyboardHandler.getClipboard();
            if (clip == null || clip.isBlank()) return false;
            clip = clip.trim();
            String json;
            if (clip.startsWith("CHM:")) {
                byte[] decoded = java.util.Base64.getDecoder().decode(clip.substring(4).trim());
                json = new String(decoded, java.nio.charset.StandardCharsets.UTF_8);
            } else if (clip.startsWith("{") && clip.endsWith("}")) {
                json = clip;
            } else {
                return false;
            }

            HandModelConfig loaded = ConfigManager.GSON.fromJson(json, HandModelConfig.class);
            if (loaded != null && (loaded.position != null || loaded.animations != null || loaded.offhand != null)) {
                ConfigManager.get().copyFrom(loaded);
                ConfigManager.save();
                return true;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }
}
