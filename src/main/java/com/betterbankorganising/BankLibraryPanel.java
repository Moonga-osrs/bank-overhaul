package com.betterbankorganising;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.*;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import net.runelite.client.ui.PluginPanel;

public final class BankLibraryPanel extends PluginPanel
{
    public interface FolderActions
    {
        void create(String moveTag);
        void rename(String name);
        void remove(String name);
        void chooseIcon(String name);
        void expanded(String name, boolean expanded);
        void move(String tag, String folder);
        Icon icon(int itemId);
        default void importInventorySetups() { }
        default void importInventoryExport(String value) { throw new IllegalArgumentException("Use the bank Import menu for Inventory Setups exports."); }
    }
    private BankLibrary library;
    private final TagCodec codec;
    private final Runnable save;
    private final java.util.function.Consumer<BankTab> open;
    private final Runnable reload;
    private final JTree tree = new JTree();
    private final JLabel importStatus = new JLabel(" ");
    private final FolderActions folderActions;
    private boolean rebuilding;
    private final Map<Integer, Icon> folderIcons = new java.util.HashMap<>();

    public void replaceLibrary(BankLibrary library) { this.library = library; refresh(); }

    public BankLibraryPanel(BankLibrary initialLibrary, TagCodec codec, Runnable save,
        java.util.function.Consumer<BankTab> open, Runnable reload, Runnable importRuneLite, FolderActions folderActions)
    {
        this.library = initialLibrary;
        this.codec = codec;
        this.save = save;
        this.open = open;
        this.reload = reload;
        this.folderActions = folderActions;
        setLayout(new BorderLayout(0, 8));
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(new JLabel("Bank Overhaul 1.0.8"));
        top.add(new JLabel("Tabs + layouts + folders"));
        top.add(new JLabel("Open your bank to use a setup."));
        button(top, "Create folder", () -> folderActions.create(null));
        button(top, "Import tab", this::importTab);
        JButton importButton = new JButton("<html><center>Import bank tag tabs<br>from RuneLite</center></html>");
        importButton.setToolTipText("Import bank tag tabs from RuneLite");
        importButton.addActionListener(event -> importRuneLite.run());
        top.add(importButton);
        JButton inventoryImport=new JButton("Import Inventory Setups");
        inventoryImport.addActionListener(event -> folderActions.importInventorySetups()); top.add(inventoryImport);
        top.add(importStatus);
        button(top, "Refresh from bank", reload);
        add(top, BorderLayout.NORTH);
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setExpandsSelectedPaths(false);
        tree.setCellRenderer(new javax.swing.tree.DefaultTreeCellRenderer() {
            @Override public java.awt.Component getTreeCellRendererComponent(JTree source, Object value, boolean selected,
                boolean expanded, boolean leaf, int row, boolean focus)
            {
                super.getTreeCellRendererComponent(source, value, selected, expanded, leaf, row, focus);
                Object item = ((DefaultMutableTreeNode) value).getUserObject();
                if (item instanceof String && library.folders.contains(item))
                {
                    BankFolder settings = library.folderSettings.get((String) item);
                    if (settings != null && settings.iconItemId > 0)
                        setIcon(folderIcons.computeIfAbsent(settings.iconItemId, folderActions::icon));
                    else setIcon(expanded ? getOpenIcon() : getClosedIcon());
                }
                return this;
            }
        });
        tree.addTreeExpansionListener(new javax.swing.event.TreeExpansionListener() {
            public void treeExpanded(javax.swing.event.TreeExpansionEvent event) { expansion(event, true); }
            public void treeCollapsed(javax.swing.event.TreeExpansionEvent event) { expansion(event, false); }
            private void expansion(javax.swing.event.TreeExpansionEvent event, boolean expanded)
            {
                if (rebuilding || event.getPath().getPathCount() != 2) return;
                Object item = ((DefaultMutableTreeNode) event.getPath().getLastPathComponent()).getUserObject();
                if (item instanceof String && library.folders.contains(item)) folderActions.expanded((String) item, expanded);
            }
        });
        tree.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent event) { popup(event); }
            public void mouseReleased(java.awt.event.MouseEvent event) { popup(event); }
            private void popup(java.awt.event.MouseEvent event)
            {
                if (!event.isPopupTrigger()) return;
                javax.swing.tree.TreePath path = tree.getPathForLocation(event.getX(), event.getY());
                if (path == null) return;
                tree.setSelectionPath(path);
                Object value = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
                JPopupMenu menu = new JPopupMenu();
                if (value instanceof BankTab)
                {
                    String tag = ((BankTab) value).name;
                    JMenu move = new JMenu("Move to folder");
                    move.add("No folder").addActionListener(e -> folderActions.move(tag, ""));
                    for (String folder : library.folders)
                        move.add(folder).addActionListener(e -> folderActions.move(tag, folder));
                    move.addSeparator();
                    move.add("New folder...").addActionListener(e -> folderActions.create(tag));
                    menu.add(move);
                }
                else if (value instanceof String && library.folders.contains(value))
                {
                    String folder = (String) value;
                    BankFolder settings = library.folderSettings.getOrDefault(folder, new BankFolder());
                    menu.add(settings.expanded ? "Close folder" : "Open folder")
                        .addActionListener(e -> folderActions.expanded(folder, !settings.expanded));
                    menu.add("Rename folder").addActionListener(e -> folderActions.rename(folder));
                    menu.add("Change icon").addActionListener(e -> folderActions.chooseIcon(folder));
                    menu.add("Remove folder...").addActionListener(e -> folderActions.remove(folder));
                }
                if (menu.getComponentCount() > 0) menu.show(tree, event.getX(), event.getY());
            }
        });
        add(new JScrollPane(tree), BorderLayout.CENTER);
        JPanel actions = new JPanel();
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));
        button(actions, "Open in bank", () -> open.accept(selectedTab()));
        button(actions, "Move tab to folder", this::moveTab);
        button(actions, "Export with folder", () -> export(true));
        button(actions, "Legacy-compatible export", () -> export(false));
        add(actions, BorderLayout.SOUTH);
        refresh();
    }

    private void button(JPanel panel, String title, Runnable action)
    {
        JButton button = new JButton(title);
        button.addActionListener(e -> {
            try { reload.run(); action.run(); }
            catch (IllegalArgumentException ex) { JOptionPane.showMessageDialog(this, ex.getMessage(), "Import", JOptionPane.ERROR_MESSAGE); }
        });
        panel.add(button);
    }

    public void setImportStatus(String status) { importStatus.setText(status.isEmpty() ? " " : status); }

    private void importTab()
    {
        JTextArea input = new JTextArea(9, 22);
        input.setLineWrap(true);
        if (JOptionPane.showConfirmDialog(this, new JScrollPane(input), "Paste a tag export", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        String value=input.getText().stripLeading();
        if(value.startsWith("{") || value.startsWith("[")) { folderActions.importInventoryExport(value); return; }
        BankTab tab = codec.decode(input.getText());
        String folder = chooseFolder(tab.folder);
        if (folder == null) return;
        tab.folder = folder;
        for (BankTab existing : library.tabs)
            if (existing.name.equalsIgnoreCase(tab.name))
                throw new IllegalArgumentException("This tab name already exists. Move the existing tab or rename the import first.");
        library.tabs.add(tab);
        if (!folder.isEmpty() && !library.folders.contains(folder)) library.folders.add(folder);
        changed();
    }

    private String chooseFolder(String current)
    {
        JComboBox<String> folders = new JComboBox<>();
        folders.addItem("");
        library.folders.forEach(folders::addItem);
        if (!current.isEmpty() && !library.folders.contains(current)) folders.addItem(current);
        folders.setSelectedItem(current);
        JPanel form = new JPanel(new BorderLayout());
        form.add(new JLabel("Folder (blank = no folder):"), BorderLayout.NORTH);
        form.add(folders, BorderLayout.CENTER);
        return JOptionPane.showConfirmDialog(this, form, "Choose folder", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION
            ? (String) folders.getSelectedItem() : null;
    }

    private BankTab selectedTab()
    {
        Object selected = tree.getLastSelectedPathComponent();
        if (selected instanceof DefaultMutableTreeNode)
        {
            Object value = ((DefaultMutableTreeNode) selected).getUserObject();
            if (value instanceof BankTab) return (BankTab) value;
        }
        throw new IllegalArgumentException("Select a tab first.");
    }

    private void moveTab()
    {
        BankTab tab = selectedTab();
        String folder = chooseFolder(tab.folder);
        if (folder == null) return;
        for (BankTab existing : library.tabs)
            if (existing != tab && existing.name.equalsIgnoreCase(tab.name) && existing.folder.equals(folder))
                throw new IllegalArgumentException("This tab already exists in that folder.");
        folderActions.move(tab.name, folder);
    }

    private void export(boolean withFolder)
    {
        BankTab tab = selectedTab();
        String name = tab.name;
        reload.run();
        tab = library.tabs.stream().filter(t -> t.name.equals(name)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("This tab was removed in the bank. Refresh the library."));
        JTextArea output = new JTextArea(withFolder ? codec.encode(tab) : tab.originalExport, 10, 22);
        output.setLineWrap(true);
        output.setEditable(false);
        output.selectAll();
        JOptionPane.showMessageDialog(this, new JScrollPane(output), "Copy the export with Ctrl+C", JOptionPane.PLAIN_MESSAGE);
    }

    private void changed() { save.run(); refresh(); }

    public void refresh()
    {
        rebuilding = true;
        Object selectedNode = tree.getLastSelectedPathComponent();
        Object selectedValue = selectedNode instanceof DefaultMutableTreeNode ? ((DefaultMutableTreeNode) selectedNode).getUserObject() : null;
        String selectedTag = selectedValue instanceof BankTab ? ((BankTab) selectedValue).name : null;
        DefaultMutableTreeNode root = new DefaultMutableTreeNode("Library");
        Map<String, DefaultMutableTreeNode> folders = new LinkedHashMap<>();
        for (String folder : library.folders)
        {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(folder);
            folders.put(folder, node);
            root.add(node);
        }
        for (BankTab tab : library.tabs)
        {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(tab);
            DefaultMutableTreeNode parent = folders.get(tab.folder);
            if (parent == null) root.add(node); else parent.add(node);
        }
        Map<String, DefaultMutableTreeNode> rootNodes = new LinkedHashMap<>();
        for (int i = 0; i < root.getChildCount(); i++)
        {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) root.getChildAt(i);
            Object value = node.getUserObject();
            String key = value instanceof BankTab ? "tag:" + net.runelite.client.util.Text.standardize(((BankTab) value).name) : "folder:" + value;
            rootNodes.put(key, node);
        }
        root.removeAllChildren();
        for (String key : library.rootOrder)
        {
            DefaultMutableTreeNode node = rootNodes.remove(key);
            if (node != null) root.add(node);
        }
        for (DefaultMutableTreeNode node : rootNodes.values()) root.add(node);
        tree.setModel(new DefaultTreeModel(root));
        tree.expandPath(new javax.swing.tree.TreePath(root.getPath()));
        for (Map.Entry<String, DefaultMutableTreeNode> entry : folders.entrySet())
            if (library.folderSettings.getOrDefault(entry.getKey(), new BankFolder()).expanded)
                tree.expandPath(new javax.swing.tree.TreePath(entry.getValue().getPath()));
        java.util.Enumeration<?> nodes = root.depthFirstEnumeration();
        while (nodes.hasMoreElements())
        {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
            Object value = node.getUserObject();
            if ((value instanceof BankTab && ((BankTab) value).name.equals(selectedTag))
                || (selectedTag == null && value.equals(selectedValue)))
            {
                if (value instanceof BankTab)
                {
                    BankTab tab = (BankTab) value;
                    if (!tab.folder.isEmpty() && !library.folderSettings.getOrDefault(tab.folder, new BankFolder()).expanded)
                        node = folders.getOrDefault(tab.folder, node);
                }
                tree.setSelectionPath(new javax.swing.tree.TreePath(node.getPath()));
            }
        }
        setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH, 600));
        rebuilding = false;
    }
}
