package dev.itemsize;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Item picker (search + grid) like a "choose icon" screen, plus a size slider for the picked item. */
public class ItemSizeScreen extends Screen {
    private static final int CELL = 22;
    private final Screen parent;
    private final List<Item> all = new ArrayList<>();
    private List<Item> shown = new ArrayList<>();
    private EditBox search;
    private Button enabledBtn;
    private SizeSlider slider;
    private Item selected;
    private int scroll = 0, cols = 10, rows = 6, gx, gy;

    public ItemSizeScreen(Screen parent) {
        super(Component.literal("Item Size"));
        this.parent = parent;
        for (Item i : BuiltInRegistries.ITEM) if (i != net.minecraft.world.item.Items.AIR) all.add(i);
    }

    private static String id(Item i) { return BuiltInRegistries.ITEM.getKey(i).toString(); }

    private class SizeSlider extends AbstractSliderButton {
        SizeSlider(int x, int y, int w, int startPct) { super(x, y, w, 20, Component.empty(), pctToValue(startPct)); updateMessage(); }
        int current() {
            ItemSizeConfig c = ItemSizeConfig.INSTANCE;
            return selected == null ? c.globalPercent : c.items.getOrDefault(id(selected), c.globalPercent);
        }
        @Override protected void updateMessage() {
            setMessage(Component.literal((selected == null ? "All items" : selected.getName().getString()) + ": " + Math.round(valueToPct(this.value)) + "%"));
        }
        @Override protected void applyValue() {
            int p = (int) Math.round(valueToPct(this.value));
            if (selected == null) ItemSizeConfig.INSTANCE.globalPercent = p;
            else ItemSizeConfig.INSTANCE.items.put(id(selected), p);
        }
        void sync() { this.value = pctToValue(current()); updateMessage(); }
    }
    private static double pctToValue(int p) { return Math.max(0, Math.min(1, (p - 10) / 290.0)); }   // 10% .. 300%
    private static double valueToPct(double v) { return 10 + v * 290.0; }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int top = 14;
        enabledBtn = addRenderableWidget(Button.builder(Component.literal(""), b -> { ItemSizeConfig.INSTANCE.enabled = !ItemSizeConfig.INSTANCE.enabled; refresh(); })
            .bounds(cx - 160, top, 320, 20).build());
        search = new EditBox(this.font, cx - 160, top + 26, 320, 20, Component.literal("Search"));
        search.setHint(Component.literal("Search items..."));
        search.setResponder(s -> filter());
        addRenderableWidget(search);
        setInitialFocus(search);

        cols = Math.max(4, Math.min(14, 320 / CELL));
        rows = Math.max(3, (this.height - 160) / CELL);
        gx = cx - cols * CELL / 2; gy = top + 54;

        int by = gy + rows * CELL + 8;
        slider = addRenderableWidget(new SizeSlider(cx - 160, by, 320, ItemSizeConfig.INSTANCE.globalPercent));
        addRenderableWidget(Button.builder(Component.literal("Reset this item"), b -> {
            if (selected != null) ItemSizeConfig.INSTANCE.items.remove(id(selected)); slider.sync(); })
            .bounds(cx - 160, by + 24, 105, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset all"), b -> {
            ItemSizeConfig.INSTANCE.items.clear(); ItemSizeConfig.INSTANCE.globalPercent = 100; slider.sync(); })
            .bounds(cx - 51, by + 24, 102, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
            .bounds(cx + 55, by + 24, 105, 20).build());
        filter(); refresh();
    }

    private void refresh() {
        enabledBtn.setMessage(Component.literal("Mod: " + (ItemSizeConfig.INSTANCE.enabled ? "ON" : "OFF")));
    }

    private void filter() {
        String q = search == null ? "" : search.getValue().toLowerCase(Locale.ROOT).trim();
        shown = new ArrayList<>();
        for (Item i : all) if (q.isEmpty() || i.getName().getString().toLowerCase(Locale.ROOT).contains(q) || id(i).contains(q)) shown.add(i);
        scroll = 0;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int maxScroll = Math.max(0, (shown.size() + cols - 1) / cols - rows);
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(dy)));
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (super.mouseClicked(event, doubled)) return true;
        Item hit = itemAt(event.x(), event.y());
        if (hit != null) { selected = hit; slider.sync(); return true; }
        return false;
    }

    private Item itemAt(double mx, double my) {
        if (mx < gx || my < gy || mx >= gx + cols * CELL || my >= gy + rows * CELL) return null;
        int idx = (scroll + (int) ((my - gy) / CELL)) * cols + (int) ((mx - gx) / CELL);
        return idx >= 0 && idx < shown.size() ? shown.get(idx) : null;
    }

    @Override
    public void onClose() { ItemSizeConfig.save(); this.minecraft.setScreen(parent); }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.fill(gx - 3, gy - 3, gx + cols * CELL + 3, gy + rows * CELL + 3, 0xC0101010);
        Item hover = itemAt(mouseX, mouseY);
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            int idx = (scroll + r) * cols + c;
            if (idx >= shown.size()) break;
            Item it = shown.get(idx);
            int x = gx + c * CELL, y = gy + r * CELL;
            boolean custom = ItemSizeConfig.INSTANCE.items.containsKey(id(it));
            if (it == selected) g.fill(x, y, x + CELL, y + CELL, 0x80FFFFFF);
            else if (custom) g.fill(x, y, x + CELL, y + CELL, 0x6055FF55);
            else if (it == hover) g.fill(x, y, x + CELL, y + CELL, 0x40FFFFFF);
            g.renderItem(new ItemStack(it), x + 3, y + 3);
        }
        if (hover != null) g.setTooltipForNextFrame(this.font, Component.literal(hover.getName().getString()), mouseX, mouseY);
        if (selected == null) g.drawCenteredString(this.font, "Click an item to set its size (nothing selected = all items)", this.width / 2, gy + rows * CELL + 56, 0xFFA0A0A0);
    }
}
