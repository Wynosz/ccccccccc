package pl.wynos.customizer;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class Config {
    public static final int MAX_PROFILES = 30;
    private static final String PREFIX = "CCAI1:";
    private static final Gson GSON = new Gson();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("customizer.json");

    public static class Setup {
        public String name = "";
        public Design crosshair = Design.defaultCrosshair();
        public Design indicator = Design.defaultIndicator();
        public boolean indicatorEnabled = true;

        Setup fix() {
            if (name == null) name = "";
            if (crosshair == null) crosshair = Design.defaultCrosshair();
            if (indicator == null) indicator = Design.defaultIndicator();
            crosshair.sanitize();
            indicator.sanitize();
            return this;
        }
    }

    public boolean enabled = true;
    public Setup current = new Setup();
    public List<Setup> profiles = new ArrayList<>();
    public static Config INSTANCE = new Config();

    public static void load() {
        try {
            if (!Files.exists(FILE)) return;
            Config c = GSON.fromJson(Files.readString(FILE), Config.class);
            c.current.fix();
            c.profiles.forEach(Setup::fix);
            INSTANCE = c;
        } catch (Exception e) {
            System.err.println("[Customizer] Could not read config: " + e);
            try { Files.copy(FILE, FILE.resolveSibling("customizer.broken.json"), StandardCopyOption.REPLACE_EXISTING); } catch (IOException ignored) { }
        }
    }

    public static void save() {
        INSTANCE.current.crosshair.pack();
        INSTANCE.current.indicator.pack();
        try { Files.writeString(FILE, GSON.toJson(INSTANCE)); }
        catch (IOException e) { System.err.println("[Customizer] Could not save config: " + e); }
    }

    public static Setup copy(Setup s) {
        s.crosshair.pack();
        s.indicator.pack();
        return GSON.fromJson(GSON.toJson(s), Setup.class).fix();
    }

    public static String exportCode(Setup s) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (GZIPOutputStream z = new GZIPOutputStream(out)) {
                z.write(GSON.toJson(copy(s)).getBytes(StandardCharsets.UTF_8));
            }
            return PREFIX + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    /** Returns null when the code is not valid. */
    public static Setup importCode(String code) {
        try {
            code = code.replaceAll("\\s", "");
            if (!code.startsWith(PREFIX)) return null;
            byte[] data = Base64.getDecoder().decode(code.substring(PREFIX.length()));
            try (InputStream z = new GZIPInputStream(new ByteArrayInputStream(data))) {
                byte[] json = z.readNBytes(500_000);
                return GSON.fromJson(new String(json, StandardCharsets.UTF_8), Setup.class).fix();
            }
        } catch (Exception e) { return null; }
    }
}
