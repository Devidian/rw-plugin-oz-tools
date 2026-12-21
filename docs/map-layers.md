# Optional map layers

Use `de.omegazirkel.risingworld.tools.bridge.MapLayers` from OZ Tools as a
provided dependency. No OZ Map classes or running renderer are required.
Keep map integration separate from normal plugin startup. If supporting older
Tools builds, check for the bridge class before loading the provider adapter.

## Example

```java
import de.omegazirkel.risingworld.tools.bridge.MapLayers;
import static de.omegazirkel.risingworld.tools.bridge.MapLayers.*;
import java.util.List;
import net.risingworld.api.Plugin;
import net.risingworld.api.objects.Player;

final class ExampleLayer implements Provider {
    private Source registration;

    void enable(Plugin plugin) {
        registration = MapLayers.register(plugin, "example", this);
    }

    public List<Layer> layers(Player viewer) {
        return List.of(new Layer("places", "Places", Visibility.EXPLORED_ONLY));
    }

    public List<Element> elements(Player viewer, String layer, Viewport view) {
        if (!layer.equals("places") || view.minX() > 0 || view.maxX() <= 0
                || view.minZ() > 0 || view.maxZ() <= 0) return List.of();
        return List.of(new Element("origin", new Point(0, 0), 0x47E879FF,
                null, "Origin", false));
    }

    void changed() { registration.invalidate(); }
    void disable() { if (registration != null) registration.close(); }
}
```

## Lifecycle and access

Call on the game thread. Register once per plugin and provider ID. Replacing
a registration requires the same plugin instance. Close the handle on disable.
Tools clears registrations on shutdown. Map only reads them. Invalidate
after changes, including permission changes. A renderer may also poll.
Keep callbacks fast, use existing domain caches and never block on network I/O.

Use lowercase letters, digits, dot, underscore and hyphen for provider and
layer IDs. Start with a letter or digit and use at most 64 characters.
The combined key is `provider:layer`. Element IDs must be stable and unique
within the layer. Labels and tooltips are viewer-localized display text.
Return only authorized layers, objects and details. A provider exception
hides affected data. Avoid sensitive data in logs.

World X and Z are measured in blocks. Positive Z is north. A Chunk denotes
32 × 32 blocks using signed chunk indices. Rectangles accept opposite corners.
Return intersecting objects, including partially visible rectangles. Provide
RGBA colors and optional Tools icon keys. Map clips before creating client
objects. The initial renderer supports 128 visible pieces across enabled
external layers. Prioritize relevant results. Null visibility defaults to
EXPLORED_ONLY. ALWAYS_VISIBLE never reveals terrain or bypasses authorization.

Set interactive only on eligible objects and implement activate. The renderer
rechecks the current selection and object, closes its window and then calls
the provider with the layer and element IDs. The provider must independently
revalidate permissions and gameplay rules and open its native confirmation.
Do not charge, teleport or change state in discovery or element queries.

## Registered map layers

Tools adds one switch per layer to the registering plugin's admin panel. Each setting defaults to true. A switch controls availability in addition to the provider's viewer-specific rules. Administrators do not bypass disabled layers. Exploration and the player's selection remain separate.

Implement Provider.registeredLayers(admin) when layers(viewer) can omit descriptors. Return the complete localized catalog without querying any marker data. Static catalogs use the default implementation. Tools stores changes in the owner's world settings JSON under registeredMapLayers, then provider ID and layer ID. Dots inside IDs are encoded as tildes. Registration, settings changes and reopening the admin panel read the flags. Changing a switch invalidates open sessions and pending provider actions.
