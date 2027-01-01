package com.critz.warps.config;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** Formats configured messages and plays configured sounds. */
public final class Messages {
    private final ConfigManager config;

    public Messages(ConfigManager config) {
        this.config = config;
    }

    public static Component parse(String text, TagResolver... resolvers) {
        return MiniMessage.miniMessage().deserialize(text, resolvers);
    }

    public void send(CommandSender to, String key, TagResolver... resolvers) {
        String body = config.get().getString("messages." + key, key);
        if (body.isEmpty()) {
            return;
        }
        to.sendMessage(parse(config.get().getString("messages.prefix", "") + body, resolvers));
    }

    public void play(Player player, String key) {
        String[] parts = config.get().getString("sounds." + key, "").trim().split("\\s+");
        if (parts[0].isEmpty() || !Key.parseable(parts[0])) {
            return;
        }
        player.playSound(Sound.sound(Key.key(parts[0]), Sound.Source.MASTER,
                number(parts, 1), number(parts, 2)));
    }

    private static float number(String[] parts, int index) {
        try {
            return parts.length > index ? Float.parseFloat(parts[index]) : 1f;
        } catch (NumberFormatException e) {
            return 1f;
        }
    }
}
