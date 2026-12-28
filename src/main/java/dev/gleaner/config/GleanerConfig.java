package dev.gleaner.config;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;

public record GleanerConfig(
        int configVersion,
        General general,
        Compat compat,
        Load load,
        Gleaning gleaning,
        Slumber slumber,
        Tending tending,
        Memory memory,
        Signs signs) {

    public static final int CONFIG_VERSION = 1;

    public GleanerConfig {
        compat = new Compat(compat.itemClearers(), compat.villagerOptimizers(), compat.mobStackers());
        slumber = new Slumber(slumber.restocksPerDay(), slumber.workStartTick(), slumber.workEndTick(),
                slumber.animalTypes(), slumber.animalDensityLimit());
    }

    public static GleanerConfig from(YamlConfiguration yaml) throws ConfigValidationException {
        List<String> errors = new ArrayList<>();
        ConfigReader reader = new ConfigReader(yaml, errors);

        Object version = yaml.get("config-version");
        if (!(version instanceof Integer value) || value != CONFIG_VERSION) {
            reader.error("config-version", "the integer " + CONFIG_VERSION, version);
        }

        General general = new General(
                reader.readBoolean("general.dry-run"),
                reader.readDouble("general.tick-budget-ms", 0.1, 100.0),
                reader.readBoolean("general.debug"));

        Compat compat = new Compat(
                reader.readStringList("compat.item-clearers", true),
                reader.readStringList("compat.villager-optimizers", true),
                reader.readStringList("compat.mob-stackers", true));

        Weights weights = new Weights(
                reader.readDouble("load.weights.item", 0.0, 1000.0),
                reader.readDouble("load.weights.villager", 0.0, 1000.0),
                reader.readDouble("load.weights.animal", 0.0, 1000.0),
                reader.readDouble("load.weights.monster", 0.0, 1000.0),
                reader.readDouble("load.weights.armor-stand", 0.0, 1000.0),
                reader.readDouble("load.weights.item-frame", 0.0, 1000.0),
                reader.readDouble("load.weights.minecart", 0.0, 1000.0),
                reader.readDouble("load.weights.hopper", 0.0, 1000.0));

        int errorsBeforeThresholds = errors.size();
        Thresholds thresholds = new Thresholds(
                reader.readDouble("load.thresholds.stirring", 0.0, 1_000_000.0),
                reader.readDouble("load.thresholds.weary", 0.0, 1_000_000.0),
                reader.readDouble("load.thresholds.groaning", 0.0, 1_000_000.0));
        if (errors.size() == errorsBeforeThresholds
                && !(thresholds.stirring() < thresholds.weary() && thresholds.weary() < thresholds.groaning())) {
            reader.error("load.thresholds.weary", "a value between load.thresholds.stirring and load.thresholds.groaning",
                    thresholds.weary());
        }

        Load load = new Load(
                reader.readInt("load.chunks-per-tick", 1, 100),
                reader.readInt("load.mood-hold-seconds", 0, 3600),
                weights,
                thresholds);

        Gleaning gleaning = new Gleaning(
                reader.readInt("gleaning.weary-age-seconds", 1, 86400),
                reader.readInt("gleaning.keep-days", 1, 3650),
                reader.readInt("gleaning.per-player-cap", 1, 100000),
                reader.readDouble("gleaning.hopper-exclusion-radius", 0.0, 32.0));

        int startTick = reader.readInt("slumber.work-start-tick", 0, 24000);
        int endTick = reader.readInt("slumber.work-end-tick", 0, 24000);
        if (errors.stream().noneMatch(e -> e.startsWith("slumber.work-")) && startTick >= endTick) {
            reader.error("slumber.work-end-tick", "a value greater than slumber.work-start-tick", endTick);
        }
        Slumber slumber = new Slumber(
                reader.readInt("slumber.restocks-per-day", 0, 2),
                startTick,
                endTick,
                reader.readStringList("slumber.animal-types", false),
                reader.readInt("slumber.animal-density-limit", 1, 10000));

        Tending tending = new Tending(
                reader.readInt("tending.weary-hours-before-tending", 1, 8760),
                reader.readInt("tending.reward-cooldown-days", 1, 365));

        Memory memory = new Memory(
                reader.readInt("memory.max-entries-per-region", 1, 10000),
                reader.readBoolean("memory.reveal-player-names"));

        Signs signs = new Signs(
                reader.readBoolean("signs.default-enabled"),
                reader.readInt("signs.max-display-entities", 0, 256));

        if (!errors.isEmpty()) {
            throw new ConfigValidationException(errors);
        }

        return new GleanerConfig(
                CONFIG_VERSION, general, compat, load, gleaning, slumber, tending, memory, signs);
    }

    public GleanerConfig withDryRun(boolean dryRun) {
        return new GleanerConfig(
                configVersion,
                new General(dryRun, general.tickBudgetMs(), general.debug()),
                compat, load, gleaning, slumber, tending, memory, signs);
    }

    public record General(boolean dryRun, double tickBudgetMs, boolean debug) {
    }

    public record Compat(List<String> itemClearers, List<String> villagerOptimizers, List<String> mobStackers) {

        public Compat {
            itemClearers = List.copyOf(itemClearers);
            villagerOptimizers = List.copyOf(villagerOptimizers);
            mobStackers = List.copyOf(mobStackers);
        }
    }

    public record Load(int chunksPerTick, int moodHoldSeconds, Weights weights, Thresholds thresholds) {
    }

    public record Weights(
            double item,
            double villager,
            double animal,
            double monster,
            double armorStand,
            double itemFrame,
            double minecart,
            double hopper) {
    }

    public record Thresholds(double stirring, double weary, double groaning) {
    }

    public record Gleaning(int wearyAgeSeconds, int keepDays, int perPlayerCap, double hopperExclusionRadius) {
    }

    public record Slumber(
            int restocksPerDay,
            int workStartTick,
            int workEndTick,
            List<String> animalTypes,
            int animalDensityLimit) {

        public Slumber {
            animalTypes = List.copyOf(animalTypes);
        }
    }

    public record Tending(int wearyHoursBeforeTending, int rewardCooldownDays) {
    }

    public record Memory(int maxEntriesPerRegion, boolean revealPlayerNames) {
    }

    public record Signs(boolean defaultEnabled, int maxDisplayEntities) {
    }
}
