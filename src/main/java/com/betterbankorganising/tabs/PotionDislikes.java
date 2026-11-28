package com.betterbankorganising.tabs;

import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.ConfigManager;

/** Persist potion enum IDs so dislike status survives dose changes and reopening the bank. */
@Singleton
@RequiredArgsConstructor(onConstructor = @__(@Inject))
class PotionDislikes
{
    static final String GROUP = "betterbankorganising-engine";
    static final String KEY = "dislikedPotions";
    private final ConfigManager config;

    static final class Scope
    {
        final long profile;
        final String account;
        Scope(long profile, String account) { this.profile = profile; this.account = account; }
    }

    Scope scope()
    {
        var profile = config.getProfile();
        return new Scope(profile == null ? Long.MIN_VALUE : profile.getId(), config.getRSProfileKey());
    }

    Set<Integer> read()
    {
        Set<Integer> ids = new TreeSet<>();
        String raw = config.getConfiguration(GROUP, KEY);
        if (raw != null) for (String part : raw.split(","))
        {
            try { int id = Integer.parseInt(part.trim()); if (id > 0) ids.add(id); }
            catch (NumberFormatException ignored) { /* Ignore malformed preference entries. */ }
        }
        return ids;
    }

    boolean toggle(int potionEnum, Scope expected)
    {
        Scope current = scope();
        if (potionEnum <= 0 || expected == null || expected.profile != current.profile || !Objects.equals(expected.account, current.account)) return false;
        Set<Integer> ids = read();
        if (!ids.remove(potionEnum)) ids.add(potionEnum);
        config.setConfiguration(GROUP, KEY, ids.stream().map(String::valueOf).collect(Collectors.joining(",")));
        return true;
    }
}
