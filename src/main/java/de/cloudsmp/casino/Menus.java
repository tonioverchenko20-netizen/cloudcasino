package de.cloudsmp.casino;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class Menus {
    private Menus() {}

    /** Spiele mit Animation: Ergebnis steht beim Start fest, Auszahlung am Ende. */
    abstract static class Animated extends GameMenu {
        private int ticks;

        Animated(int id, Inventory inv, ServerPlayer p) {
            super(id, inv, p);
        }

        protected void animate() {
            ticks = 40;
        }

        protected abstract void frame();

        protected abstract void reveal();

        @Override
        public void tick() {
            if (!running()) return;
            ticks--;
            if (ticks <= 0) reveal();
            else if (ticks % 4 == 0) {
                frame();
                Ui.click(player);
            }
        }

        @Override
        public void settle() {
            if (running()) reveal();
        }
    }

    // ===================== SLOTS =====================
    static class Slots extends Animated {
        private static final Item[] SYMBOLS = {Items.COAL, Items.IRON_INGOT, Items.GOLD_INGOT,
                Items.EMERALD, Items.DIAMOND, Items.NETHER_STAR};
        private static final String[] NAMES = {"Kohle", "Eisen", "Gold", "Smaragd", "Diamant", "Netherstern"};
        private final int[] result = new int[3];

        Slots(int id, Inventory inv, ServerPlayer p) {
            super(id, inv, p);
            fill();
            for (int i = 0; i < 3; i++) symbol(i, 5);
            String[] table = new String[8];
            for (int i = 0; i < 6; i++) table[i] = "3x " + NAMES[i] + ": x" + (int) Games.SLOT_TRIPLE[i];
            table[6] = "2 gleiche: x" + Games.SLOT_PAIR;
            table[7] = "3 Netherstern ab " + CloudCasino.config.jackpotMinEinsatz + " Einsatz: JACKPOT";
            set(8, Ui.icon(Items.BOOK, "Gewinntabelle", ChatFormatting.YELLOW, table));
            button();
            drawBar();
        }

        private void button() {
            set(31, Ui.icon(Items.LEVER, "DREHEN", ChatFormatting.GREEN, "Jackpot: " + CloudCasino.bank.data.jackpot));
        }

        private void symbol(int reel, int s) {
            set(12 + reel, Ui.icon(SYMBOLS[s], NAMES[s], ChatFormatting.AQUA));
        }

        @Override
        protected void onGameClick(int slot, boolean right) {
            if (slot != 31 || !start()) return;
            Config c = CloudCasino.config;
            CloudCasino.bank.data.jackpot += (long) Math.floor(stake * c.jackpotAnteil);
            for (int i = 0; i < 3; i++) result[i] = Games.slotSymbol(RANDOM);
            animate();
        }

        @Override
        protected void frame() {
            for (int i = 0; i < 3; i++) symbol(i, RANDOM.nextInt(SYMBOLS.length));
        }

        @Override
        protected void reveal() {
            for (int i = 0; i < 3; i++) symbol(i, result[i]);
            long jackpot = 0;
            if (result[0] == 5 && result[1] == 5 && result[2] == 5 && stake >= CloudCasino.config.jackpotMinEinsatz) {
                jackpot = CloudCasino.bank.data.jackpot;
                CloudCasino.bank.data.jackpot = CloudCasino.config.jackpotStart;
                CloudCasino.broadcast(player.getScoreboardName() + " hat den JACKPOT geknackt: " + jackpot + " Chips!");
            }
            finish(Games.slotMultiplier(result[0], result[1], result[2]), jackpot);
            button();
        }
    }

    // ===================== ROULETTE =====================
    static class RouletteMenu extends Animated {
        private Games.Roulette type;
        private int number = 7;
        private int result;

        RouletteMenu(int id, Inventory inv, ServerPlayer p) {
            super(id, inv, p);
            fill();
            set(13, Ui.icon(Items.ENDER_PEARL, "Wähle deine Wette", ChatFormatting.WHITE));
            set(28, Ui.icon(Items.RED_WOOL, "Rot (x2)", ChatFormatting.RED));
            set(29, Ui.icon(Items.BLACK_WOOL, "Schwarz (x2)", ChatFormatting.DARK_GRAY));
            set(30, Ui.icon(Items.WHITE_WOOL, "Gerade (x2)", ChatFormatting.WHITE));
            set(31, Ui.icon(Items.LIGHT_GRAY_WOOL, "Ungerade (x2)", ChatFormatting.GRAY));
            set(32, Ui.icon(Items.COPPER_INGOT, "1-12 (x3)", ChatFormatting.GOLD));
            set(33, Ui.icon(Items.IRON_INGOT, "13-24 (x3)", ChatFormatting.GOLD));
            set(34, Ui.icon(Items.GOLD_INGOT, "25-36 (x3)", ChatFormatting.GOLD));
            numberButton();
            drawBar();
        }

        private void numberButton() {
            set(40, Ui.icon(Items.TARGET, "Auf Zahl " + number + " setzen (x36)", ChatFormatting.GREEN));
            set(39, Ui.icon(Items.STONE_BUTTON, "Zahl -", ChatFormatting.YELLOW, "Rechtsklick: -10"));
            set(41, Ui.icon(Items.OAK_BUTTON, "Zahl +", ChatFormatting.YELLOW, "Rechtsklick: +10"));
        }

        private void ball(int n) {
            Item item = n == 0 ? Items.LIME_WOOL : Games.isRed(n) ? Items.RED_WOOL : Items.BLACK_WOOL;
            set(13, Ui.icon(item, "Kugel: " + n, ChatFormatting.WHITE));
        }

        @Override
        protected void onGameClick(int slot, boolean right) {
            if (running()) return;
            if (slot == 39 || slot == 41) {
                int step = (right ? 10 : 1) * (slot == 39 ? -1 : 1);
                number = Math.floorMod(number + step, 37);
                numberButton();
                return;
            }
            Games.Roulette pick;
            if (slot >= 28 && slot <= 34) pick = Games.Roulette.values()[slot - 28];
            else if (slot == 40) pick = Games.Roulette.ZAHL;
            else return;
            if (!start()) return;
            type = pick;
            result = RANDOM.nextInt(37);
            animate();
        }

        @Override
        protected void frame() {
            ball(RANDOM.nextInt(37));
        }

        @Override
        protected void reveal() {
            ball(result);
            finish(Games.rouletteMultiplier(type, number, result));
        }
    }

    // ===================== WÜRFEL =====================
    static class Dice extends Animated {
        private int pick, a, b;

        Dice(int id, Inventory inv, ServerPlayer p) {
            super(id, inv, p);
            fill();
            die(12, 1);
            die(14, 1);
            set(29, Ui.icon(Items.BLUE_WOOL, "Unter 7 (x2.3)", ChatFormatting.BLUE));
            set(31, Ui.icon(Items.YELLOW_WOOL, "Genau 7 (x5.75)", ChatFormatting.YELLOW));
            set(33, Ui.icon(Items.ORANGE_WOOL, "Über 7 (x2.3)", ChatFormatting.GOLD));
            drawBar();
        }

        private void die(int slot, int value) {
            var stack = Ui.icon(Items.BONE_BLOCK, "Würfel: " + value, ChatFormatting.WHITE);
            stack.setCount(value);
            set(slot, stack);
        }

        @Override
        protected void onGameClick(int slot, boolean right) {
            if ((slot != 29 && slot != 31 && slot != 33) || !start()) return;
            pick = (slot - 29) / 2;
            a = 1 + RANDOM.nextInt(6);
            b = 1 + RANDOM.nextInt(6);
            animate();
        }

        @Override
        protected void frame() {
            die(12, 1 + RANDOM.nextInt(6));
            die(14, 1 + RANDOM.nextInt(6));
        }

        @Override
        protected void reveal() {
            die(12, a);
            die(14, b);
            finish(Games.diceMultiplier(pick, a + b));
        }
    }

    // ===================== MÜNZWURF =====================
    static class Coin extends Animated {
        private boolean pickHeads, heads;

        Coin(int id, Inventory inv, ServerPlayer p) {
            super(id, inv, p);
            fill();
            coin(true);
            set(29, Ui.icon(Items.GOLD_BLOCK, "Kopf (x1.95)", ChatFormatting.GOLD));
            set(33, Ui.icon(Items.IRON_BLOCK, "Zahl (x1.95)", ChatFormatting.WHITE));
            drawBar();
        }

        private void coin(boolean h) {
            set(13, Ui.icon(h ? Items.GOLD_INGOT : Items.IRON_INGOT, h ? "Kopf" : "Zahl", ChatFormatting.YELLOW));
        }

        @Override
        protected void onGameClick(int slot, boolean right) {
            if ((slot != 29 && slot != 33) || !start()) return;
            pickHeads = slot == 29;
            heads = RANDOM.nextBoolean();
            animate();
        }

        @Override
        protected void frame() {
            coin(RANDOM.nextBoolean());
        }

        @Override
        protected void reveal() {
            coin(heads);
            finish(heads == pickHeads ? Games.COINFLIP_MULTIPLIER : 0);
        }
    }

    // ===================== GLÜCKSRAD =====================
    static class Wheel extends Animated {
        private int result;

        Wheel(int id, Inventory inv, ServerPlayer p) {
            super(id, inv, p);
            fill();
            show(0);
            set(31, Ui.icon(Items.CLOCK, "DREHEN", ChatFormatting.GREEN));
            drawBar();
        }

        private void show(int offset) {
            for (int i = 0; i < 7; i++) {
                double m = Games.WHEEL[Math.floorMod(offset + i - 3, Games.WHEEL.length)];
                Item item = m == 0 ? Items.RED_CONCRETE : m < 1 ? Items.ORANGE_CONCRETE
                        : m < 2 ? Items.YELLOW_CONCRETE : m < 5 ? Items.LIME_CONCRETE : Items.DIAMOND_BLOCK;
                set(10 + i, Ui.icon(item, "x" + m, ChatFormatting.WHITE));
            }
            set(4, Ui.icon(Items.HOPPER, "Zeiger", ChatFormatting.YELLOW));
        }

        @Override
        protected void onGameClick(int slot, boolean right) {
            if (slot != 31 || !start()) return;
            result = RANDOM.nextInt(Games.WHEEL.length);
            animate();
        }

        @Override
        protected void frame() {
            show(RANDOM.nextInt(Games.WHEEL.length));
        }

        @Override
        protected void reveal() {
            show(result);
            finish(Games.WHEEL[result]);
        }
    }

    // ===================== BLACKJACK =====================
    static class Blackjack extends GameMenu {
        private final List<Integer> mine = new ArrayList<>();
        private final List<Integer> dealer = new ArrayList<>();

        Blackjack(int id, Inventory inv, ServerPlayer p) {
            super(id, inv, p);
            draw();
        }

        private static String name(int c) {
            return switch (c) {
                case 1 -> "Ass";
                case 11 -> "Bube";
                case 12 -> "Dame";
                case 13 -> "König";
                default -> String.valueOf(c);
            };
        }

        private void cards(int from, List<Integer> hand, boolean hideSecond) {
            for (int i = 0; i < Math.min(hand.size(), 9); i++) {
                boolean hidden = hideSecond && i == 1;
                set(from + i, Ui.icon(hidden ? Items.MAP : Items.PAPER,
                        hidden ? "Verdeckt" : name(hand.get(i)), ChatFormatting.WHITE));
            }
        }

        private void draw() {
            fill();
            cards(9, dealer, running());
            cards(27, mine, false);
            set(0, Ui.icon(Items.WITHER_SKELETON_SKULL,
                    running() || dealer.isEmpty() ? "Dealer" : "Dealer: " + Games.handValue(dealer), ChatFormatting.RED));
            set(18, Ui.icon(Items.PLAYER_HEAD,
                    mine.isEmpty() ? "Du" : "Du: " + Games.handValue(mine), ChatFormatting.GREEN));
            if (running()) {
                set(38, Ui.icon(Items.LIME_WOOL, "Karte ziehen", ChatFormatting.GREEN));
                set(40, Ui.icon(Items.RED_WOOL, "Halten", ChatFormatting.RED));
                if (mine.size() == 2) {
                    set(42, Ui.icon(Items.GOLD_BLOCK, "Verdoppeln", ChatFormatting.GOLD, "Einsatz x2, genau eine Karte"));
                }
            } else {
                set(40, Ui.icon(Items.PAPER, "Austeilen", ChatFormatting.GREEN));
            }
            drawBar();
        }

        @Override
        protected void onGameClick(int slot, boolean right) {
            if (!running()) {
                if (slot != 40 || !start()) return;
                mine.clear();
                dealer.clear();
                for (int i = 0; i < 2; i++) {
                    mine.add(Games.card(RANDOM));
                    dealer.add(Games.card(RANDOM));
                }
                if (Games.handValue(mine) == 21 || Games.handValue(dealer) == 21) stand();
                else draw();
                return;
            }
            if (slot == 38) {
                mine.add(Games.card(RANDOM));
                if (Games.handValue(mine) >= 21) stand();
                else draw();
            } else if (slot == 40) {
                stand();
            } else if (slot == 42 && mine.size() == 2) {
                if (!CloudCasino.bank.take(account(), stake)) {
                    Ui.msg(player, "Nicht genug Chips zum Verdoppeln.", ChatFormatting.RED);
                    return;
                }
                stake *= 2;
                mine.add(Games.card(RANDOM));
                stand();
            }
        }

        private void stand() {
            if (Games.handValue(mine) <= 21 && !(mine.size() == 2 && Games.handValue(mine) == 21)) {
                List<Integer> done = Games.dealerPlay(dealer, RANDOM);
                dealer.clear();
                dealer.addAll(done);
            }
            finish(Games.blackjackMultiplier(mine, dealer));
            draw();
        }

        @Override
        public void settle() {
            if (running()) stand();
        }
    }

    // ===================== MINES =====================
    static class Mines extends GameMenu {
        private final boolean[] bomb = new boolean[Games.MINE_TILES];
        private final boolean[] open = new boolean[Games.MINE_TILES];
        private int mines = 3;
        private int revealed;

        Mines(int id, Inventory inv, ServerPlayer p) {
            super(id, inv, p);
            draw(false);
        }

        private static int slotOf(int tile) {
            return (tile / 5) * 9 + 2 + tile % 5;
        }

        private void draw(boolean showBombs) {
            fill();
            for (int i = 0; i < Games.MINE_TILES; i++) {
                if (showBombs && bomb[i]) set(slotOf(i), Ui.icon(Items.TNT, "BOOM", ChatFormatting.RED));
                else if (open[i]) set(slotOf(i), Ui.icon(Items.DIAMOND, "Sicher", ChatFormatting.AQUA));
                else set(slotOf(i), Ui.icon(Items.STONE, running() ? "Aufdecken" : "Verdeckt", ChatFormatting.GRAY));
            }
            if (running()) {
                double m = Games.minesMultiplier(mines, revealed);
                set(17, Ui.icon(Items.EMERALD_BLOCK, "Auszahlen: " + Games.payout(stake, m), ChatFormatting.GREEN,
                        "Faktor x" + String.format("%.2f", m)));
            } else {
                set(8, Ui.icon(Items.GUNPOWDER, "Minen: " + mines, ChatFormatting.RED, "Links: +1   Rechts: -1"));
                set(17, Ui.icon(Items.LIME_WOOL, "Start", ChatFormatting.GREEN));
            }
            drawBar();
        }

        @Override
        protected void onGameClick(int slot, boolean right) {
            if (slot == 8 && !running()) {
                mines = Math.max(1, Math.min(24, mines + (right ? -1 : 1)));
                draw(false);
                return;
            }
            if (slot == 17) {
                if (running()) {
                    cashOut();
                } else if (start()) {
                    Arrays.fill(bomb, false);
                    Arrays.fill(open, false);
                    revealed = 0;
                    for (int placed = 0; placed < mines; ) {
                        int t = RANDOM.nextInt(Games.MINE_TILES);
                        if (!bomb[t]) {
                            bomb[t] = true;
                            placed++;
                        }
                    }
                    draw(false);
                }
                return;
            }
            int col = slot % 9 - 2;
            int row = slot / 9;
            if (!running() || col < 0 || col > 4 || row > 4) return;
            int tile = row * 5 + col;
            if (open[tile]) return;
            if (bomb[tile]) {
                finish(0);
                draw(true);
                return;
            }
            open[tile] = true;
            revealed++;
            Ui.click(player);
            if (revealed == Games.MINE_TILES - mines) cashOut();
            else draw(false);
        }

        private void cashOut() {
            finish(Games.minesMultiplier(mines, revealed));
            draw(true);
        }

        @Override
        public void settle() {
            if (running()) cashOut();
        }
    }

    // ===================== CRASH =====================
    static class Crash extends GameMenu {
        private double current, limit;
        private int ticks;

        Crash(int id, Inventory inv, ServerPlayer p) {
            super(id, inv, p);
            fill();
            screen(Items.FIREWORK_ROCKET, "Bereit", ChatFormatting.WHITE);
            button();
            drawBar();
        }

        private void screen(Item item, String text, ChatFormatting color) {
            set(13, Ui.icon(item, text, color));
        }

        private void button() {
            set(31, running()
                    ? Ui.icon(Items.EMERALD_BLOCK, "AUSZAHLEN: " + Games.payout(stake, current), ChatFormatting.GREEN)
                    : Ui.icon(Items.LIME_WOOL, "Start", ChatFormatting.GREEN));
        }

        @Override
        protected void onGameClick(int slot, boolean right) {
            if (slot != 31) return;
            if (running()) {
                cashOut();
            } else if (start()) {
                current = 1.0;
                ticks = 0;
                limit = Games.crashPoint(RANDOM);
                button();
            }
        }

        @Override
        public void tick() {
            if (!running() || ++ticks % 4 != 0) return;
            double next = Math.floor(current * 106) / 100.0;
            if (next >= limit) {
                screen(Items.TNT, "CRASH bei x" + String.format("%.2f", limit), ChatFormatting.RED);
                finish(0);
            } else {
                current = next;
                screen(Items.FIREWORK_ROCKET, "x" + String.format("%.2f", current), ChatFormatting.GOLD);
                Ui.click(player);
            }
            button();
        }

        private void cashOut() {
            screen(Items.EMERALD, "Ausgestiegen bei x" + String.format("%.2f", current), ChatFormatting.GREEN);
            // Vor dem ersten Schritt gibt es nur den Einsatz zurück, falls der Crashpunkt über 1.00 liegt.
            finish(limit > current ? current : 0);
            button();
        }

        @Override
        public void settle() {
            if (running()) cashOut();
        }
    }
}
