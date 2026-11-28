package com.betterbankorganising;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Versioned sharing envelope. Legacy payload is retained byte-for-byte. */
public final class TagCodec
{
    public static final String PREFIX = "betterbankorganising:v1:";
    private final Gson gson;

    public TagCodec(Gson gson) { this.gson = gson; }

    public BankTab decode(String input)
    {
        if (input == null || input.trim().isEmpty())
            throw new IllegalArgumentException("Paste a tag export first.");
        String value = input.trim();
        if (value.length() > 1_000_000)
            throw new IllegalArgumentException("This export is too large.");
        if (value.startsWith(PREFIX))
        {
            try
            {
                String json = new String(Base64.getUrlDecoder().decode(value.substring(PREFIX.length())), StandardCharsets.UTF_8);
                Envelope envelope = gson.fromJson(json, Envelope.class);
                if (envelope == null || envelope.version != 1 || envelope.legacyExport == null || envelope.folder == null)
                    throw new IllegalArgumentException();
                BankTab tab = decodeLegacy(envelope.legacyExport);
                tab.folder = envelope.folder;
                return tab;
            }
            catch (RuntimeException ex)
            {
                throw new IllegalArgumentException("Invalid Better banking export (v1).", ex);
            }
        }
        return decodeLegacy(value);
    }

    public String encode(BankTab tab)
    {
        Envelope envelope = new Envelope();
        envelope.folder = tab.folder;
        envelope.legacyExport = tab.originalExport;
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(gson.toJson(envelope).getBytes(StandardCharsets.UTF_8));
    }

    public static String legacyExport(BankTab tab)
    {
        StringBuilder result = new StringBuilder();
        if (!tab.layout.isEmpty())
        {
            result.append("banktaglayoutsplugin:").append(tab.name);
            tab.layout.forEach((slot, item) -> result.append(',').append(item).append(':').append(slot));
            result.append(',');
        }
        result.append("banktag:").append(tab.name).append(',').append(tab.iconItemId);
        tab.itemIds.forEach(id -> result.append(',').append(id));
        return result.toString();
    }

    private BankTab decodeLegacy(String value)
    {
        if (value.startsWith("banktags,")) return decodeCore(value);
        BankTab tab = new BankTab();
        String tags = value;
        String layoutName = null;
        if (value.startsWith("banktaglayoutsplugin:"))
        {
            int divider = value.indexOf(",banktag:");
            if (divider < 0) throw new IllegalArgumentException("The banktag section is missing.");
            String[] parts = value.substring("banktaglayoutsplugin:".length(), divider).split(",", -1);
            layoutName = parts[0];
            for (int i = 1; i < parts.length; i++)
            {
                String[] pair = parts[i].split(":", -1);
                if (pair.length != 2) throw new IllegalArgumentException("Invalid layout position: " + parts[i]);
                int item = number(pair[0], false);
                int slot = number(pair[1], true);
                if (tab.layout.putIfAbsent(slot, item) != null)
                    throw new IllegalArgumentException("Duplicate layout position: " + slot);
            }
            tags = value.substring(divider + 1);
        }
        if (!tags.startsWith("banktag:"))
            throw new IllegalArgumentException("Supported: banktag: or banktaglayoutsplugin: exports.");
        String[] parts = tags.substring("banktag:".length()).split(",", -1);
        if (parts.length < 2 || parts[0].trim().isEmpty())
            throw new IllegalArgumentException("Tag name or tab icon is missing.");
        tab.name = parts[0];
        if (layoutName != null && !layoutName.equals(tab.name))
            throw new IllegalArgumentException("Layout name and tag name do not match.");
        tab.iconItemId = number(parts[1], false);
        if (tab.iconItemId < 0) throw new IllegalArgumentException("The tab icon must be a positive item ID.");
        for (int i = 2; i < parts.length; i++) tab.itemIds.add(number(parts[i], false));
        tab.originalExport = value;
        return tab;
    }

    private BankTab decodeCore(String value)
    {
        java.util.List<String> fields = net.runelite.client.util.Text.fromCSV(value);
        if (fields.size() < 4 || !fields.get(1).equals("1"))
            throw new IllegalArgumentException("Unsupported Bank Tags export version.");
        BankTab tab = new BankTab();
        tab.name = fields.get(2);
        if (tab.name.trim().isEmpty() || tab.name.matches(".*[<>,:/].*"))
            throw new IllegalArgumentException("Unsupported tag name.");
        tab.iconItemId = number(fields.get(3), false);
        if (tab.iconItemId < 0) throw new IllegalArgumentException("Invalid tab icon.");
        int i = 4;
        while (i < fields.size() && !fields.get(i).equals("layout")) tab.itemIds.add(number(fields.get(i++), false));
        if (i < fields.size())
        {
            i++;
            while (i < fields.size())
            {
                if (i + 1 >= fields.size()) throw new IllegalArgumentException("Incomplete layout pair.");
                int slot = number(fields.get(i++), true), item = number(fields.get(i++), false);
                if (tab.layout.putIfAbsent(slot, item) != null) throw new IllegalArgumentException("Duplicate layout position.");
            }
        }
        tab.originalExport = value;
        return tab;
    }

    private static int number(String value, boolean slot)
    {
        try
        {
            int result = Integer.parseInt(value);
            if (slot ? result < 0 || result > 10_000 : result == 0 || result == Integer.MIN_VALUE) throw new NumberFormatException();
            return result;
        }
        catch (NumberFormatException ex)
        {
            throw new IllegalArgumentException("Invalid " + (slot ? "position" : "item-ID") + ": " + value);
        }
    }

    private static final class Envelope
    {
        int version = 1;
        String folder;
        String legacyExport;
    }
}
