package de.cloudsmp.casino;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Reine Spiellogik ohne Minecraft-Abhängigkeiten. */
public final class Games {
    private Games() {}

    // ---------- Slots ----------
    // 0 Kohle, 1 Eisen, 2 Gold, 3 Smaragd, 4 Diamant, 5 Netherstern (Jackpot)
    public static final int[] SLOT_WEIGHTS = {30, 24, 18, 14, 10, 4};
    public static final double[] SLOT_TRIPLE = {5, 8, 14, 24, 50, 120};
    public static final double SLOT_PAIR = 1.0;

    public static int slotSymbol(Random r) {
        int total = 0;
        for (int w : SLOT_WEIGHTS) total += w;
        int x = r.nextInt(total);
        for (int i = 0; i < SLOT_WEIGHTS.length; i++) {
            x -= SLOT_WEIGHTS[i];
            if (x < 0) return i;
        }
        return 0;
    }

    public static double slotMultiplier(int a, int b, int c) {
        if (a == b && b == c) return SLOT_TRIPLE[a];
        if (a == b || b == c || a == c) return SLOT_PAIR;
        return 0;
    }

    // ---------- Roulette (europäisch, 0-36) ----------
    private static final int[] RED = {1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36};

    public static boolean isRed(int n) {
        for (int x : RED) if (x == n) return true;
        return false;
    }

    public enum Roulette { ROT, SCHWARZ, GERADE, UNGERADE, DUTZEND1, DUTZEND2, DUTZEND3, ZAHL }

    public static double rouletteMultiplier(Roulette type, int pick, int n) {
        return switch (type) {
            case ROT -> n != 0 && isRed(n) ? 2 : 0;
            case SCHWARZ -> n != 0 && !isRed(n) ? 2 : 0;
            case GERADE -> n != 0 && n % 2 == 0 ? 2 : 0;
            case UNGERADE -> n % 2 == 1 ? 2 : 0;
            case DUTZEND1 -> n >= 1 && n <= 12 ? 3 : 0;
            case DUTZEND2 -> n >= 13 && n <= 24 ? 3 : 0;
            case DUTZEND3 -> n >= 25 ? 3 : 0;
            case ZAHL -> n == pick ? 36 : 0;
        };
    }

    // ---------- Würfel: 0 = unter 7, 1 = genau 7, 2 = über 7 ----------
    public static double diceMultiplier(int pick, int sum) {
        if (pick == 0) return sum < 7 ? 2.3 : 0;
        if (pick == 1) return sum == 7 ? 5.75 : 0;
        return sum > 7 ? 2.3 : 0;
    }

    public static final double COINFLIP_MULTIPLIER = 1.95;

    // ---------- Glücksrad ----------
    public static final double[] WHEEL = {0, 2, 0, 0.5, 0, 1.5, 0, 1, 0, 5, 0, 0.5, 0, 1.5, 1, 2};

    // ---------- Mines ----------
    public static final int MINE_TILES = 25;

    public static double minesMultiplier(int mines, int revealed) {
        if (revealed == 0) return 1.0;
        double m = 0.96;
        for (int i = 0; i < revealed; i++) {
            m *= (double) (MINE_TILES - i) / (MINE_TILES - mines - i);
        }
        return Math.min(m, 1000);
    }

    // ---------- Crash ----------
    public static double crashPoint(Random r) {
        double p = 0.96 / (1.0 - r.nextDouble());
        return Math.max(1.0, Math.min(100.0, Math.floor(p * 100) / 100.0));
    }

    // ---------- Blackjack (Karten 1-13, unendliches Deck) ----------
    public static int card(Random r) {
        return 1 + r.nextInt(13);
    }

    public static int handValue(List<Integer> cards) {
        int sum = 0;
        boolean ace = false;
        for (int c : cards) {
            sum += Math.min(c, 10);
            if (c == 1) ace = true;
        }
        return ace && sum + 10 <= 21 ? sum + 10 : sum;
    }

    public static List<Integer> dealerPlay(List<Integer> dealer, Random r) {
        List<Integer> hand = new ArrayList<>(dealer);
        while (handValue(hand) < 17) hand.add(card(r));
        return hand;
    }

    /** Auszahlungsfaktor bezogen auf den Einsatz: 0, 1 (Unentschieden), 2 oder 2.5. */
    public static double blackjackMultiplier(List<Integer> player, List<Integer> dealer) {
        int p = handValue(player), d = handValue(dealer);
        boolean pbj = p == 21 && player.size() == 2;
        boolean dbj = d == 21 && dealer.size() == 2;
        if (p > 21) return 0;
        if (pbj) return dbj ? 1 : 2.5;
        if (dbj) return 0;
        if (d > 21 || p > d) return 2;
        return p == d ? 1 : 0;
    }

    public static long payout(long bet, double multiplier) {
        return (long) Math.floor(bet * multiplier + 1e-9);
    }
}
