package com.betterbankorganising;

import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.image.BufferedImage;
import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.widgets.*;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.Text;

/** Full bank-content image, including off-screen rows, based on live widget positions. */
public final class BankScreenshotImage
{
    public static final class SpritesPending extends RuntimeException { }

    public static BufferedImage render(Client client, SpriteManager sprites, String title)
    {
        Widget container = client.getWidget(InterfaceID.Bankmain.ITEMS);
        if (container == null || container.isHidden()) throw new IllegalArgumentException("Open your bank first.");
        Widget[] children = container.getDynamicChildren();
        if (children == null) children = new Widget[0];
        int width = Math.max(384, container.getWidth()), contentHeight = 32;
        for (Widget child : children)
        {
            if (!included(child)) continue;
            contentHeight = Math.max(contentHeight, child.getRelativeY() + Math.max(32, child.getHeight()));
            width = Math.max(width, child.getRelativeX() + Math.max(36, child.getWidth()));
        }
        int padding = 10, titleHeight = 30, height = contentHeight + padding * 2 + titleHeight;
        if (width > 2048 || height > 16384 || (long) (width + padding * 2) * height > 12_000_000)
            throw new IllegalArgumentException("This bank layout is too large for one screenshot.");
        BufferedImage result = new BufferedImage(width + padding * 2, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        try
        {
            graphics.setColor(new Color(62, 53, 41)); graphics.fillRect(0, 0, result.getWidth(), result.getHeight());
            BufferedImage tile = sprites.getSprite(SpriteID.TRADEBACKING, 0);
            if (tile != null && tile.getWidth() > 0 && tile.getHeight() > 0)
                for (int y = 0; y < height; y += tile.getHeight()) for (int x = 0; x < result.getWidth(); x += tile.getWidth()) graphics.drawImage(tile, x, y, null);
            graphics.setFont(FontManager.getRunescapeBoldFont());
            String label = Text.removeTags(title);
            graphics.setColor(Color.BLACK); graphics.drawString(label, 11, 21);
            graphics.setColor(new Color(255, 220, 135)); graphics.drawString(label, 10, 20);
            graphics.translate(padding, titleHeight + padding);
            for (Widget child : children)
            {
                if (!included(child)) continue;
                int x = child.getRelativeX(), y = child.getRelativeY();
                if (child.getItemId() > 0)
                {
                    SpritePixels sprite = client.createItemSprite(child.getItemId(), child.getItemQuantity(), 1,
                        SpritePixels.DEFAULT_SHADOW_COLOR, child.getItemQuantityMode(), false, Constants.CLIENT_DEFAULT_ZOOM);
                    if (sprite == null) throw new SpritesPending();
                    graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (256 - Math.min(255, Math.max(0, child.getOpacity()))) / 256f));
                    graphics.drawImage(sprite.toBufferedImage(), x, y, null);
                    graphics.setComposite(AlphaComposite.SrcOver);
                }
                else if (child.getType() == WidgetType.TEXT && child.getText() != null)
                {
                    graphics.setFont(FontManager.getRunescapeSmallFont());
                    String text = Text.removeTags(child.getText());
                    int textX = x;
                    if (child.getXTextAlignment() == 1) textX += (child.getWidth() - graphics.getFontMetrics().stringWidth(text)) / 2;
                    graphics.setColor(new Color(child.getTextColor())); graphics.drawString(text, textX, y + 13);
                }
            }
        }
        finally { graphics.dispose(); }
        return result;
    }

    private static boolean included(Widget widget)
    { return widget != null && !widget.isHidden() && (widget.getItemId() > 0
        || (widget.getType() == WidgetType.TEXT && widget.getText() != null && !widget.getText().trim().isEmpty())); }

    public static Transferable transferable(BufferedImage image)
    {
        return new Transferable() {
            public DataFlavor[] getTransferDataFlavors() { return new DataFlavor[]{DataFlavor.imageFlavor}; }
            public boolean isDataFlavorSupported(DataFlavor flavor) { return DataFlavor.imageFlavor.equals(flavor); }
            public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
                if (!isDataFlavorSupported(flavor)) throw new UnsupportedFlavorException(flavor);
                return image;
            }
        };
    }
}
