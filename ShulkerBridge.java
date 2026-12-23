package tr.rubynetwork.shulker;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

public class ShulkerBridge extends JavaPlugin implements Listener {
    private enum View { CATEGORIES, CATEGORY, SELECT, PREVIEW, ANVIL }
    private static final class MenuHolder implements InventoryHolder {
        final View view; final UUID owner; final String category; final int page; final int itemIndex;
        MenuHolder(View v, UUID o, String c, int p, int i) { view=v; owner=o; category=c; page=p; itemIndex=i; }
        public Inventory getInventory() { return null; }
    }
    private final Map<UUID,String> pendingNames = new HashMap<UUID,String>();
    private final Map<UUID,String> currentCategory = new HashMap<UUID,String>();

    @Override public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("ShulkerBridge 1.0.0 enabled for Mohist 1.12.2");
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) { sender.sendMessage("Oyuncu komutu."); return true; }
        openCategories((Player)sender, 0); return true;
    }

    private String base(Player p) { return "users." + p.getUniqueId().toString(); }
    @SuppressWarnings("unchecked") private List<String> categories(Player p) { return (List<String>) getConfig().getStringList(base(p)+".categories"); }
    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    private ItemStack pane(short data, String name) {
        ItemStack it=new ItemStack(Material.STAINED_GLASS_PANE,1,data); ItemMeta meta=it.getItemMeta(); meta.setDisplayName(color(name)); it.setItemMeta(meta); return it;
    }
    private ItemStack named(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m); ItemMeta meta=it.getItemMeta(); meta.setDisplayName(color(name));
        if (lore.length>0) { List<String> l=new ArrayList<String>(); for(String x:lore) l.add(color(x)); meta.setLore(l); }
        it.setItemMeta(meta); return it;
    }
    private void border(Inventory inv) {
        ItemStack glass=named(Material.STAINED_GLASS_PANE,"&c ");
        for(int i=0;i<9;i++){ inv.setItem(i,glass); inv.setItem(36+i,glass); }
        for(int i=1;i<4;i++){ inv.setItem(i*9,glass); inv.setItem(i*9+8,glass); }
    }
    private void openCategories(Player p,int page) {
        Inventory inv=Bukkit.createInventory(new MenuHolder(View.CATEGORIES,p.getUniqueId(),null,page,-1),45,color("&4Shulkerlar")); border(inv);
        inv.setItem(36,named(Material.ARROW,"&cÖnceki Sayfa")); inv.setItem(44,named(Material.ARROW,"&aSonraki Sayfa"));
        inv.setItem(40,named(Material.ENDER_CHEST,"&aKategori Oluştur"));
        List<String> cats=categories(p); int start=page*21;
        for(int n=0;n<21 && start+n<cats.size();n++) {
            String cat=cats.get(start+n); ItemStack icon=icon(p,cat);
            if(icon==null) icon=named(Material.CHEST,"&e"+cat);
            ItemMeta meta=icon.getItemMeta(); meta.setDisplayName(color("&e"+cat)); icon.setItemMeta(meta);
            inv.setItem(interior(n),icon);
        }
        p.openInventory(inv);
    }
    private int interior(int n) { int row=n/7, col=n%7; return (row+1)*9+(col+1); }
    private ItemStack icon(Player p,String cat) { return getConfig().getItemStack(base(p)+".icons."+cat); }
    private void openCategory(Player p,String cat,int page) {
        currentCategory.put(p.getUniqueId(),cat);
        Inventory inv=Bukkit.createInventory(new MenuHolder(View.CATEGORY,p.getUniqueId(),cat,page,-1),45,color("&4"+cat)); border(inv);
        inv.setItem(36,named(Material.ARROW,"&cÖnceki Sayfa")); inv.setItem(44,named(Material.ARROW,"&aSonraki Sayfa"));
        inv.setItem(39,pane((short)11,"&bKategori Menüsüne Dön"));
        inv.setItem(40,named(Material.WHITE_SHULKER_BOX,"&fShulker Ekle","&7Envanterinden shulker seç."));
        inv.setItem(41,pane((short)11,"&bKategori Menüsüne Dön"));
        List<ItemStack> items=getConfig().getItemStackList(base(p)+".items."+cat);
        int start=page*21;
        for(int n=0;n<21 && start+n<items.size();n++) {
            ItemStack display=items.get(start+n).clone(); ItemMeta m=display.getItemMeta();
            List<String> lore=m.hasLore()?new ArrayList<String>(m.getLore()):new ArrayList<String>();
            lore.add(color("&7Sol tık: önizle")); lore.add(color("&7Shift + sol tık: shulkeri al")); m.setLore(lore); display.setItemMeta(m);
            inv.setItem(interior(n),display);
        }
        p.openInventory(inv);
    }
    private boolean isShulker(ItemStack it) { return it!=null && it.getType().name().endsWith("SHULKER_BOX"); }
    private void openSelect(Player p) {
        Inventory inv=Bukkit.createInventory(new MenuHolder(View.SELECT,p.getUniqueId(),currentCategory.get(p.getUniqueId()),0,-1),9,color("&8Shulker Seç"));
        p.openInventory(inv);
    }
    private void openPreview(Player p,String cat,int index,ItemStack shulker) {
        Inventory inv=Bukkit.createInventory(new MenuHolder(View.PREVIEW,p.getUniqueId(),cat,0,index),45,color("&8Shulker Önizleme"));
        if(shulker.hasItemMeta() && shulker.getItemMeta() instanceof BlockStateMeta) {
            BlockStateMeta meta=(BlockStateMeta)shulker.getItemMeta();
            if(meta.getBlockState() instanceof org.bukkit.block.ShulkerBox) {
                org.bukkit.block.ShulkerBox box=(org.bukkit.block.ShulkerBox)meta.getBlockState();
                ItemStack[] contents=box.getInventory().getContents();
                for(int i=0;i<Math.min(27,contents.length);i++) if(contents[i]!=null) inv.setItem(i,contents[i]);
            }
        }
        inv.setItem(39,pane((short)11,"&bKategori Menüsüne Dön"));
        inv.setItem(40,shulker.clone()); inv.setItem(41,pane((short)11,"&bKategori Menüsüne Dön"));
        p.openInventory(inv);
    }
    private void openNameAnvil(Player p) {
        Inventory inv=Bukkit.createInventory(new MenuHolder(View.ANVIL,p.getUniqueId(),null,0,-1),InventoryType.ANVIL,color("&8Kategori Oluştur"));
        inv.setItem(0,named(Material.PAPER,"&f<kategori ismi gir>")); p.openInventory(inv);
    }
    private ItemStack forgeItem(String id) {
        try {
            Class<?> rl=Class.forName("net.minecraft.util.ResourceLocation");
            Object key=rl.getConstructor(String.class).newInstance(id);
            Class<?> itemClass=Class.forName("net.minecraft.item.Item");
            Field registryField=itemClass.getField("REGISTRY"); Object registry=registryField.get(null);
            Object item=registry.getClass().getMethod("getObject",rl).invoke(registry,key);
            if(item==null || item==itemClass.getField("AIR").get(null)) return null;
            Class<?> nmsStack=Class.forName("net.minecraft.item.ItemStack");
            Object stack=nmsStack.getConstructor(itemClass).newInstance(item);
            Class<?> craft=Class.forName("org.bukkit.craftbukkit.v1_12_R1.inventory.CraftItemStack");
            Method copy=craft.getMethod("asBukkitCopy",nmsStack); return (ItemStack)copy.invoke(null,stack);
        } catch(Throwable ex) { getLogger().warning("Forge item could not be loaded: "+id+" ("+ex.getClass().getSimpleName()+")"); return null; }
    }
    private ItemStack viewIcon(String id,String label) {
        ItemStack item=forgeItem(id); if(item==null && id.equals("minecraft:chest")) item=new ItemStack(Material.CHEST);
        if(item!=null) { ItemMeta m=item.getItemMeta(); m.setDisplayName(color("&e"+label)); item.setItemMeta(m); }
        return item;
    }
    private void openIconChoice(Player p,String cat) {
        Inventory inv=Bukkit.createInventory(new MenuHolder(View.SELECT,p.getUniqueId(),"ICON:"+cat,0,-1),9,color("&8Kategori Görünümü Seç"));
        String[][] data={{"minecraft:chest","Minecraft Chest"},{"divinerpg:bone_chest","Bone Chest"},{"divinerpg:frosted_chest","Frosted Chest"},{"divinerpg:eden_chest","Eden Chest"},{"securitycraft:keypad_chest","Keypad Chest"}};
        for(int i=0;i<data.length;i++){ ItemStack it=viewIcon(data[i][0],data[i][1]); if(it!=null) inv.setItem(i,it); }
        p.openInventory(inv);
    }
    private void createCategory(Player p,String name) {
        name=name.trim(); if(name.isEmpty() || name.length()>32) { p.sendMessage(color("&cKategori adı 1-32 karakter olmalı.")); return; }
        List<String> cats=categories(p); if(cats.contains(name)){ p.sendMessage(color("&cBu kategori zaten var.")); return; }
        pendingNames.put(p.getUniqueId(),name); openIconChoice(p,name);
    }
    private void saveItem(Player p,String cat,ItemStack item) {
        List<ItemStack> list=getConfig().getItemStackList(base(p)+".items."+cat);
        list.add(item.clone()); getConfig().set(base(p)+".items."+cat,list); saveConfig();
    }
    private void removeItem(Player p,String cat,int index) {
        List<ItemStack> list=getConfig().getItemStackList(base(p)+".items."+cat);
        if(index<0||index>=list.size()) return; list.remove(index); getConfig().set(base(p)+".items."+cat,list); saveConfig();
    }
    @EventHandler public void onClick(InventoryClickEvent e) {
        if(!(e.getWhoClicked() instanceof Player)) return;
        Inventory top=e.getView().getTopInventory(); if(!(top.getHolder() instanceof MenuHolder)) return;
        Player p=(Player)e.getWhoClicked(); MenuHolder h=(MenuHolder)top.getHolder();
        if(h.view==View.SELECT) {
            if(h.category!=null && h.category.startsWith("ICON:")) {
                e.setCancelled(true);
                if(e.getClickedInventory()!=top) return;
                int slot=e.getRawSlot(); String cat=h.category.substring(5);
                String[] ids={"minecraft:chest","divinerpg:bone_chest","divinerpg:frosted_chest","divinerpg:eden_chest","securitycraft:keypad_chest"};
                String[] labels={"Minecraft Chest","Bone Chest","Frosted Chest","Eden Chest","Keypad Chest"};
                if(slot<0||slot>=ids.length) return;
                ItemStack icon=viewIcon(ids[slot],labels[slot]);
                if(icon==null){p.sendMessage(color("&cForge kaydında bulunamadı: "+ids[slot]));return;}
                List<String> cats=categories(p); cats.add(cat); getConfig().set(base(p)+".categories",cats); getConfig().set(base(p)+".icons."+cat,icon); saveConfig(); pendingNames.remove(p.getUniqueId()); p.sendMessage(color("&aKategori oluşturuldu: "+cat)); openCategories(p,(cats.size()-1)/21); return;
            }
            if(e.getClickedInventory()==top) { e.setCancelled(true); return; }
            ItemStack clicked=e.getCurrentItem(); if(clicked==null||clicked.getType()==Material.AIR) return;
            e.setCancelled(true);
            if(!isShulker(clicked)){p.sendMessage(color("&cSadece Shulker Box seçebilirsin!"));return;}
            String cat=h.category; saveItem(p,cat,clicked.clone());
            if(clicked.getAmount()>1) clicked.setAmount(clicked.getAmount()-1); else e.getClickedInventory().setItem(e.getSlot(),null);
            p.sendMessage(color("&aShulker kategoriye eklendi.")); openCategory(p,cat,0); return;
        }
        e.setCancelled(true);
        if(h.view==View.ANVIL) {
            if(e.getRawSlot()==2 && e.getCurrentItem()!=null) { String n=e.getCurrentItem().hasItemMeta()?e.getCurrentItem().getItemMeta().getDisplayName():""; createCategory(p,ChatColor.stripColor(n)); }
            return;
        }
        if(h.view==View.CATEGORIES) {
            int s=e.getRawSlot(); if(s==40){openNameAnvil(p);return;} if(s==36){openCategories(p,Math.max(0,h.page-1));return;} if(s==44){openCategories(p,h.page+1);return;}
            if(s>=0&&s<45){ItemStack it=top.getItem(s); if(it!=null && it.getType()!=Material.STAINED_GLASS_PANE){String cat=ChatColor.stripColor(it.getItemMeta().getDisplayName()); if(categories(p).contains(cat)) openCategory(p,cat,0);}}
        } else if(h.view==View.CATEGORY) {
            int s=e.getRawSlot(); if(s==39||s==41){openCategories(p,0);return;} if(s==40){openSelect(p);return;}
            if(s==36){openCategory(p,h.category,Math.max(0,h.page-1));return;} if(s==44){openCategory(p,h.category,h.page+1);return;}
            if(s>=0&&s<45){int n=slotToInterior(s); if(n>=0){int idx=h.page*21+n; List<ItemStack> list=getConfig().getItemStackList(base(p)+".items."+h.category); if(idx<list.size()){ItemStack it=list.get(idx); if(e.getClick()==ClickType.SHIFT_LEFT){p.getInventory().addItem(it.clone());removeItem(p,h.category,idx);openCategory(p,h.category,h.page);}else if(e.getClick()==ClickType.LEFT){openPreview(p,h.category,idx,it);}}}}
        } else if(h.view==View.PREVIEW) {
            int s=e.getRawSlot(); if(s==39||s==41){openCategory(p,h.category,0);return;} if(s==40){List<ItemStack> list=getConfig().getItemStackList(base(p)+".items."+h.category); if(h.itemIndex<list.size()){p.getInventory().addItem(list.get(h.itemIndex).clone());removeItem(p,h.category,h.itemIndex);openCategory(p,h.category,0);}}
        }
    }
    private int slotToInterior(int slot) { for(int i=0;i<21;i++) if(interior(i)==slot)return i; return -1; }
    @EventHandler public void onClose(InventoryCloseEvent e) { if(e.getPlayer() instanceof Player){ MenuHolder h=(MenuHolder)e.getInventory().getHolder(); if(h!=null && h.view==View.ANVIL) { /* keep input flow local */ } } }
}
