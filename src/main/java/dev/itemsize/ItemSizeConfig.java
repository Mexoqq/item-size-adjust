package dev.itemsize;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class ItemSizeConfig {
    /** Transform for one item in one hand. scale is in percent, -1 = use the global size. */
    public static class T {
        public int scale = -1;
        public float x, y, z, rotX, rotY, rotZ;
        public boolean isDefault() { return scale < 0 && x == 0 && y == 0 && z == 0 && rotX == 0 && rotY == 0 && rotZ == 0; }
        public void reset() { scale = -1; x = y = z = rotX = rotY = rotZ = 0; }
    }
    public static class Entry { public T main = new T(); public T off = new T(); }

    public boolean enabled = true;
    public int globalPercent = 100;
    public Map<String, Entry> items = new HashMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("itemsize.json");
    public static ItemSizeConfig INSTANCE = new ItemSizeConfig();

    public Entry get(String id, boolean create) {
        Entry e = items.get(id);
        if (e == null && create) { e = new Entry(); items.put(id, e); }
        return e;
    }
    public T t(String id, boolean offhand, boolean create) {
        Entry e = get(id, create);
        return e == null ? null : (offhand ? e.off : e.main);
    }
    public boolean customised(String id) {
        Entry e = items.get(id);
        return e != null && (!e.main.isDefault() || !e.off.isDefault());
    }

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                ItemSizeConfig c = GSON.fromJson(Files.readString(FILE), ItemSizeConfig.class);
                if (c != null) { if (c.items == null) c.items = new HashMap<>(); INSTANCE = c; }
            } else save();
        } catch (Exception e) { e.printStackTrace(); INSTANCE = new ItemSizeConfig(); }
    }
    public static void save() {
        try { Files.writeString(FILE, GSON.toJson(INSTANCE)); } catch (Exception e) { e.printStackTrace(); }
    }
}
