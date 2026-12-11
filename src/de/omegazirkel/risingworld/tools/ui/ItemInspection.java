package de.omegazirkel.risingworld.tools.ui;

import java.util.Objects;
import java.util.function.Function;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.risingworld.api.assets.TextureAsset;
import net.risingworld.api.objects.Inventory.SlotType;
import net.risingworld.api.objects.Item;

/** Read-only snapshot. Log keys remain language independent. */
final class ItemInspection {
    private ItemInspection() { }

    static JsonObject capture(Item item, int slot, SlotType type, String language) {
        JsonObject data = new JsonObject();
        data.addProperty("name", item.getName());
        data.addProperty("localizedName", item.getLocalizedName(language));
        data.addProperty("typeId", item.getTypeID());
        data.addProperty("variant", item.getVariant());
        data.addProperty("status", item.getStatus());
        data.addProperty("value", item.getValue());
        data.addProperty("modifier", Objects.toString(item.getModifier(), null));
        data.addProperty("durability", item.getDurability());
        data.addProperty("stack", item.getStack());
        data.addProperty("maxStack", item.getMaxStackSize());
        data.addProperty("slot", slot);
        data.addProperty("slotType", type.name());
        if (item instanceof Item.ConstructionItem construction) {
            data.addProperty("constructionId", construction.getConstructionID());
            data.addProperty("constructionName", construction.getConstructionName());
            data.addProperty("color", String.format("#%08X", construction.getColor()));
            data.addProperty("size", Objects.toString(construction.getSize(), null));
            data.addProperty("infoId", construction.getInfoID());
        } else if (item instanceof Item.ObjectItem object) {
            data.addProperty("objectId", object.getObjectID());
            data.addProperty("objectName", object.getObjectName());
        } else if (item instanceof Item.ClothingItem clothing) {
            data.addProperty("clothingId", clothing.getClothingID());
            data.addProperty("clothingName", clothing.getClothingName());
            data.addProperty("infoId", clothing.getInfoID());
        } else if (item instanceof Item.BlueprintItem blueprint) {
            data.addProperty("blueprintId", blueprint.getBlueprintID());
            data.addProperty("blueprintName", blueprint.getBlueprintName());
            data.addProperty("creatorName", blueprint.getBlueprintCreatorName());
            data.addProperty("creatorUid", blueprint.getBlueprintCreatorUID());
            data.addProperty("created", blueprint.getBlueprintCreationDate());
            data.addProperty("constructions", blueprint.getBlueprintConstructionCount());
            data.addProperty("plants", blueprint.getBlueprintPlantCount());
            data.addProperty("objects", blueprint.getBlueprintObjectCount());
            data.addProperty("total", blueprint.getBlueprintTotalElementCount());
        }
        return data;
    }

    static TextureAsset icon(Item item) {
        int variant = item.getVariant();
        if (item instanceof Item.ConstructionItem construction && construction.getConstructionDefinition() != null)
            return construction.getConstructionDefinition().getIcon(variant);
        if (item instanceof Item.ObjectItem object && object.getObjectDefinition() != null)
            return object.getObjectDefinition().getIcon(variant);
        if (item instanceof Item.ClothingItem clothing && clothing.getClothingDefinition() != null)
            return clothing.getClothingDefinition().getIcon(variant);
        return item.getDefinition() == null ? null : item.getDefinition().getIcon(variant);
    }

    static String describe(JsonObject snapshot, Function<String, String> translate) {
        StringBuilder text = new StringBuilder();
        snapshot.entrySet().forEach(entry -> {
            JsonElement value = entry.getValue();
            String rendered = value.isJsonNull() ? translate.apply("unavailable") : value.getAsString();
            text.append(translate.apply(entry.getKey())).append(": ")
                    .append(rendered.isEmpty() ? "\"\"" : rendered).append('\n');
        });
        return text.toString().stripTrailing();
    }
}
