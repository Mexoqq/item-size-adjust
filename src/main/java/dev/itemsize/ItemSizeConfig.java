package dev.itemsize;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class ItemSizeConfig {
    public boolean enabled = true;
    public int globalPercent = 100;                         // applies to every item without its own value
    public Map<String, Integer> items = new HashMap<>();    // item id -> size in percent

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("itemsize.json");
    public static ItemSizeConfig INSTANCE = new ItemSizeConfig();

    public float scaleFor(String id) {
        Integer p = items.get(id);
        return (p != null ? p : globalPercent) / 100f;
    }

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                ItemSizeConfig c = GSON.fromJson(Files.readString(FILE), ItemSizeConfig.class);
                if (c != null) { if (c.items == null) c.items = new HashMap<>(); INSTANCE = c; }
            } else save();
        } catch (Exception e) { e.printStackTrace(); }
    }

    public static void save() {
        try { Files.writeString(FILE, GSON.toJson(INSTANCE)); } catch (Exception e) { e.printStackTrace(); }
    }
}
