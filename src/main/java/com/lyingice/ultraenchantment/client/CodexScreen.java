package com.lyingice.ultraenchantment.client;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.CodexData;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.registry.UEClientState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;

/** 图鉴界面。 */
public class CodexScreen extends Screen {
    private static final int PANEL_W = 260;
    private static final int PANEL_H = 204;
    private static final int SCROLL_UP_X = 228;
    private static final int SCROLL_DOWN_X = 242;
    private static final int SCROLL_Y = 7;
    private static final int SCROLL_SIZE = 12;
    private static final int HEADER_Y = 24;
    private static final int LIST_X = 10;
    private static final int LIST_Y = 36;
    private static final int LIST_W = 240;
    private static final int ROW_H = 20;
    private static final int ROWS = 8;
    private static final int NAME_X = 4;
    private static final int NAME_MAX_W = 118;
    private static final int CHIP_X = 128;
    private static final int CHIP_W = 26;
    private static final int CHIP_H = 14;
    private static final int CHIP_GAP = 2;

    private int leftPos;
    private int topPos;
    private int scroll;
    private LineageTier shownTier = LineageTier.NATIVE;
    private List<Enchantment> entries = List.of();

    public CodexScreen() {
        super(Component.translatable("container.ultraenchantment.codex.button"));
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - PANEL_W) / 2;
        this.topPos = (this.height - PANEL_H) / 2;
        this.rebuild();
    }

    private void rebuild() {
        List<Enchantment> out = new ArrayList<>();
        for (Enchantment ench : BuiltInRegistries.ENCHANTMENT) {
            out.add(ench);
        }
        out.sort(Comparator.comparing(h -> {
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(h);
            return id == null ? "" : id.toString();
        }));
        this.entries = out;
        this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, out.size() - ROWS)));
    }

    private CodexData codex() {
        return UEClientState.codex();
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        graphics.fill(0, 0, this.width, this.height, 0xC0101010);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;
        GuiRender.background(graphics, GuiSprites.CODEX, x, y, PANEL_W, PANEL_H);
        graphics.drawString(this.font, this.title, x + 10, y + 8, GuiRender.TEXT, false);
        GuiRender.miniButton(graphics, x + SCROLL_UP_X, y + SCROLL_Y,
                inside(mouseX, mouseY, SCROLL_UP_X, SCROLL_Y, SCROLL_SIZE, SCROLL_SIZE), canScrollUp());
        GuiRender.miniButton(graphics, x + SCROLL_DOWN_X, y + SCROLL_Y,
                inside(mouseX, mouseY, SCROLL_DOWN_X, SCROLL_Y, SCROLL_SIZE, SCROLL_SIZE), canScrollDown());
        GuiRender.arrow(graphics, x + SCROLL_UP_X, y + SCROLL_Y, true, canScrollUp());
        GuiRender.arrow(graphics, x + SCROLL_DOWN_X, y + SCROLL_Y, false, canScrollDown());
        this.renderHeader(graphics, mouseX, mouseY);
        this.renderRows(graphics, mouseX, mouseY);
    }

    private void renderHeader(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.drawString(this.font, Component.translatable("container.ultraenchantment.codex.col.enchantment"),
                x + LIST_X + NAME_X, y + HEADER_Y, GuiRender.TEXT_DIM, false);
        graphics.drawString(this.font, Component.translatable("container.ultraenchantment.codex.hint"),
                x + 42, y + 9, GuiRender.TEXT_OFF, false);
        int hovered = this.tierHeaderAt(mouseX, mouseY);
        for (int j = 0; j < LineageTier.values().length; j++) {
            LineageTier tier = LineageTier.values()[j];
            int color = tier == this.shownTier ? GuiRender.TEXT_OK
                    : (hovered == j ? GuiRender.TEXT : GuiRender.TEXT_DIM);
            GuiRender.centered(graphics, this.font, Component.translatable(tierKey(tier)),
                    x + LIST_X + CHIP_X + j * (CHIP_W + CHIP_GAP), y + HEADER_Y,
                    CHIP_W, color, false);
        }
    }

    private int tierChipTierAt(double mouseX, double mouseY) {
        int left = this.leftPos + LIST_X + CHIP_X;
        int top = this.topPos + LIST_Y;
        for (int i = 0; i < ROWS; i++) {
            int rowY = top + i * ROW_H + 3;
            if (mouseY < rowY || mouseY >= rowY + CHIP_H) {
                continue;
            }
            for (int j = 0; j < LineageTier.values().length; j++) {
                int x0 = left + j * (CHIP_W + CHIP_GAP);
                if (mouseX >= x0 && mouseX < x0 + CHIP_W) {
                    return j;
                }
            }
        }
        return -1;
    }

    private int tierHeaderAt(double mouseX, double mouseY) {
        int y0 = this.topPos + HEADER_Y - 2;
        if (mouseY < y0 || mouseY >= y0 + 12) {
            return -1;
        }
        int left = this.leftPos + LIST_X + CHIP_X;
        for (int j = 0; j < LineageTier.values().length; j++) {
            int x0 = left + j * (CHIP_W + CHIP_GAP);
            if (mouseX >= x0 && mouseX < x0 + CHIP_W) {
                return j;
            }
        }
        return -1;
    }

    private void renderRows(GuiGraphics graphics, int mouseX, int mouseY) {
        int left = this.leftPos + LIST_X;
        int top = this.topPos + LIST_Y;
        CodexData codex = this.codex();
        if (this.entries.isEmpty()) {
            graphics.drawString(this.font, Component.translatable("container.ultraenchantment.codex.empty"),
                    left + 5, top + 6, GuiRender.TEXT_DIM, false);
            return;
        }
        for (int i = 0; i < ROWS; i++) {
            int index = this.scroll + i;
            if (index >= this.entries.size()) {
                break;
            }
            Enchantment ench = this.entries.get(index);
            ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(ench);
            if (rootId == null) {
                continue;
            }
            int rowY = top + i * ROW_H;
            if (mouseX >= left && mouseX < left + LIST_W && mouseY >= rowY && mouseY < rowY + ROW_H) {
                graphics.fill(left, rowY, left + LIST_W, rowY + ROW_H, GuiRender.HOVER_TINT);
            }
            Component display = this.displayName(ench, rootId);
            String name = this.font.plainSubstrByWidth(display.getString(), NAME_MAX_W);
            int nameColor = this.tierExists(rootId) ? GuiRender.TEXT : GuiRender.TEXT_OFF;
            graphics.drawString(this.font, name, left + NAME_X, rowY + 6, nameColor, false);
            for (int j = 0; j < LineageTier.values().length; j++) {
                LineageTier tier = LineageTier.values()[j];
                boolean unlocked = codex.isUnlocked(rootId, tier);
                GuiRender.chip(graphics, left + CHIP_X + j * (CHIP_W + CHIP_GAP), rowY + 3,
                        unlocked, unlocked && tier == this.shownTier,
                        this.tierChipTierAt(mouseX, mouseY) == j);
                GuiRender.centered(graphics, this.font, Component.translatable(tierKey(tier)),
                        left + CHIP_X + j * (CHIP_W + CHIP_GAP), rowY + 7, CHIP_W,
                        unlocked ? GuiRender.TEXT : GuiRender.TEXT_OFF, false);
            }
        }
    }

    private static String tierKey(LineageTier tier) {
        return "tier." + Ultraenchantment.MODID + "." + tier.id();
    }

    private Component displayName(Enchantment ench, ResourceLocation rootId) {
        if (this.shownTier == LineageTier.NATIVE) {
            return Component.translatable(ench.getDescriptionId());
        }
        String key = "enchantment." + Ultraenchantment.MODID + "."
                + this.shownTier.id() + "." + rootId.getPath();
        return Language.getInstance().has(key)
                ? Component.translatable(key)
                : Component.translatable(ench.getDescriptionId());
    }

    private boolean tierExists(ResourceLocation rootId) {
        if (this.shownTier == LineageTier.NATIVE) {
            return true;
        }
        return Language.getInstance().has("enchantment." + Ultraenchantment.MODID + "."
                + this.shownTier.id() + "." + rootId.getPath());
    }

    private boolean inside(double mouseX, double mouseY, int relX, int relY, int w, int h) {
        return mouseX >= this.leftPos + relX && mouseX < this.leftPos + relX + w
                && mouseY >= this.topPos + relY && mouseY < this.topPos + relY + h;
    }

    private boolean canScrollUp() {
        return this.scroll > 0;
    }

    private boolean canScrollDown() {
        return this.scroll + ROWS < this.entries.size();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int header = this.tierHeaderAt(mouseX, mouseY);
            if (header >= 0) {
                this.shownTier = LineageTier.values()[header];
                return true;
            }
            int chip = this.tierChipTierAt(mouseX, mouseY);
            if (chip >= 0) {
                this.shownTier = LineageTier.values()[chip];
                return true;
            }
            if (inside(mouseX, mouseY, SCROLL_UP_X, SCROLL_Y, SCROLL_SIZE, SCROLL_SIZE)) {
                if (canScrollUp()) {
                    this.scroll--;
                }
                return true;
            }
            if (inside(mouseX, mouseY, SCROLL_DOWN_X, SCROLL_Y, SCROLL_SIZE, SCROLL_SIZE)) {
                if (canScrollDown()) {
                    this.scroll++;
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (scrollY > 0 && canScrollUp()) {
            this.scroll--;
            return true;
        }
        if (scrollY < 0 && canScrollDown()) {
            this.scroll++;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
