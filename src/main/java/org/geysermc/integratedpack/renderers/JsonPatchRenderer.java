package org.geysermc.integratedpack.renderers;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.geysermc.integratedpack.BedrockResourcesWrapper;
import org.geysermc.integratedpack.Constants;
import org.geysermc.integratedpack.FileUtils;
import org.geysermc.integratedpack.IntegratedPack;
import org.geysermc.integratedpack.Resources;

import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class JsonPatchRenderer implements Renderer {
    private static final Path PATCHES_PATH = IntegratedPack.TEMP_PATH.resolve("patches");

    @Override
    public String getName() {
        return "Json Patcher";
    }

    @Override
    public String getDestination() {
        return "";
    }

    @Override
    public void render() throws IOException {
        info("Extracting JSON patches...");
        Resources.extractFolder("patches", PATCHES_PATH);

        info("Patching JSON files...");
        try (var stream = Files.walk(PATCHES_PATH)) {
            for (var path : stream.filter(Files::isRegularFile).toList()) {
                String patchFile = PATCHES_PATH.relativize(path).toString().replace("\\", "/");

                info("Applying patch: " + patchFile);
                patchJsonFile(patchFile);
            }
        }

        // Clean up patches folder
        FileUtils.deleteDirectory(PATCHES_PATH);
    }

    private void patchJsonFile(String patchFile) throws IOException {
        String realPath = patchFile.replace(".patch.json", ".json");

        JsonObject sourceJson = JsonParser.parseString(BedrockResourcesWrapper.getResourceAsString(realPath)).getAsJsonObject();
        JsonObject patchJson = JsonParser.parseString(Files.readString(PATCHES_PATH.resolve(patchFile), StandardCharsets.UTF_8)).getAsJsonObject();

        JsonObject merged = mergeJsonObjects(sourceJson, patchJson);

        try (FileWriter writer = new FileWriter(IntegratedPack.WORKING_PATH.resolve(realPath).toFile())) {
            writer.write(Constants.GSON.toJson(merged));
        }
    }

    /**
     * Merges two JsonObjects. In case of conflicts, values from the overlay take precedence.
     * If both values are JsonObjects, they are merged recursively.
     *
     * <p>Keys in obj2 starting with an exclamation mark will be removed from the base.</p>
     *
     * @param base The first JsonObject
     * @param overlay The second JsonObject
     * @return The merged JsonObject
     */
    private static JsonObject mergeJsonObjects(JsonObject base, JsonObject overlay) {
        JsonObject merged = base.deepCopy(); // Start with a copy of the first

        for (String key : overlay.keySet()) {
            if (key.length() > 1 && key.startsWith("!")) {
                merged.remove(key.substring(1));
                continue;
            }

            JsonElement value2 = overlay.get(key);

            if (merged.has(key)) {
                JsonElement value1 = merged.get(key);

                // If both are JsonObjects, recursively merge
                if (value1.isJsonObject() && value2.isJsonObject()) {
                    merged.add(key, mergeJsonObjects(value1.getAsJsonObject(), value2.getAsJsonObject()));
                } else {
                    // Override with value from obj2
                    merged.add(key, value2);
                }
            } else {
                merged.add(key, value2);
            }
        }

        return merged;
    }
}
