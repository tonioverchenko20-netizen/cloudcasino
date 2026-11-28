package de.cloudsmp.casino;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;

import java.util.List;

public class LobbyMenu extends CasinoMenu {
    private LobbyMenu(int id, Inventory inv, ServerPlayer p) {
        super(id, inv, p, 3);
        draw();
    }

    public static void show(ServerPlayer p) {
        open(p, "CloudSMP Casino", LobbyMenu::new);
    }

    private void draw() {
        fill();
        Bank.Account a = account();
        set(1, Ui.icon(Items.NETHER_STAR, "Slots", ChatFormatting.AQUA, "Jackpot: " + CloudCasino.bank.data.jackpot));
        set(2, Ui.icon(Items.REDSTONE, "Roulette", ChatFormatting.RED, "Farbe, Dutzend oder Zahl"));
        set(3, Ui.icon(Items.PAPER, "Blackjack", ChatFormatting.WHITE, "Schlage den Dealer"));
        set(4, Ui.icon(Items.TNT, "Mines", ChatFormatting.DARK_RED, "Finde Diamanten, meide TNT"));
        set(5, Ui.icon(Items.FIREWORK_ROCKET, "Crash", ChatFormatting.GOLD, "Auszahlen bevor es knallt"));
        set(6, Ui.icon(Items.BONE_BLOCK, "Würfel", ChatFormatting.YELLOW, "Unter, genau oder über 7"));
        set(7, Ui.icon(Items.SUNFLOWER, "Münzwurf", ChatFormatting.YELLOW, "Duell: /coinflip <Spieler> <Einsatz>"));
        set(13, Ui.icon(Items.CLOCK, "Glücksrad", ChatFormatting.LIGHT_PURPLE, "Bis zu x5"));
        set(18, Ui.icon(Items.EMERALD, "Chips: " + a.chips, ChatFormatting.GREEN));
        set(19, Ui.icon(Items.CHEST, "Tagesbonus", ChatFormatting.GREEN, "Serie: " + a.streak + "/7"));
        set(20, Ui.icon(Items.BOOK, "Deine Statistik", ChatFormatting.AQUA,
                "Spiele: " + a.games, "Gesetzt: " + a.wagered,
                "Ausgezahlt: " + a.paidOut, "Größter Gewinn: " + a.biggestWin));
        List<Bank.Account> top = CloudCasino.bank.top(5);
        String[] lines = new String[top.size()];
        for (int i = 0; i < lines.length; i++) lines[i] = (i + 1) + ". " + top.get(i).name + ": " + top.get(i).chips;
        set(21, Ui.icon(Items.PLAYER_HEAD, "Bestenliste", ChatFormatting.GOLD, lines));
        set(22, Ui.icon(Items.NAME_TAG, "Lotto-Los kaufen", ChatFormatting.LIGHT_PURPLE,
                "Preis: " + CloudCasino.config.losPreis, "Pott: " + CloudCasino.bank.data.lottoPot));
        if (CloudCasino.config.diamantTausch) {
            set(25, Ui.icon(Items.DIAMOND, "Einzahlen", ChatFormatting.AQUA,
                    "1 Diamant = " + CloudCasino.config.chipsProDiamant + " Chips",
                    "Links: 1   Rechts: bis 64"));
        }
        if (CloudCasino.config.diamantTausch && CloudCasino.config.diamantAuszahlen) {
            set(26, Ui.icon(Items.DIAMOND_BLOCK, "Auszahlen", ChatFormatting.AQUA,
                    CloudCasino.config.auszahlPreisDiamant + " Chips = 1 Diamant",
                    "Links: 1   Rechts: bis 64"));
        }
    }

    @Override
    protected void onClick(int slot, boolean right) {
        Ui.click(player);
        switch (slot) {
            case 1 -> open(player, "Slots", Menus.Slots::new);
            case 2 -> open(player, "Roulette", Menus.RouletteMenu::new);
            case 3 -> open(player, "Blackjack", Menus.Blackjack::new);
            case 4 -> open(player, "Mines", Menus.Mines::new);
            case 5 -> open(player, "Crash", Menus.Crash::new);
            case 6 -> open(player, "Würfel", Menus.Dice::new);
            case 7 -> open(player, "Münzwurf", Menus.Coin::new);
            case 13 -> open(player, "Glücksrad", Menus.Wheel::new);
            case 19 -> { CloudCasino.claimDaily(player); draw(); }
            case 22 -> { CloudCasino.buyTickets(player, 1); draw(); }
            case 25 -> { CloudCasino.deposit(player, right ? 64 : 1); draw(); }
            case 26 -> { CloudCasino.withdraw(player, right ? 64 : 1); draw(); }
            default -> {}
        }
    }
}
