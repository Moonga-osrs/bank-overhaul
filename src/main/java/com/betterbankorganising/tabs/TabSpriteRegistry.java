package com.betterbankorganising.tabs;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.SpritePixels;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.util.ImageUtil;

/** Allocate free client sprite keys and remove only the exact images we installed. */
@Singleton
public final class TabSpriteRegistry
{
    private final Client client;
    private final ClientThread clientThread;
    private volatile Registration active;

    private static final class Registration
    {
        final Map<Integer, SpritePixels> owned = new LinkedHashMap<>();
    }

    @Inject
    public TabSpriteRegistry(Client client, ClientThread clientThread)
    {
        this.client = client;
        this.clientThread = clientThread;
    }

    public void register()
    {
        unregister();
        Registration registration = new Registration();
        active = registration;
        clientThread.invokeLater(() -> install(registration));
    }

    private void install(Registration registration)
    {
        if (active != registration) return;
        Map<TabSprites, SpritePixels> images = new EnumMap<>(TabSprites.class);
        for (TabSprites sprite : TabSprites.values())
            images.put(sprite, Objects.requireNonNull(ImageUtil.getImageSpritePixels(ImageUtil.loadImageResource(TabSprites.class, sprite.getFileName()), client)));
        if (active != registration) return;
        Map<Integer, SpritePixels> overrides = client.getSpriteOverrides();
        Set<Integer> occupied = new HashSet<>(overrides.keySet());
        Map<TabSprites, Integer> ids = new EnumMap<>(TabSprites.class);
        for (TabSprites sprite : TabSprites.values())
        {
            int id = sprite.preferredSpriteId();
            while (occupied.contains(id))
            {
                if (id == Integer.MIN_VALUE) throw new IllegalStateException("No free sprite identity");
                id--;
            }
            occupied.add(id);
            ids.put(sprite, id);
        }
        for (TabSprites sprite : TabSprites.values())
        {
            int id = ids.get(sprite);
            SpritePixels image = images.get(sprite);
            overrides.put(id, image);
            registration.owned.put(id, image);
            sprite.useSpriteId(id);
        }
    }

    public void unregister()
    {
        Registration registration = active;
        active = null;
        if (registration == null) return;
        clientThread.invokeLater(() -> {
            Map<Integer, SpritePixels> overrides = client.getSpriteOverrides();
            registration.owned.forEach((id, image) -> {
                if (overrides.get(id) == image) overrides.remove(id);
            });
            registration.owned.clear();
        });
    }
}
