package de.cloudsmp.casino;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    public long startChips = 500;
    public long minEinsatz = 10;
    public long maxEinsatz = 10_000;
    public long tagesBonus = 100;
    public long serienBonus = 25;          // pro Tag in Folge, max. 7
    public boolean diamantTausch = true;
    public boolean diamantAuszahlen = false; // Vorsicht: Gratis-Chips werden sonst zu Diamanten
    public long chipsProDiamant = 100;     // Einzahlen
    public long auszahlPreisDiamant = 110; // Auszahlen (Differenz verhindert Hin-und-her)
    public long jackpotStart = 5_000;
    public double jackpotAnteil = 0.02;
    public long jackpotMinEinsatz = 100;
    public long grossGewinnAnsage = 5_000;
    public long losPreis = 50;
    public int lottoMinuten = 60;
    public int maxLose = 50;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("cloudcasino.json");
    }

    public static Config load() {
        try {
            Config c = new Config();
            if (Files.exists(file())) {
                Config read = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Config.class);
                if (read != null) c = read;
            }
            c.validate();
            Files.writeString(file(), GSON.toJson(c), StandardCharsets.UTF_8);
            return c;
        } catch (IOException | RuntimeException e) {
            CloudCasino.LOG.error("cloudcasino.json fehlerhaft, nutze Standardwerte", e);
            return new Config();
        }
    }

    private void validate() {
        minEinsatz = Math.max(1, minEinsatz);
        maxEinsatz = Math.max(minEinsatz, Math.min(maxEinsatz, 1_000_000_000L));
        chipsProDiamant = Math.max(1, chipsProDiamant);
        auszahlPreisDiamant = Math.max(chipsProDiamant, auszahlPreisDiamant);
        jackpotAnteil = Math.max(0, Math.min(jackpotAnteil, 0.5));
        losPreis = Math.max(1, losPreis);
        lottoMinuten = Math.max(1, lottoMinuten);
        maxLose = Math.max(1, maxLose);
    }
}
