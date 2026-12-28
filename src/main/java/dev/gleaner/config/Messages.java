package dev.gleaner.config;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

public final class Messages {

    public static final int MESSAGES_VERSION = 1;

    private static final List<String> REQUIRED_KEYS = List.of(
            "common.no-permission",
            "common.unknown-subcommand",
            "common.usage",
            "common.separator",
            "common.none",
            "common.on",
            "common.off",
            "common.save-failed",
            "command.doctor.description",
            "command.doctor.usage",
            "command.advise.description",
            "command.advise.usage",
            "command.dryrun.description",
            "command.reload.description",
            "command.reload.usage",
            "command.debug.description",
            "help.header",
            "help.entry",
            "help.no-commands",
            "doctor.header",
            "doctor.version",
            "doctor.dryrun",
            "doctor.budget",
            "doctor.conflicts",
            "doctor.conflicts-none",
            "doctor.disabled",
            "doctor.disabled-none",
            "doctor.guard",
            "doctor.guard-none",
            "doctor.database",
            "doctor.database-bad",
            "doctor.database-error-fallback",
            "feature.gleaning",
            "feature.villager-slumber",
            "dryrun.enabled",
            "dryrun.disabled",
            "dryrun.usage",
            "reload.done",
            "reload.failed",
            "debug.on",
            "debug.off",
            "debug.usage",
            "advise.header",
            "advise.header-note",
            "advise.spigot-missing",
            "advise.spigot-invalid",
            "advise.paper-missing",
            "advise.paper-invalid",
            "advise.setting-missing",
            "advise.item-merge-current",
            "advise.item-merge-low",
            "advise.item-merge-ok",
            "advise.item-despawn-current",
            "advise.item-despawn-lower",
            "advise.item-despawn-ok",
            "advise.villager-poi-current",
            "advise.villager-poi-suggest",
            "advise.villager-poi-ok",
            "advise.villager-sensor-current",
            "advise.villager-sensor-suggest",
            "advise.villager-sensor-ok",
            "advise.footer",
            "console.dry-run-on",
            "console.dry-run-off",
            "console.conflict-gleaning",
            "console.conflict-villager-slumber",
            "console.conflict-mob-stackers",
            "console.database-failed");

    private final YamlConfiguration yaml;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public Messages(YamlConfiguration yaml) throws ConfigValidationException {
        List<String> errors = new ArrayList<>();
        Object version = yaml.get("messages-version");
        if (!(version instanceof Integer value) || value != MESSAGES_VERSION) {
            errors.add("messages-version: expected the integer " + MESSAGES_VERSION + ", got '" + version + "'");
        }
        for (String key : REQUIRED_KEYS) {
            if (!(yaml.get(key) instanceof String)) {
                errors.add(key + ": expected a text message, got '" + yaml.get(key) + "'");
            }
        }
        if (!errors.isEmpty()) {
            throw new ConfigValidationException(errors);
        }
        this.yaml = yaml;
    }

    public Component get(String key, Object... placeholders) {
        return miniMessage.deserialize(format(key, placeholders));
    }

    public void send(CommandSender sender, String key, Object... placeholders) {
        sender.sendMessage(get(key, placeholders));
    }

    public String plainText(String key, Object... placeholders) {
        if (placeholders.length % 2 != 0) {
            throw new IllegalArgumentException("Placeholders must be name/value pairs");
        }
        String result = miniMessage.stripTags(raw(key));
        for (int index = 0; index < placeholders.length; index += 2) {
            result = result.replace("%" + placeholders[index] + "%", String.valueOf(placeholders[index + 1]));
        }
        return result;
    }

    private String format(String key, Object... placeholders) {
        return formatRaw(raw(key), placeholders);
    }

    private String raw(String key) {
        String value = yaml.getString(key);
        if (value == null) {
            throw new IllegalArgumentException("Missing message key: " + key);
        }
        return value;
    }

    private String formatRaw(String raw, Object... placeholders) {
        if (placeholders.length % 2 != 0) {
            throw new IllegalArgumentException("Placeholders must be name/value pairs");
        }
        String result = raw;
        for (int index = 0; index < placeholders.length; index += 2) {
            String name = String.valueOf(placeholders[index]);
            String value = miniMessage.escapeTags(String.valueOf(placeholders[index + 1]));
            result = result.replace("%" + name + "%", value);
        }
        return result;
    }
}
