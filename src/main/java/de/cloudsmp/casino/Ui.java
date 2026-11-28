package de.cloudsmp.casino;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

public final class Ui {
    private Ui() {}

    public static MutableComponent text(String s, ChatFormatting color) {
        return Component.literal(s).withStyle(style -> style.withColor(color).withItalic(false));
    }

    public static ItemStack icon(Item item, String name, ChatFormatting color, String... lore) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, text(name, color));
        if (lore.length > 0) {
            List<Component> lines = new ArrayList<>();
            for (String l : lore) lines.add(text(l, ChatFormatting.GRAY));
            stack.set(DataComponents.LORE, new ItemLore(lines));
        }
        return stack;
    }

    public static void msg(ServerPlayer p, String s, ChatFormatting color) {
        p.sendSystemMessage(text("[Casino] ", ChatFormatting.GOLD).append(text(s, color)));
    }

    private static void sound(ServerPlayer p, SoundEvent sound, float pitch) {
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                SoundSource.MASTER, p.getX(), p.getY(), p.getZ(), 0.7f, pitch, p.getRandom().nextLong()));
    }

    public static void click(ServerPlayer p) { sound(p, SoundEvents.NOTE_BLOCK_HAT.value(), 1.2f); }
    public static void win(ServerPlayer p) { sound(p, SoundEvents.PLAYER_LEVELUP, 1.2f); }
    public static void lose(ServerPlayer p) { sound(p, SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f); }
}
