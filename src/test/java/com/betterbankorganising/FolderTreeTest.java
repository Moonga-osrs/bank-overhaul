package com.betterbankorganising;

import java.awt.Component;
import java.awt.Container;
import javax.swing.*;
import javax.swing.tree.*;
import com.google.gson.Gson;
import org.junit.Test;
import static org.junit.Assert.*;

public class FolderTreeTest
{
    private JTree findTree(Component component)
    {
        if (component instanceof JTree) return (JTree) component;
        if (component instanceof Container) for (Component child : ((Container) component).getComponents())
        {
            JTree tree = findTree(child);
            if (tree != null) return tree;
        }
        return null;
    }

    @Test public void sidebarCollapseSurvivesRefreshAndDoesNotReopenSelectedChild() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            BankLibrary library = new BankLibrary();
            library.folders.add("Raids");
            BankFolder folder = new BankFolder(); folder.expanded = false;
            library.folderSettings.put("Raids", folder);
            BankTab cox = new BankTab(); cox.name = "cox"; cox.folder = "Raids";
            library.tabs.add(cox);
            BankLibraryPanel panel = new BankLibraryPanel(library, new TagCodec(new Gson()), () -> {}, tab -> {}, () -> {}, () -> {},
                new BankLibraryPanel.FolderActions() {
                    public void create(String tag) { }
                    public void rename(String name) { }
                    public void remove(String name) { }
                    public void chooseIcon(String name) { }
                    public void expanded(String name, boolean expanded) { library.folderSettings.get(name).expanded = expanded; }
                    public void move(String tag, String target) { }
                    public Icon icon(int id) { return null; }
                });
            JTree tree = findTree(panel);
            assertNotNull(tree);
            DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
            DefaultMutableTreeNode folderNode = (DefaultMutableTreeNode) root.getChildAt(0);
            TreePath folderPath = new TreePath(folderNode.getPath());
            assertFalse(tree.isExpanded(folderPath));
            tree.expandPath(folderPath);
            assertTrue(folder.expanded);
            DefaultMutableTreeNode child = (DefaultMutableTreeNode) folderNode.getChildAt(0);
            tree.setSelectionPath(new TreePath(child.getPath()));
            tree.collapsePath(folderPath);
            assertFalse(folder.expanded);
            panel.refresh();
            assertEquals(1, tree.getRowCount());
            assertEquals("Raids", ((DefaultMutableTreeNode) tree.getSelectionPath().getLastPathComponent()).getUserObject());
        });
    }
}
