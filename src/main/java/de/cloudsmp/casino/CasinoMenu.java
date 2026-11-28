package de.cloudsmp.casino;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Random;
import java.util.function.BiFunction;

/** Truhen-GUI, aus der man nichts herausnehmen kann. */
public abstract class CasinoMenu extends ChestMenu {
    public static final Random RANDOM = new java.security.SecureRandom();

    protected final ServerPlayer player;
    protected final SimpleContainer gui;

    protected CasinoMenu(int id, Inventory inv, ServerPlayer player, int rows) {
        this(id, inv, player, rows, new SimpleContainer(rows * 9));
    }

    private CasinoMenu(int id, Inventory inv, ServerPlayer player, int rows, SimpleContainer gui) {
        super(rows == 6 ? MenuType.GENERIC_9x6 : MenuType.GENERIC_9x3, id, inv, gui, rows);
        this.player = player;
        this.gui = gui;
    }

    @FunctionalInterface
    public interface Factory {
        CasinoMenu create(int id, Inventory inv, ServerPlayer player);
    }

    public static void open(ServerPlayer p, String title, Factory factory) {
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> factory.create(id, inv, p),
                Ui.text(title, ChatFormatting.DARK_PURPLE)));
    }

    protected Bank.Account account() {
        return CloudCasino.bank.account(player.getUUID(), player.getScoreboardName());
    }

    protected void set(int slot, ItemStack stack) {
        gui.setItem(slot, stack);
    }

    protected void fill() {
        for (int i = 0; i < gui.getContainerSize(); i++) {
            set(i, Ui.icon(Items.GRAY_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY));
        }
    }

    protected abstract void onClick(int slot, boolean rightClick);

    /** Wird jeden Server-Tick aufgerufen. */
    public void tick() {}

    /** Laufendes Spiel abrechnen (GUI zu, Disconnect, Serverstopp). Mehrfach aufrufbar. */
    public void settle() {}

    @Override
    public void clicked(int slot, int button, ClickType type, Player who) {
        if (type == ClickType.PICKUP && slot >= 0 && slot < gui.getContainerSize()) {
            onClick(slot, button == 1);
        }
        // super wird nie aufgerufen: kein Item kann bewegt werden.
        sendAllDataToRemote();
    }

    @Override
    public ItemStack quickMoveStack(Player who, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player who) {
        return true;
    }

    @Override
    public void removed(Player who) {
        settle();
        super.removed(who);
    }
}
