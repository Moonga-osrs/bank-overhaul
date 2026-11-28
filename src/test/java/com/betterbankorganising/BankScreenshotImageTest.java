package com.betterbankorganising;

import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.image.BufferedImage;
import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.*;
import net.runelite.client.game.SpriteManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class BankScreenshotImageTest
{
    private final Client client = mock(Client.class);
    private final SpriteManager sprites = mock(SpriteManager.class);
    private Widget item(int y)
    {
        Widget item = mock(Widget.class);
        when(item.getItemId()).thenReturn(385); when(item.getItemQuantity()).thenReturn(10);
        when(item.getItemQuantityMode()).thenReturn(ItemQuantityMode.STACKABLE);
        when(item.getRelativeX()).thenReturn(51); when(item.getRelativeY()).thenReturn(y);
        when(item.getWidth()).thenReturn(36); when(item.getHeight()).thenReturn(32);
        return item;
    }
    private void bank(Widget... children)
    {
        Widget bank = mock(Widget.class); when(bank.getWidth()).thenReturn(400);
        when(bank.getDynamicChildren()).thenReturn(children); when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(bank);
    }

    @Test public void screenshotIncludesOffscreenRowsAndUsesNativeSpriteScale()
    {
        Widget visible = item(360), hidden = item(5000); when(hidden.isHidden()).thenReturn(true); bank(visible, hidden);
        BufferedImage icon = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = icon.createGraphics(); graphics.setColor(Color.RED); graphics.fillRect(0,0,36,32); graphics.dispose();
        SpritePixels sprite = mock(SpritePixels.class); when(sprite.toBufferedImage()).thenReturn(icon);
        when(client.createItemSprite(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean(), anyInt())).thenReturn(sprite);
        BufferedImage image = BankScreenshotImage.render(client, sprites, "Tag: cox");
        assertEquals(420, image.getWidth()); assertEquals(442, image.getHeight());
        assertEquals(Color.RED.getRGB(), image.getRGB(63, 402));
        verify(client).createItemSprite(385, 10, 1, SpritePixels.DEFAULT_SHADOW_COLOR, ItemQuantityMode.STACKABLE, false, Constants.CLIENT_DEFAULT_ZOOM);
    }

    @Test(expected = BankScreenshotImage.SpritesPending.class) public void unloadedSpriteRetriesInsteadOfCopyingBlankImage()
    { bank(item(0)); BankScreenshotImage.render(client, sprites, "Bank"); }

    @Test(expected = IllegalArgumentException.class) public void extremeLayoutIsRejectedBeforeAllocation()
    { bank(item(20000)); BankScreenshotImage.render(client, sprites, "Bank"); }

    @Test public void clipboardTransferContainsImageOnly() throws Exception
    {
        BufferedImage image = new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB);
        Transferable transfer = BankScreenshotImage.transferable(image);
        assertTrue(transfer.isDataFlavorSupported(DataFlavor.imageFlavor));
        assertFalse(transfer.isDataFlavorSupported(DataFlavor.stringFlavor));
        assertSame(image, transfer.getTransferData(DataFlavor.imageFlavor));
        try { transfer.getTransferData(DataFlavor.stringFlavor); fail("Unsupported flavor must fail"); }
        catch (UnsupportedFlavorException expected) { }
    }
}
