package de.cloudsmp.casino;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;

/**
 * Basis für alle Spiele (6 Reihen). Unterste Reihe: Zurück, Einsatzwahl, Kontostand.
 * Ein Einsatz wird beim Start abgebucht und genau einmal in finish() abgerechnet.
 */
public abstract class GameMenu extends CasinoMenu {
    protected long stake;      // 0 = kein Spiel läuft

    protected GameMenu(int id, Inventory inv, ServerPlayer p) {
        super(id, inv, p, 6);
    }

    protected boolean running() {
        return stake > 0;
    }

    protected long bet() {
        Config c = CloudCasino.config;
        return Math.max(c.minEinsatz, Math.min(account().bet, c.maxEinsatz));
    }

    protected void drawBar() {
        Bank.Account a = account();
        for (int i = 45; i < 54; i++) set(i, Ui.icon(Items.BLACK_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY));
        set(45, Ui.icon(Items.ARROW, "Zurück", ChatFormatting.YELLOW));
        set(46, Ui.icon(Items.RED_DYE, "-100", ChatFormatting.RED));
        set(47, Ui.icon(Items.PINK_DYE, "-10", ChatFormatting.RED));
        set(48, Ui.icon(Items.GOLD_INGOT, "Einsatz: " + bet(), ChatFormatting.GOLD,
                "Linksklick: verdoppeln", "Rechtsklick: halbieren"));
        set(49, Ui.icon(Items.LIME_DYE, "+10", ChatFormatting.GREEN));
        set(50, Ui.icon(Items.GREEN_DYE, "+100", ChatFormatting.GREEN));
        set(51, Ui.icon(Items.BLAZE_POWDER, "Max-Einsatz", ChatFormatting.LIGHT_PURPLE));
        set(53, Ui.icon(Items.EMERALD, "Chips: " + a.chips, ChatFormatting.GREEN));
    }

    private void changeBet(long value) {
        Config c = CloudCasino.config;
        account().bet = Math.max(c.minEinsatz, Math.min(value, c.maxEinsatz));
        CloudCasino.bank.markDirty();
        Ui.click(player);
        drawBar();
    }

    @Override
    protected void onClick(int slot, boolean right) {
        if (slot < 45) {
            onGameClick(slot, right);
            return;
        }
        if (running()) return;
        switch (slot) {
            case 45 -> LobbyMenu.show(player);
            case 46 -> changeBet(bet() - 100);
            case 47 -> changeBet(bet() - 10);
            case 48 -> changeBet(right ? bet() / 2 : bet() * 2);
            case 49 -> changeBet(bet() + 10);
            case 50 -> changeBet(bet() + 100);
            case 51 -> changeBet(Math.min(account().chips, CloudCasino.config.maxEinsatz));
            default -> {}
        }
    }

    protected abstract void onGameClick(int slot, boolean right);

    /** Bucht den Einsatz ab. */
    protected boolean start() {
        if (running()) return false;
        long amount = bet();
        if (!CloudCasino.bank.take(account(), amount)) {
            Ui.msg(player, "Nicht genug Chips! /daily holt dir neue.", ChatFormatting.RED);
            Ui.lose(player);
            return false;
        }
        stake = amount;
        drawBar();
        return true;
    }

    protected void finish(double multiplier) {
        finish(multiplier, 0);
    }

    protected void finish(double multiplier, long extra) {
        if (!running()) return;
        long bet = stake;
        stake = 0;
        CloudCasino.recordResult(player, account(), bet, Games.payout(bet, multiplier) + extra);
        drawBar();
    }
}
