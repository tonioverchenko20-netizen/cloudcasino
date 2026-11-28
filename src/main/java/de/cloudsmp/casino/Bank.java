package de.cloudsmp.casino;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Konten, Jackpot und Lotto. Gespeichert im Weltordner. */
public class Bank {
    public static class Account {
        public String name = "?";
        public long chips;
        public long bet = 10;
        public long games, wagered, paidOut, biggestWin;
        public long lastDaily = 0;
        public int streak = 0;
    }

    public static class Data {
        public Map<String, Account> accounts = new HashMap<>();
        public long jackpot;
        public Map<String, Integer> tickets = new LinkedHashMap<>();
        public long lottoPot;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;
    public Data data = new Data();
    private boolean dirty;

    public Bank(Path file, Config cfg) {
        this.file = file;
        data.jackpot = cfg.jackpotStart;
        if (Files.exists(file)) {
            try {
                Data read = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Data.class);
                if (read == null) throw new IllegalStateException("Datei ist leer");
                data = read;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            // Kaputte Daten werfen absichtlich eine Exception, damit nichts überschrieben wird.
        }
    }

    public Account account(UUID id, String name) {
        Account a = data.accounts.computeIfAbsent(id.toString(), k -> {
            Account n = new Account();
            n.chips = CloudCasino.config.startChips;
            dirty = true;
            return n;
        });
        if (name != null && !name.equals(a.name)) {
            a.name = name;
            dirty = true;
        }
        return a;
    }

    public void add(Account a, long amount) {
        long sum = a.chips + amount;
        if (amount > 0 && sum < a.chips) sum = Long.MAX_VALUE;
        a.chips = Math.max(0, sum);
        dirty = true;
    }

    public boolean take(Account a, long amount) {
        if (amount <= 0 || a.chips < amount) return false;
        a.chips -= amount;
        dirty = true;
        return true;
    }

    /** Daily-Bonus. Gibt die Menge zurück oder 0, wenn heute schon abgeholt. */
    public long daily(Account a) {
        long today = LocalDate.now().toEpochDay();
        if (a.lastDaily == today) return 0;
        a.streak = a.lastDaily == today - 1 ? Math.min(a.streak + 1, 7) : 1;
        a.lastDaily = today;
        long amount = CloudCasino.config.tagesBonus + CloudCasino.config.serienBonus * (a.streak - 1);
        add(a, amount);
        return amount;
    }

    public List<Account> top(int n) {
        return data.accounts.values().stream()
                .sorted(Comparator.comparingLong((Account a) -> a.chips).reversed())
                .limit(n).toList();
    }

    public void markDirty() {
        dirty = true;
    }

    public void save() {
        if (!dirty) return;
        try {
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            CloudCasino.LOG.error("Casino-Daten konnten nicht gespeichert werden", e);
        }
    }
}
