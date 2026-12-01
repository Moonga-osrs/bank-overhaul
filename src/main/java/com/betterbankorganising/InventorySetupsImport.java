package com.betterbankorganising;

import com.google.common.hash.Hashing;
import com.google.gson.*;
import com.betterbankorganising.tabs.Layout;
import java.util.*;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemVariationMapping;
import net.runelite.client.util.Text;

/** Read-only Inventory Setups conversion. No dependency on its running plugin or profile files. */
final class InventorySetupsImport
{
    static final String GROUP = "inventorysetups";
    static final class Source
    {
        final Map<String,BankTab> setups = new LinkedHashMap<>();
        final Map<String,List<String>> sections = new LinkedHashMap<>();
    }
    static final class Result
    {
        final BankTabImport.Data data = new BankTabImport.Data();
        int skipped, renamed;
    }
    private final Gson gson;
    private final ItemManager items;
    private final AutoLayoutStyle style;
    InventorySetupsImport(Gson gson,ItemManager items,AutoLayoutStyle style)
    { this.gson=gson; this.items=items; this.style=style; }

    static String hash(String name) { return Hashing.murmur3_128().hashUnencodedChars(name).toString(); }

    Source read(ConfigManager config)
    {
        Source source=new Source();
        Set<String> keys=new TreeSet<>(config.getConfigurationKeys(GROUP+".setupsV3_"));
        if(keys.size()>5000) throw invalid("too many setups");
        String order=config.getConfiguration(GROUP,"setupsOrderV3_");
        List<String> sorted=new ArrayList<>();
        if(order!=null) for(JsonElement value:array(parse(order)))
        {
            String key=GROUP+".setupsV3_"+text(value);
            if(keys.remove(key)) sorted.add(key);
        }
        sorted.addAll(keys);
        for(String key:sorted)
        {
            JsonObject setup=object(parse(config.getConfiguration(GROUP,key.substring(GROUP.length()+1))));
            String name=text(setup.get("name"));
            if(!key.equals(GROUP+".setupsV3_"+hash(name))) throw invalid("setup key does not match its name");
            add(source,setup,null,config);
        }
        // Old lists are authoritative only before V3 migration, never after an empty/reset V3 list.
        if(sorted.isEmpty() && !"true".equals(config.getConfiguration(GROUP,"migratedV3")))
        {
            String old=config.getConfiguration(GROUP,"setupsV2");
            if(old==null && !"true".equals(config.getConfiguration(GROUP,"migratedV2"))) old=config.getConfiguration(GROUP,"setups");
            if(old!=null) for(JsonElement value:array(parse(old))) add(source,object(value),null,config);
        }
        String sections=config.getConfiguration(GROUP,"sections");
        if(sections!=null) for(JsonElement section:array(parse(sections))) section(source,object(section));
        return source;
    }

    Source clipboard(String value,ConfigManager config)
    {
        Source source=new Source(); JsonElement root=parse(value);
        if(root.isJsonArray())
        {
            boolean sectionExport=false;
            for(JsonElement entry:array(root))
            {
                JsonObject valueObject=object(entry);
                if(valueObject.has("setups") && valueObject.has("name") && !valueObject.has("inv") && !valueObject.has("inventory"))
                { section(source,valueObject); sectionExport=true; }
                else portable(source,valueObject);
            }
            if(sectionExport)
            {
                Source profile=null;
                for(List<String> names:source.sections.values()) for(String name:names) if(!source.setups.containsKey(name))
                {
                    if(profile==null) profile=read(config);
                    if(!profile.setups.containsKey(name)) throw invalid("section setup is missing from this profile");
                    source.setups.put(name,profile.setups.get(name));
                }
            }
        }
        else
        {
            JsonObject object=object(root);
            if(object.has("setups") && !object.has("inv") && !object.has("inventory"))
            {
                JsonArray setups=array(object.get("setups"));
                if(object.has("name") && (setups.size()==0 || setups.get(0).isJsonPrimitive()))
                {
                    // A section export contains names only; resolve those from this profile.
                    Source profile=read(config); section(source,object);
                    for(String name:source.sections.values().iterator().next())
                    { if(!profile.setups.containsKey(name)) throw invalid("section setup is missing from this profile"); source.setups.put(name,profile.setups.get(name)); }
                }
                else for(JsonElement entry:setups) portable(source,object(entry));
                if(object.has("sections")) for(JsonElement entry:array(object.get("sections"))) section(source,object(entry));
            }
            else portable(source,object);
        }
        return source;
    }

    private void portable(Source source,JsonObject value)
    { add(source,value.has("setup")?object(value.get("setup")):value,value.get("layout"),null); }

    private void add(Source source,JsonObject setup,JsonElement exportedLayout,ConfigManager config)
    {
        String name=text(setup.get("name"));
        if(name.isBlank() || name.length()>256 || source.setups.containsKey(name) || source.setups.size()>=5000) throw invalid("invalid or duplicate setup name");
        BankTab tab=new BankTab(); tab.name=name;
        JsonArray inv=container(setup,"inv","inventory",28), eq=container(setup,"eq","equipment",14);
        JsonArray rp=container(setup,"rp","rune_pouch",4), bp=container(setup,"bp","boltPouch",4), qv=container(setup,"qv","quiver",1);
        Map<Integer,Integer> gear=new LinkedHashMap<>(); List<Integer> held=new ArrayList<>(), runes=new ArrayList<>(), bolts=new ArrayList<>(), quiver=new ArrayList<>(), extra=new ArrayList<>();
        for(int slot=0;slot<eq.size();slot++) { int id=item(eq.get(slot),tab); if(id>0) gear.put(slot,id); }
        for(JsonElement entry:inv) held.add(item(entry,tab));
        for(JsonElement entry:rp) runes.add(item(entry,tab));
        for(JsonElement entry:bp) bolts.add(item(entry,tab));
        for(JsonElement entry:qv) quiver.add(item(entry,tab));
        JsonElement afi=setup.has("afi")?setup.get("afi"):setup.get("additionalFilteredItems");
        if(afi!=null && !afi.isJsonNull())
        {
            JsonObject additional=object(afi); if(additional.size()>10000) throw invalid("too many additional items");
            for(Map.Entry<String,JsonElement> entry:additional.entrySet()) { int id=item(entry.getValue(),tab); if(id>0) extra.add(id); }
        }
        JsonElement icon=setup.has("iId")?setup.get("iId"):setup.get("iconID");
        int chosen=icon==null || icon.isJsonNull()?-1:integer(icon);
        tab.iconItemId=chosen>0?canonical(chosen):gear.getOrDefault(3,net.runelite.api.gameval.ItemID.SPADE);
        Layout generated=new Layout(name);
        int[] positions={1,8,9,16,17,18,-1,25,-1,32,33,-1,34,10}; int equipmentIndex=0;
        for(Map.Entry<Integer,Integer> entry:gear.entrySet())
        {
            int position=style==AutoLayoutStyle.PRESETS?positions[entry.getKey()]:zigzag(equipmentIndex++);
            if(position>=0) generated.setItemAtPos(entry.getValue(),position);
        }
        int inventoryIndex=0;
        for(int slot=0;slot<held.size();slot++) if(held.get(slot)>0)
            generated.setItemAtPos(held.get(slot),style==AutoLayoutStyle.PRESETS?(slot/4)*8+4+slot%4:16+zigzag(inventoryIndex++));
        for(int slot=0;slot<runes.size();slot++) if(runes.get(slot)>0) generated.setItemAtPos(runes.get(slot),(style==AutoLayoutStyle.PRESETS?40:48)+slot);
        for(int slot=0;slot<bolts.size();slot++) if(bolts.get(slot)>0) generated.setItemAtPos(bolts.get(slot),(style==AutoLayoutStyle.PRESETS?48:52)+slot);
        if(!quiver.isEmpty() && quiver.get(0)>0) generated.setItemAtPos(quiver.get(0),style==AutoLayoutStyle.PRESETS?2:zigzag(equipmentIndex));
        for(int id:extra) if(generated.count(id)==0) generated.addItemAfter(id,56);
        for(int slot=0;slot<generated.size();slot++) if(generated.getItemAtPos(slot)>0) tab.layout.put(slot,generated.getItemAtPos(slot));
        if(exportedLayout!=null && !exportedLayout.isJsonNull()) layout(tab,array(exportedLayout));
        else if(config!=null)
        {
            String core=config.getConfiguration("banktags","layout__invsetup_"+hash(name));
            if(core!=null) { if(!core.equals("DISABLED")) layoutCsv(tab,core); }
            else if(!"true".equals(config.getConfiguration(GROUP,"migratedCoreBTL")))
            {
                String legacy=config.getConfiguration("banktaglayouts","inventory_setups_layout_"+name.replace("&","&amp;").replace(":","&#58;"));
                if(legacy!=null && !legacy.isBlank() && !legacy.equals("DISABLED")) legacyLayout(tab,legacy);
            }
        }
        // Saved layout-only items are meaningful even if the setup's containers were later edited.
        for(int id:tab.layout.values()) if(!tab.itemIds.contains(id)) tab.itemIds.add(id);
        source.setups.put(name,tab);
    }

    private int item(JsonElement element,BankTab tab)
    {
        if(element==null || element.isJsonNull()) return -1;
        JsonObject item=object(element); int raw=integer(item.get("id"));
        if(raw==-1) return -1;
        int id=canonical(raw);
        JsonElement fuzzy=item.has("f")?item.get("f"):item.get("fuzzy");
        boolean variation=false;
        if(fuzzy!=null && !fuzzy.isJsonNull())
        { if(!fuzzy.isJsonPrimitive() || !fuzzy.getAsJsonPrimitive().isBoolean()) throw invalid("invalid fuzzy flag"); variation=fuzzy.getAsBoolean(); }
        int member=variation?-ItemVariationMapping.map(id):id;
        if(!tab.itemIds.contains(member)) tab.itemIds.add(member);
        return id;
    }
    private int canonical(int id)
    { if(id<=0) throw invalid("invalid item ID"); int result=items.canonicalize(id); if(result<=0) throw invalid("invalid canonical item ID"); return result; }

    private void layout(BankTab tab,JsonArray values)
    {
        if(values.size()>10001) throw invalid("layout is too large");
        tab.layout.clear();
        for(int slot=0;slot<values.size();slot++) { int id=integer(values.get(slot)); if(id!=-1) tab.layout.put(slot,canonical(id)); }
    }
    private void layoutCsv(BankTab tab,String raw)
    {
        bounded(raw); JsonArray values=new JsonArray();
        if(!raw.isEmpty()) for(String id:raw.split(",",-1)) { try { values.add(Integer.parseInt(id)); } catch(NumberFormatException e) { throw invalid("invalid layout item"); } }
        layout(tab,values);
    }
    private void legacyLayout(BankTab tab,String raw)
    {
        bounded(raw); tab.layout.clear();
        for(String pair:raw.split(",",-1))
        {
            String[] parts=pair.split(":",-1); if(parts.length!=2) throw invalid("invalid legacy layout");
            try { int slot=Integer.parseInt(parts[1]); if(slot<0 || slot>10000 || tab.layout.putIfAbsent(slot,canonical(Integer.parseInt(parts[0])))!=null) throw invalid("invalid legacy slot"); }
            catch(NumberFormatException e) { throw invalid("invalid legacy layout number"); }
        }
    }
    private void section(Source source,JsonObject object)
    {
        String name=text(object.get("name")); if(name.isBlank() || name.length()>256 || source.sections.size()>=1000) throw invalid("invalid section name");
        List<String> names=source.sections.computeIfAbsent(name,k->new ArrayList<>());
        for(JsonElement entry:array(object.get("setups"))) { String setup=text(entry); if(!names.contains(setup)) names.add(setup); }
    }

    Result plan(Source source,ConfigManager config,BankLibrary library)
    {
        Result result=new Result(); Set<String> used=new HashSet<>(); Map<String,String> origins=new HashMap<>();
        String active=config.getConfiguration(BankLibraryStore.ENGINE,"tagtabs");
        for(String name:Text.fromCSV(active==null?"":active))
        { used.add(Text.standardize(name)); String origin=config.getConfiguration(BankLibraryStore.ENGINE,"origin_"+name); if(origin!=null) origins.put(origin,name); }
        for(BankTab tab:library.tabs) used.add(Text.standardize(tab.name));
        for(String key:config.getConfigurationKeys(BankLibraryStore.ENGINE+".item_"))
        { String raw=config.getConfiguration(BankLibraryStore.ENGINE,key.substring(BankLibraryStore.ENGINE.length()+1)); if(raw!=null) for(String name:Text.fromCSV(raw)) used.add(Text.standardize(name)); }
        Map<String,String> folders=new LinkedHashMap<>();
        for(String section:source.sections.keySet())
        {
            String base=safe(section,40,false), name=base; int suffix=2;
            String existing=library.folders.stream().filter(f->f.equalsIgnoreCase(base)).findFirst().orElse(null);
            if(existing!=null) name=existing;
            else { while(containsFolder(folders.values(),name) || containsFolder(library.folders,name)) name=withSuffix(base," ("+(suffix++)+")",40); }
            folders.put(section,name); result.data.folders.putIfAbsent(name,new BankFolder());
        }
        Map<String,List<String>> memberships=new LinkedHashMap<>();
        for(Map.Entry<String,List<String>> section:source.sections.entrySet()) for(String name:section.getValue())
            if(source.setups.containsKey(name)) memberships.computeIfAbsent(name,k->new ArrayList<>()).add(section.getKey());
        List<String[]> placements=new ArrayList<>();
        for(Map.Entry<String,List<String>> section:source.sections.entrySet()) for(String name:section.getValue())
            if(source.setups.containsKey(name)) placements.add(new String[]{name,section.getKey()});
        for(String name:source.setups.keySet()) if(!memberships.containsKey(name)) placements.add(new String[]{name,""});
        for(String[] placement:placements)
        {
            String sourceName=placement[0], group=placement[1];
            List<String> groups=memberships.getOrDefault(sourceName,Collections.singletonList(""));
            {
                String origin="inventorysetups:"+hash(sourceName)+":"+hash(group);
                if(origins.containsKey(origin)) { result.skipped++; continue; }
                String base=safe(sourceName,80,true);
                if(groups.size()>1) base=Text.standardize(withSuffix(base," ("+folders.get(group)+")",80));
                String name=base; int suffix=2; while(used.contains(name)) name=withSuffix(base," ("+(suffix++)+")",80);
                if(!name.equals(Text.standardize(sourceName))) result.renamed++;
                used.add(name); BankTabImport.Entry converted=result.data.tag(name); result.data.tabs.add(name);
                BankTab target=converted.tab, original=source.setups.get(sourceName);
                target.folder=folders.getOrDefault(group,""); target.origin=origin; target.iconItemId=original.iconItemId;
                target.itemIds.addAll(original.itemIds); target.layout.putAll(original.layout); converted.icon=converted.layout=true;
            }
        }
        return result;
    }
    private static boolean containsFolder(Collection<String> folders,String name)
    { for(String folder:folders) if(folder.equalsIgnoreCase(name)) return true; return false; }
    private static int zigzag(int index) { return (index/16)*16+(index%2)*8+(index%16)/2; }
    private static String safe(String value,int length,boolean tag)
    {
        String result=value.replaceAll("[<>,/:\\r\\n]"," ").replaceAll("\\s+"," ").trim();
        if(tag) result=Text.standardize(result);
        if(result.isEmpty()) result=tag?"imported setup":"Imported folder";
        if(tag && result.equals("tagtabs")) result="imported tagtabs";
        return result.substring(0,Math.min(length,result.length()));
    }
    private static String withSuffix(String name,String suffix,int limit)
    { return name.substring(0,Math.min(name.length(),Math.max(1,limit-suffix.length())))+suffix; }
    private JsonElement parse(String raw)
    { bounded(raw); JsonElement value=gson.fromJson(raw,JsonElement.class); if(value==null) throw invalid("missing JSON"); return value; }
    private static void bounded(String raw) { if(raw==null || raw.length()>16_777_216) throw invalid("missing or oversized data"); }
    private static JsonObject object(JsonElement value) { if(value==null || !value.isJsonObject()) throw invalid("expected an object"); return value.getAsJsonObject(); }
    private static JsonArray array(JsonElement value) { if(value==null || !value.isJsonArray() || value.getAsJsonArray().size()>10001) throw invalid("invalid list"); return value.getAsJsonArray(); }
    private static String text(JsonElement value) { if(value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw invalid("invalid name"); return value.getAsString(); }
    private static int integer(JsonElement value)
    { if(value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber() || !value.getAsString().matches("-?[0-9]+")) throw invalid("invalid integer"); try { return Integer.parseInt(value.getAsString()); } catch(NumberFormatException e) { throw invalid("invalid integer"); } }
    private static JsonArray container(JsonObject setup,String compact,String legacy,int limit)
    { JsonElement value=setup.has(compact)?setup.get(compact):setup.get(legacy); if(value==null || value.isJsonNull()) return new JsonArray(); JsonArray result=array(value); if(result.size()>limit) throw invalid("container is too large"); return result; }
    private static IllegalArgumentException invalid(String reason) { return new IllegalArgumentException("Invalid Inventory Setups data: "+reason+". Nothing was imported."); }
}
