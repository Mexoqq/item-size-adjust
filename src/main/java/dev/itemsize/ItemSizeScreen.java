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
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/** Item picker (search + grid) plus size / position / rotation sliders for the chosen item and hand. */
public class ItemSizeScreen extends Screen {
    private static final int CELL = 22;
    private final Screen parent;
    private final List<Item> all = new ArrayList<>();
    private List<Item> shown = new ArrayList<>();
    private final List<Slider> sliders = new ArrayList<>();
    private EditBox search;
    private Button enabledBtn, handBtn;
    private Item selected;
    private boolean offhand = false;
    private int scroll = 0, cols = 10, rows = 4, gx, gy;

    public ItemSizeScreen(Screen parent) {
        super(Component.literal("Item Size"));
        this.parent = parent;
        for (Item i : BuiltInRegistries.ITEM) if (i != net.minecraft.world.item.Items.AIR) all.add(i);
    }

    private static String id(Item i) { return BuiltInRegistries.ITEM.getKey(i).toString(); }
    private ItemSizeConfig.T cur() { return selected == null ? null : ItemSizeConfig.INSTANCE.t(id(selected), offhand, true); }

    private class Slider extends AbstractSliderButton {
        final String label; final double min, max; final DoubleSupplier get; final DoubleConsumer set; final boolean pct;
        Slider(int x, int y, int w, String label, double min, double max, boolean pct, DoubleSupplier get, DoubleConsumer set) {
            super(x, y, w, 20, Component.empty(), 0);
            this.label = label; this.min = min; this.max = max; this.get = get; this.set = set; this.pct = pct;
            sync();
        }
        void sync() { this.value = Math.max(0, Math.min(1, (get.getAsDouble() - min) / (max - min))); updateMessage(); }
        @Override protected void updateMessage() {
            double v = min + this.value * (max - min);
            setMessage(Component.literal(label + ": " + (pct ? String.valueOf(Math.round(v)) + "%" : String.format(Locale.ROOT, "%.2f", v))));
        }
        @Override protected void applyValue() { set.accept(min + this.value * (max - min)); }
    }

    private Slider add(int x, int y, int w, String label, double min, double max, boolean pct, DoubleSupplier g, DoubleConsumer s) {
        Slider sl = new Slider(x, y, w, label, min, max, pct, g, s);
        sliders.add(sl); addRenderableWidget(sl); return sl;
    }

    @Override
    protected void init() {
        sliders.clear();
        int cx = this.width / 2, top = 8;
        enabledBtn = addRenderableWidget(Button.builder(Component.literal(""), b -> { ItemSizeConfig.INSTANCE.enabled = !ItemSizeConfig.INSTANCE.enabled; refresh(); })
            .bounds(cx - 160, top, 156, 20).build());
        handBtn = addRenderableWidget(Button.builder(Component.literal(""), b -> { offhand = !offhand; refresh(); })
            .bounds(cx + 4, top, 156, 20).build());
        search = new EditBox(this.font, cx - 160, top + 24, 320, 20, Component.literal("Search"));
        search.setHint(Component.literal("Search items..."));
        search.setResponder(s -> filter());
        addRenderableWidget(search);
        setInitialFocus(search);

        cols = Math.max(4, Math.min(14, 320 / CELL));
        int bottom = 5 * 22 + 6;                                   // 4 slider rows + button row
        rows = Math.max(2, (this.height - top - 50 - bottom - 14) / CELL);
        gx = cx - cols * CELL / 2; gy = top + 50;

        int by = gy + rows * CELL + 8, lx = cx - 160, rx = cx + 4, w = 156;
        ItemSizeConfig c = ItemSizeConfig.INSTANCE;
        add(lx, by, w, "Size", 10, 300, true,
            () -> { var t = cur(); return t != null && t.scale >= 0 ? t.scale : c.globalPercent; },
            v -> { var t = cur(); if (t == null) c.globalPercent = (int) Math.round(v); else t.scale = (int) Math.round(v); });
        add(rx, by, w, "X", -1, 1, false, () -> { var t = cur(); return t == null ? 0 : t.x; }, v -> { var t = cur(); if (t != null) t.x = (float) v; });
        add(lx, by + 22, w, "Y", -1, 1, false, () -> { var t = cur(); return t == null ? 0 : t.y; }, v -> { var t = cur(); if (t != null) t.y = (float) v; });
        add(rx, by + 22, w, "Z", -1, 1, false, () -> { var t = cur(); return t == null ? 0 : t.z; }, v -> { var t = cur(); if (t != null) t.z = (float) v; });
        add(lx, by + 44, w, "Rotate X", -180, 180, false, () -> { var t = cur(); return t == null ? 0 : t.rotX; }, v -> { var t = cur(); if (t != null) t.rotX = (float) v; });
        add(rx, by + 44, w, "Rotate Y", -180, 180, false, () -> { var t = cur(); return t == null ? 0 : t.rotY; }, v -> { var t = cur(); if (t != null) t.rotY = (float) v; });
        add(lx, by + 66, w, "Rotate Z", -180, 180, false, () -> { var t = cur(); return t == null ? 0 : t.rotZ; }, v -> { var t = cur(); if (t != null) t.rotZ = (float) v; });
        addRenderableWidget(Button.builder(Component.literal("Reset this item"), b -> {
            if (selected != null) { cur().reset(); } else { c.globalPercent = 100; } syncAll(); })
            .bounds(rx, by + 66, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset ALL"), b -> { c.items.clear(); c.globalPercent = 100; syncAll(); })
            .bounds(lx, by + 92, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(rx, by + 92, w, 20).build());
        filter(); refresh();
    }

    private void syncAll() { for (Slider s : sliders) { s.sync(); s.active = selected != null || s.label.equals("Size"); } }

    private void refresh() {
        enabledBtn.setMessage(Component.literal("Mod: " + (ItemSizeConfig.INSTANCE.enabled ? "ON" : "OFF")));
        handBtn.setMessage(Component.literal("Hand: " + (offhand ? "OFF HAND" : "MAIN HAND")));
        syncAll();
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
        if (hit != null) { selected = hit; syncAll(); return true; }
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
            if (it == selected) g.fill(x, y, x + CELL, y + CELL, 0x80FFFFFF);
            else if (ItemSizeConfig.INSTANCE.customised(id(it))) g.fill(x, y, x + CELL, y + CELL, 0x6055FF55);
            else if (it == hover) g.fill(x, y, x + CELL, y + CELL, 0x40FFFFFF);
            g.renderItem(new ItemStack(it), x + 3, y + 3);
        }
        if (hover != null) g.setTooltipForNextFrame(this.font, Component.literal(hover.getName().getString()), mouseX, mouseY);
        String info = selected == null ? "Click an item to edit it (Size alone = all items)" : "Editing: " + selected.getName().getString() + " (" + (offhand ? "off hand" : "main hand") + ")";
        g.drawCenteredString(this.font, info, this.width / 2, gy + rows * CELL - 1 + 0, 0xFFA0A0A0);
    }
}
