package com.betterbankorganising;

import com.google.gson.Gson;
import org.junit.Test;
import static org.junit.Assert.*;

public class TagCodecTest
{
    private final TagCodec codec = new TagCodec(new Gson());

    @Test public void importsNativeRuneLiteExportAndItsLayout()
    {
        BankTab tab = codec.decode("banktags,1,cox,20851,-3024,layout,0,385,3,385");
        assertEquals("cox", tab.name);
        assertEquals(Integer.valueOf(-3024), tab.itemIds.get(0));
        assertEquals(Integer.valueOf(385), tab.layout.get(3));
    }

    @Test public void syntheticCoxExportRoundTripsExactly() throws Exception
    {
        String original;
        try (java.io.InputStream stream = getClass().getResourceAsStream("/cox.txt"))
        {
            assertNotNull(stream);
            original = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
        }
        BankTab tab = codec.decode(original);
        tab.folder = "Raids";
        BankTab restored = codec.decode(codec.encode(tab));
        assertEquals("cox", restored.name);
        assertEquals("Raids", restored.folder);
        assertEquals(original, restored.originalExport);
        assertEquals(tab.layout, restored.layout);
        assertEquals(Integer.valueOf(13441), restored.layout.get(52));
        assertEquals(Integer.valueOf(13441), restored.layout.get(66));
    }

    @Test public void legacyLayoutPreservesRepeatedItemsAndSeparateIcon()
    {
        String raw = "banktaglayoutsplugin:cox,13441:52,13441:66,3024:44,banktag:cox,20851,13441,-3024";
        BankTab tab = codec.decode(raw);
        assertEquals(20851, tab.iconItemId);
        assertEquals(2, tab.itemIds.size());
        assertEquals(Integer.valueOf(-3024), tab.itemIds.get(1));
        assertEquals(Integer.valueOf(13441), tab.layout.get(52));
        assertEquals(Integer.valueOf(13441), tab.layout.get(66));
        assertEquals(raw, tab.originalExport);
    }

    @Test public void folderAndOriginalSurviveRoundTrip()
    {
        BankTab tab = codec.decode("banktag:cox,20851,13441,3024");
        tab.folder = "Raids - privé";
        BankTab restored = codec.decode(codec.encode(tab));
        assertEquals(tab.folder, restored.folder);
        assertEquals(tab.originalExport, restored.originalExport);
        assertEquals(tab.itemIds, restored.itemIds);
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsConflictingSlots()
    { codec.decode("banktaglayoutsplugin:cox,385:0,3024:0,banktag:cox,20851,385,3024"); }

    @Test(expected = IllegalArgumentException.class) public void rejectsBrokenEnvelope()
    { codec.decode(TagCodec.PREFIX + "broken!"); }

    @Test(expected = IllegalArgumentException.class) public void rejectsUnsupportedVersion()
    { codec.decode("betterbankorganising:v2:abc"); }

    @Test(expected = IllegalArgumentException.class) public void rejectsMismatchedNames()
    { codec.decode("banktaglayoutsplugin:cox,385:0,banktag:tob,20851,385"); }
}
