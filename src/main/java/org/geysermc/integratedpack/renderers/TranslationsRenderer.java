package org.geysermc.integratedpack.renderers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.geysermc.integratedpack.*;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Adds all the translations we may need from java
 */
public class TranslationsRenderer implements Renderer {
    private static final Set<String> STRINGS = Set.of(
            "subtitles.block.bell.resonate",
            "subtitles.entity.fishing_bobber.retrieve",
            "subtitles.entity.boat.paddle_land",
            "subtitles.entity.boat.paddle_water",
            "subtitles.entity.illusioner.mirror_move",
            "subtitles.entity.illusioner.prepare_blindness",
            "subtitles.entity.illusioner.prepare_mirror",
            "subtitles.entity.player.attack.knockback",
            "subtitles.entity.player.attack.sweep",
            "subtitles.entity.puffer_fish.blow_out",
            "subtitles.entity.puffer_fish.blow_up",
            "subtitles.entity.puffer_fish.sting",
            "subtitles.entity.skeleton_horse.jump_water",
            "subtitles.entity.small_sulfur_cube.eat",
            "subtitles.event.mob_effect.freezing",
            "subtitles.item.armor.equip_turtle"
    );

    @Override
    public String getName() {
        return "Translations (with Mount Fixes)";
    }

    @Override
    public void render() throws IOException {
        info("Downloading language list...");
        JsonArray languages = JsonParser.parseString(
                BedrockResourcesWrapper.getResourceAsString("texts/languages.json")
        ).getAsJsonArray();

        info("Downloading entity identifiers...");
        NbtMap nbt = WebUtils.getAsNbt(
                "https://raw.githubusercontent.com/CloudburstMC/Data/%s/entity_identifiers.dat"
                        .formatted(Constants.CB_DATA_COMMIT_HASH)
        );

        List<NbtMap> entityIdNbtList = nbt.getList("idlist", NbtType.COMPOUND);

        Set<String> entityIds = new HashSet<>();

        for (NbtMap entityId : entityIdNbtList) {
            String id = entityId.getString("id");
            if (id.startsWith("minecraft:")) id = id.substring(10);
            entityIds.add(id);
        }

        Files.createDirectories(IntegratedPack.WORKING_PATH.resolve("texts"));

        for (JsonElement langCodeElement : languages) {
            Properties properties = new Properties();

            String langCode = langCodeElement.getAsString();
            info("Downloading extra translations for " + langCode);
            String fetchCode = langCode.toLowerCase(Locale.ROOT);
            if (langCode.equalsIgnoreCase("nb_no")) {
                fetchCode = "no_no";
            }

            JsonObject language;
            if (fetchCode.equalsIgnoreCase("en_us")) {
                language = JsonParser.parseString(JavaResources.getAsText("assets/minecraft/lang/en_us.json")).getAsJsonObject();
            } else {
                LauncherMetaWrapper.Asset asset = LauncherMetaWrapper.ASSET_INDEX.objects().get("minecraft/lang/" + fetchCode + ".json");
                if (asset == null) {
                    warn("No java lang file found for " + langCode + "! This language will be skipped.");
                    continue;
                }

                language = JsonParser.parseString(WebUtils.getAsString(asset.url())).getAsJsonObject();
            }

            for (String string : STRINGS) {
                if (!language.has(string)) {
                    warn("No translation for " + string + " found for " + langCode + "! This translation will be skipped.");
                    continue;
                }
                properties.put(string, language.get(string).getAsString());
            }

            info("Applying mount translation fixes to %s".formatted(langCode));
            String downloadedTranslations = BedrockResourcesWrapper.getResourceAsString(
                    "texts/%s.lang".formatted(langCode)
            );
            properties.load(new StringReader(downloadedTranslations));

            String normalHint = properties.getProperty("action.hint.exit.pig", "Tap sneak to dismount");
            String schemeHint = properties.getProperty("action.hint.exit.scheme.pig", "Tap dismount to dismount");
            String consoleHint = properties.getProperty("action.hint.exit.console.pig", "Press :_input_key.sneak: to dismount");

            Map<String, String> generatedLangProperties = new LinkedHashMap<>();

            for (String entityId : entityIds) {
                if (properties.containsKey("action.hint.exit." + entityId)) continue; // Vanilla has it, keep

                generatedLangProperties.put("action.hint.exit." + entityId, normalHint);
                generatedLangProperties.put("action.hint.exit.scheme." + entityId, schemeHint);
                generatedLangProperties.put("action.hint.exit.console." + entityId, consoleHint);
            }

            String langOutput = generatedLangProperties.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("\n"));


            Files.writeString(IntegratedPack.WORKING_PATH.resolve("texts/%s.lang".formatted(langCode)), langOutput);
        }
    }
}
