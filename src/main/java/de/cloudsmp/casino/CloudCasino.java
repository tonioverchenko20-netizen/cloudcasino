package de.cloudsmp.casino;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CloudCasino implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("cloudcasino");
    public static Config config;
    public static Bank bank;
    private static MinecraftServer server;

    private record Duel(UUID challenger, long amount, long expires) {}

    private static final Map<UUID, Duel> DUELS = new HashMap<>(); // Schlüssel: Herausgeforderter
    private static long ticks;
    private static long lottoTicks;

    @Override
    public void onInitialize() {
        config = Config.load();

        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            bank = new Bank(s.getWorldPath(LevelResource.ROOT).resolve("cloudcasino-data.json"), config);
            DUELS.clear();
            lottoTicks = 0;
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) settle(p);
            if (bank != null) bank.save();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            if (bank != null) bank.save();
            bank = null;
            server = null;
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> {
            ServerPlayer p = handler.getPlayer();
            bank.account(p.getUUID(), p.getScoreboardName());
            Ui.msg(p, "Willkommen! /casino öffnet das Casino, /daily gibt Gratis-Chips.", ChatFormatting.YELLOW);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, s) -> {
            settle(handler.getPlayer());
            if (bank != null) bank.save();
        });
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        registerCommands();
    }

    private static void settle(ServerPlayer p) {
        if (bank != null && p.containerMenu instanceof CasinoMenu menu) menu.settle();
    }

    private void tick(MinecraftServer s) {
        if (bank == null) return;
        ticks++;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.containerMenu instanceof CasinoMenu menu) menu.tick();
        }
        if (++lottoTicks >= config.lottoMinuten * 1200L) {
            lottoTicks = 0;
            drawLotto();
        }
        if (ticks % 1200 == 0) bank.save();
    }

    // ---------- Gemeinsame Aktionen ----------
    private static Bank.Account acc(ServerPlayer p) {
        return bank.account(p.getUUID(), p.getScoreboardName());
    }

    public static void broadcast(String text) {
        server.getPlayerList().broadcastSystemMessage(
                Ui.text("[Casino] " + text, ChatFormatting.LIGHT_PURPLE), false);
    }

    public static void recordResult(ServerPlayer p, Bank.Account a, long bet, long payout) {
        a.games++;
        a.wagered += bet;
        a.paidOut += payout;
        bank.add(a, payout);
        long profit = payout - bet;
        a.biggestWin = Math.max(a.biggestWin, profit);
        if (profit > 0) {
            Ui.msg(p, "Gewonnen! +" + profit + " Chips", ChatFormatting.GREEN);
            Ui.win(p);
            if (profit >= config.grossGewinnAnsage) {
                broadcast(p.getScoreboardName() + " hat " + profit + " Chips gewonnen!");
            }
        } else if (profit == 0) {
            Ui.msg(p, "Einsatz zurück.", ChatFormatting.YELLOW);
        } else {
            Ui.msg(p, "Verloren: " + profit + " Chips", ChatFormatting.RED);
            Ui.lose(p);
        }
    }

    public static void claimDaily(ServerPlayer p) {
        Bank.Account a = acc(p);
        long got = bank.daily(a);
        if (got == 0) Ui.msg(p, "Schon abgeholt. Komm morgen wieder!", ChatFormatting.RED);
        else Ui.msg(p, "+" + got + " Chips (Serie " + a.streak + "/7)", ChatFormatting.GREEN);
    }

    public static void deposit(ServerPlayer p, int max) {
        if (!config.diamantTausch) return;
        var inv = p.getInventory();
        int taken = 0;
        for (int i = 0; i < inv.getContainerSize() && taken < max; i++) {
            ItemStack stack = inv.getItem(i);
            // Nur normale Diamanten ohne eigene Daten (kein umbenanntes Server-Item)
            if (!ItemStack.isSameItemSameComponents(stack, new ItemStack(Items.DIAMOND))) continue;
            int n = Math.min(stack.getCount(), max - taken);
            stack.shrink(n);
            taken += n;
        }
        if (taken == 0) {
            Ui.msg(p, "Du hast keine Diamanten dabei.", ChatFormatting.RED);
            return;
        }
        inv.setChanged();
        bank.add(acc(p), taken * config.chipsProDiamant);
        bank.save();
        Ui.msg(p, taken + " Diamanten eingezahlt.", ChatFormatting.GREEN);
    }

    public static void withdraw(ServerPlayer p, int max) {
        if (!config.diamantTausch || !config.diamantAuszahlen) return;
        Bank.Account a = acc(p);
        int n = (int) Math.min(max, a.chips / config.auszahlPreisDiamant);
        if (n <= 0 || !bank.take(a, n * config.auszahlPreisDiamant)) {
            Ui.msg(p, "Nicht genug Chips.", ChatFormatting.RED);
            return;
        }
        for (int left = n; left > 0; ) {
            ItemStack stack = new ItemStack(Items.DIAMOND, Math.min(64, left));
            left -= stack.getCount();
            if (!p.getInventory().add(stack) && !stack.isEmpty()) p.drop(stack, false);
        }
        bank.save();
        Ui.msg(p, n + " Diamanten ausgezahlt.", ChatFormatting.GREEN);
    }

    public static void buyTickets(ServerPlayer p, int n) {
        String key = p.getUUID().toString();
        int owned = bank.data.tickets.getOrDefault(key, 0);
        n = Math.min(n, config.maxLose - owned);
        if (n <= 0) {
            Ui.msg(p, "Maximal " + config.maxLose + " Lose pro Ziehung.", ChatFormatting.RED);
            return;
        }
        long price = n * config.losPreis;
        if (!bank.take(acc(p), price)) {
            Ui.msg(p, "Nicht genug Chips.", ChatFormatting.RED);
            return;
        }
        bank.data.tickets.put(key, owned + n);
        bank.data.lottoPot += price;
        Ui.msg(p, n + " Los(e) gekauft. Pott: " + bank.data.lottoPot, ChatFormatting.GREEN);
    }

    private static void drawLotto() {
        // Bei nur einem Teilnehmer wird der Pott in die nächste Runde übernommen.
        if (bank.data.tickets.size() < 2) return;
        int total = bank.data.tickets.values().stream().mapToInt(Integer::intValue).sum();
        int x = CasinoMenu.RANDOM.nextInt(total);
        for (var e : bank.data.tickets.entrySet()) {
            x -= e.getValue();
            if (x < 0) {
                Bank.Account winner = bank.account(UUID.fromString(e.getKey()), null);
                long pot = bank.data.lottoPot;
                bank.add(winner, pot);
                broadcast("Lotto: " + winner.name + " gewinnt " + pot + " Chips!");
                break;
            }
        }
        bank.data.tickets.clear();
        bank.data.lottoPot = 0;
        bank.markDirty();
        bank.save();
    }

    // ---------- PvP-Münzwurf ----------
    private static int challenge(ServerPlayer from, ServerPlayer to, long amount) {
        if (from == to) {
            Ui.msg(from, "Du kannst dich nicht selbst herausfordern.", ChatFormatting.RED);
            return 0;
        }
        if (amount < config.minEinsatz || amount > config.maxEinsatz) {
            Ui.msg(from, "Einsatz: " + config.minEinsatz + " bis " + config.maxEinsatz, ChatFormatting.RED);
            return 0;
        }
        if (acc(from).chips < amount) {
            Ui.msg(from, "Nicht genug Chips.", ChatFormatting.RED);
            return 0;
        }
        Duel old = DUELS.get(to.getUUID());
        if (old != null && old.expires() > ticks) {
            Ui.msg(from, "Dieser Spieler hat schon eine offene Anfrage.", ChatFormatting.RED);
            return 0;
        }
        DUELS.put(to.getUUID(), new Duel(from.getUUID(), amount, ticks + 1200));
        Ui.msg(from, "Anfrage an " + to.getScoreboardName() + " gesendet.", ChatFormatting.YELLOW);
        Ui.msg(to, from.getScoreboardName() + " fordert dich zum Münzwurf um " + amount
                + " Chips! /coinflip annehmen oder /coinflip ablehnen (60s)", ChatFormatting.YELLOW);
        return 1;
    }

    private static int answer(ServerPlayer p, boolean accept) {
        Duel d = DUELS.remove(p.getUUID());
        if (d == null || d.expires() <= ticks) {
            Ui.msg(p, "Keine offene Anfrage.", ChatFormatting.RED);
            return 0;
        }
        ServerPlayer other = server.getPlayerList().getPlayer(d.challenger());
        if (!accept) {
            if (other != null) Ui.msg(other, p.getScoreboardName() + " hat abgelehnt.", ChatFormatting.RED);
            Ui.msg(p, "Abgelehnt.", ChatFormatting.YELLOW);
            return 1;
        }
        if (other == null || acc(other).chips < d.amount() || acc(p).chips < d.amount()) {
            Ui.msg(p, "Duell nicht möglich (offline oder zu wenig Chips).", ChatFormatting.RED);
            return 0;
        }
        bank.take(acc(other), d.amount());
        bank.take(acc(p), d.amount());
        boolean challengerWins = CasinoMenu.RANDOM.nextBoolean();
        ServerPlayer winner = challengerWins ? other : p;
        ServerPlayer loser = challengerWins ? p : other;
        recordResult(winner, acc(winner), d.amount(), d.amount() * 2);
        recordResult(loser, acc(loser), d.amount(), 0);
        broadcast(winner.getScoreboardName() + " besiegt " + loser.getScoreboardName()
                + " im Münzwurf um " + d.amount() + " Chips!");
        return 1;
    }

    // ---------- Befehle ----------
    private interface PlayerAction {
        int run(ServerPlayer p) throws CommandSyntaxException;
    }

    private static int player(CommandContext<CommandSourceStack> ctx, PlayerAction action)
            throws CommandSyntaxException {
        return action.run(ctx.getSource().getPlayerOrException());
    }

    private void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
            dispatcher.register(Commands.literal("casino")
                    .executes(c -> player(c, p -> { LobbyMenu.show(p); return 1; }))
                    .then(Commands.literal("admin")
                            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                            .then(Commands.literal("reload").executes(c -> {
                                config = Config.load();
                                c.getSource().sendSystemMessage(Ui.text("Config neu geladen.", ChatFormatting.GREEN));
                                return 1;
                            }))
                            .then(Commands.literal("give")
                                    .then(Commands.argument("spieler", EntityArgument.player())
                                            .then(Commands.argument("menge", LongArgumentType.longArg(-1_000_000_000L, 1_000_000_000L))
                                                    .executes(c -> {
                                                        ServerPlayer t = EntityArgument.getPlayer(c, "spieler");
                                                        long n = LongArgumentType.getLong(c, "menge");
                                                        bank.add(acc(t), n);
                                                        c.getSource().sendSystemMessage(Ui.text(
                                                                t.getScoreboardName() + " hat jetzt " + acc(t).chips + " Chips.",
                                                                ChatFormatting.GREEN));
                                                        return 1;
                                                    }))))));

            dispatcher.register(Commands.literal("chips").executes(c -> player(c, p -> {
                Ui.msg(p, "Du hast " + acc(p).chips + " Chips.", ChatFormatting.GREEN);
                return 1;
            })));

            dispatcher.register(Commands.literal("daily")
                    .executes(c -> player(c, p -> { claimDaily(p); return 1; })));

            dispatcher.register(Commands.literal("chipspay")
                    .then(Commands.argument("spieler", EntityArgument.player())
                            .then(Commands.argument("menge", LongArgumentType.longArg(1))
                                    .executes(c -> player(c, p -> {
                                        ServerPlayer to = EntityArgument.getPlayer(c, "spieler");
                                        long n = LongArgumentType.getLong(c, "menge");
                                        if (to == p || !bank.take(acc(p), n)) {
                                            Ui.msg(p, "Überweisung nicht möglich.", ChatFormatting.RED);
                                            return 0;
                                        }
                                        bank.add(acc(to), n);
                                        Ui.msg(p, n + " Chips an " + to.getScoreboardName() + " gesendet.", ChatFormatting.GREEN);
                                        Ui.msg(to, p.getScoreboardName() + " hat dir " + n + " Chips gesendet.", ChatFormatting.GREEN);
                                        return 1;
                                    })))));

            dispatcher.register(Commands.literal("casinotop").executes(c -> player(c, p -> {
                int i = 1;
                for (Bank.Account a : bank.top(10)) Ui.msg(p, i++ + ". " + a.name + ": " + a.chips, ChatFormatting.YELLOW);
                return 1;
            })));

            dispatcher.register(Commands.literal("lotto")
                    .executes(c -> player(c, p -> {
                        long minutes = (config.lottoMinuten * 1200L - lottoTicks) / 1200 + 1;
                        Ui.msg(p, "Pott: " + bank.data.lottoPot + " | Deine Lose: "
                                + bank.data.tickets.getOrDefault(p.getUUID().toString(), 0)
                                + " | Ziehung in ca. " + minutes + " min (ab 2 Teilnehmern)", ChatFormatting.LIGHT_PURPLE);
                        return 1;
                    }))
                    .then(Commands.literal("kaufen")
                            .then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 1000))
                                    .executes(c -> player(c, p -> {
                                        buyTickets(p, IntegerArgumentType.getInteger(c, "anzahl"));
                                        return 1;
                                    })))));

            dispatcher.register(Commands.literal("coinflip")
                    .then(Commands.literal("annehmen").executes(c -> player(c, p -> answer(p, true))))
                    .then(Commands.literal("ablehnen").executes(c -> player(c, p -> answer(p, false))))
                    .then(Commands.argument("spieler", EntityArgument.player())
                            .then(Commands.argument("einsatz", LongArgumentType.longArg(1))
                                    .executes(c -> player(c, p -> challenge(p,
                                            EntityArgument.getPlayer(c, "spieler"),
                                            LongArgumentType.getLong(c, "einsatz")))))));
        });
    }
}
