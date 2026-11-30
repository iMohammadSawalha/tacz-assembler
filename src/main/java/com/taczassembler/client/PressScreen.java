package com.taczassembler.client;

import com.taczassembler.TaczAssemblerMod;
import com.taczassembler.blockentity.PressControls;
import com.taczassembler.blockentity.PressControls.Face;
import com.taczassembler.blockentity.PressControls.Mode;
import com.taczassembler.blockentity.PressControls.Redstone;
import com.taczassembler.blockentity.PressControls.Status;
import com.taczassembler.crafting.InputAllocation;
import com.taczassembler.item.BlueprintItem;
import com.taczassembler.item.UpgradeItem;
import com.taczassembler.menu.PressMenu;
import com.taczassembler.menu.PressMenu.Field;
import com.taczassembler.menu.PressMenu.Tab;
import com.taczassembler.registry.ModContent;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;

import static com.taczassembler.inventory.PressInventory.*;
import static com.taczassembler.blockentity.PressBlockEntity.STOCK_STEP;
import static com.taczassembler.menu.PressMenu.*;

/**
 * Thermal-style machine screen: a light 198x166 panel (176 plus the ammo box column) with the energy gauge on the left,
 * one horizontal row of six inputs, a progress arrow and a three-slot output column, plus
 * expandable side tabs (Info on the left; Sides, Upgrades and Redstone on the right).
 * All text is drawn at the font's native size.
 */
public final class PressScreen extends AbstractContainerScreen<PressMenu> {
    // Progress arrow; also used by the JEI plugin as the recipe click area.
    public static final int PROGRESS_X = 131;
    public static final int PROGRESS_Y = 43;
    public static final int PROGRESS_WIDTH = 18;
    public static final int PROGRESS_HEIGHT = 13;

    private static final ResourceLocation PANEL = texture("ammunition_press");
    private static final ResourceLocation SHEET = texture("controls");
    private static final int SHEET_SIZE = 128;

    private static final int TEXT = 0x404040;
    private static final int MUTED = 0x707070;
    private static final int WARNING = 0xB02A20;
    private static final int GOOD = 0x2F7A2A;
    private static final int TAB_TEXT = 0x2A2A2A;

    private static final int ENERGY_X = 7;
    private static final int ENERGY_Y = 17;
    private static final int ENERGY_W = 12;
    private static final int ENERGY_H = 53;
    private static final int ENERGY_FILL_U = 48;
    private static final int INFO_X = 42;
    private static final int INFO_WIDTH = 106;
    private static final int NAME_Y = 19;
    private static final int DETAIL_Y = 29;
    private static final int IMPRINT_X = INFO_X;
    private static final int IMPRINT_Y = 28;
    private static final int IMPRINT_W = 48;
    private static final int IMPRINT_H = 12;

    private static final int TAB_WIDTH = 112;
    private static final List<java.util.function.Supplier<Item>> UPGRADE_ITEMS = List.of(ModContent.SPEED_UPGRADE::get,
            ModContent.EFFICIENCY_UPGRADE::get, ModContent.PARALLEL_UPGRADE::get, ModContent.MUFFLER_UPGRADE::get);
    private static final int TAB_OVERLAP = 4;
    private static final int NET_X = (TAB_WIDTH - 54) / 2;
    private static final int NET_Y = 24;
    private static final int LEGEND_Y = NET_Y + 58;
    private static final int TOGGLE_Y = LEGEND_Y + 25;
    private static final int REDSTONE_Y = 24;
    private static final int REDSTONE_SIZE = 20;
    private static final int STOCK_BUTTON_W = 20;
    private static final int STOCK_BUTTON_H = 16;
    private static final int STOCK_ROW_Y = 36;
    private static final int UPGRADES_HEIGHT = MUFFLER_Y + 48 - (TAB_TOP + TAB_HANDLE + TAB_GAP);
    private static final int BOX_ARROW_X = BOX_X + 3;
    private static final int BOX_ARROW_Y = BOX_IN_Y + 20;
    private static final int BOX_ARROW_U = 0;
    private static final int BOX_ARROW_V = 96;
    private static final int BOX_ARROW_W = 13;
    private static final int BOX_ARROW_H = 18;
    private static final int WARNING_U = 64;
    private static final int WARNING_V = 32;

    private enum Panel {
        INFO(Tab.NONE, 0xFF8FC08A, 0),
        SIDES(Tab.SIDES, 0xFF7FA9D6, TOGGLE_Y + 28),
        UPGRADES(Tab.UPGRADES, 0xFFE0BE5C, UPGRADES_HEIGHT),
        STOCK(Tab.STOCK, 0xFFB7A3DA, 86),
        REDSTONE(Tab.REDSTONE, 0xFFD9786E, 64);

        final Tab tab;
        final int color;
        final int height;

        Panel(Tab tab, int color, int height) {
            this.tab = tab;
            this.color = color;
            this.height = height;
        }

        boolean left() {
            return this == INFO;
        }

        Component title() {
            return label("tab." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private boolean infoOpen;
    private float infoAmount;
    private float rightAmount;
    @Nullable
    private Panel rightPanel;
    private long lastFrame;
    @Nullable
    private GunSmithTableRecipe recipe;

    public PressScreen(PressMenu menu, Inventory player, Component title) {
        super(menu, player, title);
        imageWidth = PANEL_WIDTH;
        imageHeight = 166;
        inventoryLabelX = 8;
        inventoryLabelY = 72;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
        titleLabelY = 6;
        lastFrame = 0;
        // A resize can leave both sides open on a window too narrow for them; keep the right-hand tab.
        if (infoOpen && menu.tab() != Tab.NONE && width < imageWidth + 2 * TAB_WIDTH) {
            infoOpen = false;
            infoAmount = 0;
        }
        syncUpgradeSlots();
    }

    // ---------------------------------------------------------------- tabs

    private void animateTabs() {
        long now = System.nanoTime();
        float step = lastFrame == 0 ? 1 : Math.min(1, (now - lastFrame) / 120_000_000F);
        lastFrame = now;
        infoAmount = approach(infoAmount, infoOpen, step);
        rightAmount = approach(rightAmount, menu.tab() != Tab.NONE, step);
        if (rightAmount == 0 && menu.tab() == Tab.NONE) {
            rightPanel = null;
        }
        syncUpgradeSlots();
    }

    private static float approach(float value, boolean open, float step) {
        return open ? Math.min(1, value + step) : Math.max(0, value - step);
    }

    private void syncUpgradeSlots() {
        menu.showUpgradeSlots(isOpen(Panel.UPGRADES));
    }

    private void toggle(Panel panel) {
        click();
        boolean narrow = width < imageWidth + 2 * TAB_WIDTH;
        if (panel.left()) {
            infoOpen = !infoOpen;
            if (infoOpen && narrow && menu.tab() != Tab.NONE) {
                menu.setTab(Tab.NONE);
                send(FIRST_TAB + Tab.NONE.ordinal());
                rightAmount = 0;
                rightPanel = null;
                syncUpgradeSlots();
            }
            return;
        }
        Tab target = menu.tab() == panel.tab ? Tab.NONE : panel.tab;
        if (target != Tab.NONE && narrow && infoOpen) {
            infoOpen = false;
            infoAmount = 0;
        }
        if (target != Tab.NONE && rightPanel != panel) {
            rightAmount = 0;
            rightPanel = panel;
        }
        menu.setTab(target);
        send(FIRST_TAB + target.ordinal());
        syncUpgradeSlots();
    }

    private float amount(Panel panel) {
        return panel.left() ? infoAmount : panel == rightPanel ? rightAmount : 0;
    }

    private boolean isOpen(Panel panel) {
        return panel.left() ? infoOpen && infoAmount == 1
                : panel == rightPanel && menu.tab() == panel.tab && rightAmount == 1;
    }

    private int tabWidth(Panel panel) {
        return Mth.lerpInt(amount(panel), TAB_HANDLE, TAB_WIDTH);
    }

    private int tabHeight(Panel panel) {
        return Mth.lerpInt(amount(panel), TAB_HANDLE, panel == Panel.INFO ? infoHeight() : panel.height);
    }

    /** The Info tab grows with the wrapped status text. */
    private int infoHeight() {
        return 24 + font.split(statusText(), TAB_WIDTH - 12).size() * 10 + 4 + costLines().size() * 10 + 4;
    }

    /** Top edge of a tab, relative to the panel. Right tabs stack below each other. */
    private int tabY(Panel panel) {
        int y = TAB_TOP;
        if (panel.left()) {
            return y;
        }
        for (Panel above : List.of(Panel.SIDES, Panel.UPGRADES, Panel.STOCK)) {
            if (above.ordinal() < panel.ordinal()) {
                y += tabHeight(above) + TAB_GAP;
            }
        }
        return y;
    }

    /** Left edge of the tab's content area, relative to the panel. */
    private int tabX(Panel panel) {
        return panel.left() ? -tabWidth(panel) : imageWidth;
    }

    private Rect2i tabBounds(Panel panel) {
        int x = panel.left() ? tabX(panel) : imageWidth - TAB_OVERLAP;
        return new Rect2i(leftPos + x, topPos + tabY(panel), tabWidth(panel) + TAB_OVERLAP, tabHeight(panel));
    }

    public List<Rect2i> extraAreas() {
        List<Rect2i> areas = new ArrayList<>();
        for (Panel panel : Panel.values()) {
            areas.add(tabBounds(panel));
        }
        return areas;
    }

    /**
     * Keeps open side tabs on screen: the panel stays centered when there is room and slides sideways
     * on narrow windows (large GUI scale) so an open tab never runs off the edge.
     */
    private void layout() {
        int left = infoOpen ? TAB_WIDTH : TAB_HANDLE;
        int right = menu.tab() != Tab.NONE ? TAB_WIDTH : TAB_HANDLE;
        int centered = (width - imageWidth) / 2;
        int min = left;
        int max = width - imageWidth - right;
        if (min > max) {
            // Too narrow for the panel, the open tab and the opposite handle: let collapsed handles go off-screen.
            min = infoOpen ? TAB_WIDTH : 0;
            max = width - imageWidth - (menu.tab() != Tab.NONE ? TAB_WIDTH : 0);
        }
        leftPos = min <= max ? Mth.clamp(centered, min, max) : centered;
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        layout();
        int x = (int) mouseX - leftPos;
        int y = (int) mouseY - topPos;
        for (Panel panel : Panel.values()) {
            int handleX = panel.left() ? tabX(panel) : imageWidth;
            if (inside(x, y, handleX, tabY(panel), tabWidth(panel), TAB_HANDLE) && button == 0) {
                toggle(panel);
                return true;
            }
        }
        if (isOpen(Panel.SIDES)) {
            for (Face face : Face.values()) {
                if (inside(x, y, faceX(face), faceY(face), 18, 18)) {
                    click();
                    boolean reverse = button == 1 || hasShiftDown();
                    send((reverse ? FIRST_REVERSE_FACE : FIRST_FACE) + face.ordinal());
                    return true;
                }
            }
            if (inside(x, y, imageWidth + 6, tabY(Panel.SIDES) + TOGGLE_Y - 1, TAB_WIDTH - 10, 11)) {
                click();
                send(AUTO_PULL);
                return true;
            }
            if (inside(x, y, imageWidth + 6, tabY(Panel.SIDES) + TOGGLE_Y + 12, TAB_WIDTH - 10, 11)) {
                click();
                send(AUTO_PUSH);
                return true;
            }
        }
        if (isOpen(Panel.REDSTONE)) {
            for (Redstone mode : Redstone.values()) {
                if (inside(x, y, redstoneX(mode), tabY(Panel.REDSTONE) + REDSTONE_Y, REDSTONE_SIZE, REDSTONE_SIZE)) {
                    click();
                    send(FIRST_REDSTONE + mode.ordinal());
                    return true;
                }
            }
        }
        if (isOpen(Panel.STOCK)) {
            int rowY = tabY(Panel.STOCK) + STOCK_ROW_Y;
            boolean big = hasShiftDown();
            if (inside(x, y, stockMinusX(), rowY, STOCK_BUTTON_W, STOCK_BUTTON_H)) {
                click();
                send(big ? STOCK_DOWN_BIG : STOCK_DOWN);
                return true;
            }
            if (inside(x, y, stockPlusX(), rowY, STOCK_BUTTON_W, STOCK_BUTTON_H)) {
                click();
                send(big ? STOCK_UP_BIG : STOCK_UP);
                return true;
            }
        }
        if (canImprint() && inside(x, y, IMPRINT_X, IMPRINT_Y, IMPRINT_W, IMPRINT_H)) {
            click();
            send(IMPRINT);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        for (Panel panel : Panel.values()) {
            if (tabBounds(panel).contains((int) mouseX, (int) mouseY)) {
                return false;
            }
        }
        return super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }

    private void send(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private void click() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    // ---------------------------------------------------------------- rendering

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        recipe = menu.recipe();
        animateTabs();
        layout();
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        List<Component> tooltip = tooltip(mouseX - leftPos, mouseY - topPos);
        if (!tooltip.isEmpty()) {
            graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        for (Panel panel : Panel.values()) {
            drawTab(graphics, panel);
        }
        graphics.blit(PANEL, leftPos, topPos, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);

        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        int mx = mouseX - leftPos;
        int my = mouseY - topPos;

        int fill = Mth.ceil((ENERGY_H - 2) * fraction(Field.ENERGY, Field.CAPACITY));
        if (fill > 0) {
            int offset = ENERGY_H - 2 - fill;
            sprite(graphics, ENERGY_X + 1, ENERGY_Y + 1 + offset, ENERGY_FILL_U, offset, ENERGY_W - 2, fill);
        }
        sprite(graphics, PROGRESS_X, PROGRESS_Y, 0, 0, PROGRESS_WIDTH, PROGRESS_HEIGHT);
        int progress = Mth.ceil(PROGRESS_WIDTH * fraction(Field.PROGRESS, Field.TICKS));
        if (progress > 0) {
            sprite(graphics, PROGRESS_X, PROGRESS_Y, 0, 16, progress, PROGRESS_HEIGHT);
        }
        // Slot colours match the Sides legend (Mekanism style): inputs In-blue, outputs Out-orange.
        for (int i = 0; i < INPUT_COUNT; i++) {
            tintSlot(graphics, INPUT_X + i * 18, INPUT_Y, PortColors.color(Mode.IN));
        }
        for (int i = 0; i < OUTPUT_COUNT; i++) {
            tintSlot(graphics, OUTPUT_X, OUTPUT_Y - 18 + i * 18, PortColors.color(Mode.OUT));
        }
        tintSlot(graphics, BOX_X, BOX_IN_Y, PortColors.color(Mode.IN));
        tintSlot(graphics, BOX_X, BOX_OUT_Y, PortColors.color(Mode.OUT));
        drawGhosts(graphics);
        drawBoxColumn(graphics);
        // A partly supplied ingredient sitting in its own column still gets the shortage wash (under the item).
        int missing = menu.status() == Status.MISSING_INPUTS ? menu.value(Field.MISSING_INGREDIENT) : -1;
        if (missing >= 0 && missing < INPUT_COUNT && menu.getSlot(INPUT + missing).hasItem()) {
            int sx = INPUT_X + 1 + missing * 18;
            graphics.fill(sx, INPUT_Y + 1, sx + 16, INPUT_Y + 17, 0x80D2281E);
        }
        if (menu.status() == Status.OUTPUT_FULL) {
            for (int i = 0; i < OUTPUT_COUNT; i++) {
                graphics.fill(OUTPUT_X + 1, OUTPUT_Y - 17 + i * 18, OUTPUT_X + 17, OUTPUT_Y - 1 + i * 18, 0x55E0281E);
            }
        }

        if (isOpen(Panel.INFO)) {
            drawInfo(graphics);
        }
        if (isOpen(Panel.SIDES)) {
            drawSides(graphics, mx, my);
        }
        if (isOpen(Panel.UPGRADES)) {
            drawUpgrades(graphics);
        }
        if (isOpen(Panel.REDSTONE)) {
            drawRedstone(graphics, mx, my);
        }
        if (isOpen(Panel.STOCK)) {
            drawStock(graphics, mx, my);
        }
        if (canImprint()) {
            drawButton(graphics, IMPRINT_X, IMPRINT_Y, IMPRINT_W, IMPRINT_H,
                    inside(mx, my, IMPRINT_X, IMPRINT_Y, IMPRINT_W, IMPRINT_H), false);
            Component text = label("imprint");
            graphics.drawString(font, text, IMPRINT_X + (IMPRINT_W - font.width(text)) / 2, IMPRINT_Y + 2, TEXT, false);
        }
        graphics.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);

        ItemStack template = menu.template();
        Component name;
        int nameColor = TEXT;
        if (template.isEmpty()) {
            name = label("no_template");
            nameColor = MUTED;
        } else if (BlueprintItem.isBlank(template)) {
            name = label("ammo_blueprint");
        } else if (recipe != null) {
            name = Component.literal(ChatFormatting.stripFormatting(recipe.getOutput().getHoverName().getString()));
        } else {
            ResourceLocation id = BlueprintItem.ammoId(template);
            name = Component.literal(id == null ? "?" : id.toString());
        }
        graphics.drawString(font, clip(name, INFO_WIDTH), INFO_X, NAME_Y, nameColor, false);
        if (!canImprint() && recipe != null) {
            graphics.drawString(font, clip(label("yield_line", number(recipe.getOutput().getCount())), INFO_WIDTH),
                    INFO_X, DETAIL_Y, MUTED, false);
        }
    }

    private void drawGhosts(GuiGraphics graphics) {
        if (menu.template().isEmpty()) {
            ghost(graphics, new ItemStack(ModContent.BLUEPRINT.get()), TEMPLATE_X + 1, TEMPLATE_Y + 1, 0);
        }
        if (recipe == null) {
            return;
        }
        List<GunSmithTableIngredient> ingredients = recipe.getInputs();
        int missing = menu.status() == Status.MISSING_INPUTS ? menu.value(Field.MISSING_INGREDIENT) : -1;
        for (int i = 0; i < ingredients.size() && i < INPUT_COUNT; i++) {
            if (!menu.getSlot(INPUT + i).hasItem()) {
                ghost(graphics, displayStack(ingredients.get(i)), INPUT_X + 1 + i * 18, INPUT_Y + 1,
                        ingredients.get(i).getCount(), i == missing);
            }
        }
        boolean outputEmpty = true;
        for (int i = 0; i < 3; i++) {
            outputEmpty &= !menu.getSlot(OUTPUT + i).hasItem();
        }
        if (outputEmpty) {
            ghost(graphics, recipe.getOutput().copyWithCount(1), OUTPUT_X + 1, OUTPUT_Y + 1, 0);
        }
    }

    /** The ammo box column: an empty box goes in at the top; the down arrow fills with it. */
    private void drawBoxColumn(GuiGraphics graphics) {
        sprite(graphics, BOX_ARROW_X, BOX_ARROW_Y, BOX_ARROW_U, BOX_ARROW_V, BOX_ARROW_W, BOX_ARROW_H);
        int fill = Mth.ceil(BOX_ARROW_H * Mth.clamp(menu.value(Field.BOX_FILL) / 1000F, 0, 1));
        if (fill > 0) {
            sprite(graphics, BOX_ARROW_X, BOX_ARROW_Y, BOX_ARROW_U + 16, BOX_ARROW_V, BOX_ARROW_W, fill);
        }
        if (!menu.getSlot(BOX_IN).hasItem()) {
            ghost(graphics, emptyBox(), BOX_X + 1, BOX_IN_Y + 1, 0);
        }
    }

    private static ItemStack emptyBox() {
        Item box = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                ResourceLocation.fromNamespaceAndPath("tacz", "ammo_box"));
        return box == null ? ItemStack.EMPTY : new ItemStack(box);
    }

    /** Recolours a slot frame's bevel and faintly tints its well. */
    private static void tintSlot(GuiGraphics graphics, int x, int y, int rgb) {
        int base = 0xFF000000 | rgb;
        int dark = mix(base, 0xFF000000, .45F);
        int light = mix(base, 0xFFFFFFFF, .35F);
        graphics.fill(x, y, x + 17, y + 1, dark);
        graphics.fill(x, y, x + 1, y + 17, dark);
        graphics.fill(x + 1, y + 17, x + 18, y + 18, light);
        graphics.fill(x + 17, y + 1, x + 18, y + 18, light);
        graphics.fill(x + 1, y + 1, x + 17, y + 17, 0x30000000 | rgb);
    }

    /** Problems the Info tab handle flags with a warning sign. */
    private boolean hasProblem() {
        Status status = menu.status();
        return status.isStalled() || status == Status.NO_POWER;
    }

    private void ghost(GuiGraphics graphics, ItemStack stack, int x, int y, int count) {
        ghost(graphics, stack, x, y, count, false);
    }

    /** A faded item in an empty slot, with an optional required count; missing ones get a red wash. */
    private void ghost(GuiGraphics graphics, ItemStack stack, int x, int y, int count, boolean missing) {
        if (stack.isEmpty()) {
            return;
        }
        graphics.renderFakeItem(stack, x, y);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        graphics.fill(x, y, x + 16, y + 16, 0x998B8B8B);
        if (missing) {
            graphics.fill(x, y, x + 16, y + 16, 0x80D2281E);
        }
        if (count > 1) {
            String text = number(count);
            graphics.drawString(font, text, x + 17 - font.width(text), y + 9, 0xFFFFFF, true);
        }
        graphics.pose().popPose();
    }

    private void drawTab(GuiGraphics graphics, Panel panel) {
        Rect2i b = tabBounds(panel);
        int x = b.getX();
        int y = b.getY();
        int w = b.getWidth();
        int h = b.getHeight();
        int outline = 0xFF1E1E1E;
        int light = mix(panel.color, 0xFFFFFFFF, .45F);
        int dark = mix(panel.color, 0xFF000000, .3F);
        boolean left = panel.left();
        // Outline on the three outer sides with 1px rounded corners; the inner side tucks under the panel.
        graphics.fill(x + 1, y, x + w - 1, y + 1, outline);
        graphics.fill(x + 1, y + h - 1, x + w - 1, y + h, outline);
        if (left) {
            graphics.fill(x, y + 1, x + 1, y + h - 1, outline);
        } else {
            graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, outline);
        }
        int innerLeft = left ? x + 1 : x;
        int innerRight = left ? x + w : x + w - 1;
        graphics.fill(innerLeft, y + 1, innerRight, y + h - 1, panel.color);
        graphics.fill(innerLeft, y + 1, innerRight, y + 2, light);
        if (left) {
            graphics.fill(innerLeft, y + 1, innerLeft + 1, y + h - 1, light);
        }
        graphics.fill(innerLeft, y + h - 2, innerRight, y + h - 1, dark);
        if (!left) {
            graphics.fill(innerRight - 1, y + 1, innerRight, y + h - 1, dark);
        }

        int iconX = leftPos + (left ? tabX(panel) : imageWidth) + 3;
        int iconY = y + 3;
        switch (panel) {
            case INFO -> graphics.blit(SHEET, iconX, iconY, hasProblem() && !isOpen(panel) ? WARNING_U : 0,
                    hasProblem() && !isOpen(panel) ? WARNING_V : 32, 16, 16, SHEET_SIZE, SHEET_SIZE);
            case STOCK -> graphics.renderItem(new ItemStack(Items.CHEST), iconX, iconY);
            case SIDES -> graphics.blit(SHEET, iconX, iconY, 16 * Face.FRONT.ordinal(), 64, 16, 16, SHEET_SIZE, SHEET_SIZE);
            case UPGRADES -> graphics.renderItem(new ItemStack(ModContent.SPEED_UPGRADE.get()), iconX, iconY);
            case REDSTONE -> graphics.renderItem(new ItemStack(Items.REDSTONE), iconX, iconY);
        }
        if (isOpen(panel)) {
            graphics.drawString(font, panel.title(), iconX + 20, iconY + 4, TAB_TEXT, false);
        }
    }

    private void drawInfo(GuiGraphics graphics) {
        int x = tabX(Panel.INFO) + 6;
        int y = tabY(Panel.INFO) + 24;
        y = wrapped(graphics, statusText(), x, y, TAB_WIDTH - 12, statusColor()) + 4;
        for (Component line : costLines()) {
            graphics.drawString(font, line, x, y, TAB_TEXT, false);
            y += 10;
        }
    }

    /** Duration, cost per batch, draw and, with Parallel upgrades, how many batches run at once. */
    private List<Component> costLines() {
        int ticks = Math.max(1, menu.value(Field.TICKS));
        int batches = Math.max(1, menu.value(Field.BATCHES));
        List<Component> lines = new ArrayList<>();
        lines.add(label("info_ticks", number(ticks)));
        lines.add(label("info_cost", number((double) menu.value(Field.COST) / batches)));
        lines.add(label("info_rate", number((double) menu.value(Field.COST) / ticks)));
        if (menu.value(Field.MAX_BATCHES) > 1) {
            lines.add(label("info_parallel", batches, menu.value(Field.MAX_BATCHES)));
        }
        return lines;
    }

    private void drawSides(GuiGraphics graphics, int mx, int my) {
        for (Face face : Face.values()) {
            drawFace(graphics, face, faceX(face), faceY(face), inside(mx, my, faceX(face), faceY(face), 18, 18));
        }
        int x = imageWidth + 6;
        int y = tabY(Panel.SIDES) + LEGEND_Y;
        legend(graphics, Mode.IN, x, y);
        legend(graphics, Mode.OUT, x + 54, y);
        legend(graphics, Mode.BOTH, x, y + 11);
        legend(graphics, Mode.OFF, x + 54, y + 11);

        int toggleY = tabY(Panel.SIDES) + TOGGLE_Y;
        checkbox(graphics, x, toggleY, menu.autoPull(), label("auto_input"));
        checkbox(graphics, x, toggleY + 13, menu.autoPush(), label("auto_output"));
    }

    private void legend(GuiGraphics graphics, Mode mode, int x, int y) {
        graphics.fill(x, y, x + 8, y + 8, 0xFF1E1E1E);
        graphics.fill(x + 1, y + 1, x + 7, y + 7, mode == Mode.OFF ? 0xFFB9B9B9 : 0xFF000000 | PortColors.color(mode));
        graphics.drawString(font, label("legend." + mode.name().toLowerCase(java.util.Locale.ROOT)), x + 11, y, TAB_TEXT, false);
    }

    private void checkbox(GuiGraphics graphics, int x, int y, boolean checked, Component text) {
        graphics.blit(SHEET, x, y - 1, checked ? 32 : 16, 32, 9, 9, SHEET_SIZE, SHEET_SIZE);
        graphics.drawString(font, text, x + 12, y, TAB_TEXT, false);
    }

    private void drawFace(GuiGraphics graphics, Face face, int x, int y, boolean hovered) {
        // Sunken frame like a slot, then the face picture, then the mode overlay.
        graphics.fill(x, y, x + 18, y + 18, 0xFFFFFFFF);
        graphics.fill(x, y, x + 17, y + 17, 0xFF373737);
        graphics.blit(SHEET, x + 1, y + 1, 16 * face.ordinal(), 64, 16, 16, SHEET_SIZE, SHEET_SIZE);
        Mode mode = menu.mode(face);
        if (mode != Mode.OFF) {
            int rgb = PortColors.color(mode);
            graphics.fill(x + 1, y + 1, x + 17, y + 17, 0x66000000 | rgb);
            int solid = 0xFF000000 | rgb;
            graphics.fill(x + 1, y + 1, x + 17, y + 3, solid);
            graphics.fill(x + 1, y + 15, x + 17, y + 17, solid);
            graphics.fill(x + 1, y + 3, x + 3, y + 15, solid);
            graphics.fill(x + 15, y + 3, x + 17, y + 15, solid);
        }
        if (hovered) {
            graphics.fill(x + 1, y + 1, x + 17, y + 17, 0x40FFFFFF);
        }
    }

    private int faceX(Face face) {
        int column = switch (face) {
            case LEFT -> 0;
            case TOP, FRONT, BOTTOM -> 1;
            case RIGHT, BACK -> 2;
        };
        return imageWidth + NET_X + column * 18;
    }

    private int faceY(Face face) {
        int row = switch (face) {
            case TOP -> 0;
            case LEFT, FRONT, RIGHT -> 1;
            case BOTTOM, BACK -> 2;
        };
        return tabY(Panel.SIDES) + NET_Y + row * 18;
    }

    private void drawUpgrades(GuiGraphics graphics) {
        drawUpgradeRow(graphics, SPEED, SPEED_Y, ModContent.SPEED_UPGRADE.get(), label("speed"));
        drawUpgradeRow(graphics, EFFICIENCY, EFFICIENCY_Y, ModContent.EFFICIENCY_UPGRADE.get(), label("efficiency"));
        drawUpgradeRow(graphics, PARALLEL, PARALLEL_Y, ModContent.PARALLEL_UPGRADE.get(), label("parallel"));
        drawUpgradeRow(graphics, MUFFLER, MUFFLER_Y, ModContent.MUFFLER_UPGRADE.get(), label("muffler"));
        int x = imageWidth + 6;
        int y = MUFFLER_Y + 24;
        graphics.fill(x, y - 3, imageWidth + TAB_WIDTH - 6, y - 2, mix(Panel.UPGRADES.color, 0xFF000000, .3F));
        int batches = Math.max(1, menu.value(Field.BATCHES));
        graphics.drawString(font, label("info_ticks", number(menu.value(Field.TICKS))), x, y, TAB_TEXT, false);
        graphics.drawString(font, label("info_cost", number((double) menu.value(Field.COST) / batches)), x, y + 10, TAB_TEXT, false);
    }

    /** One upgrade row: the slot, its name and installed/maximum (e.g. 0/4); the effect is in the tooltip. */
    private void drawUpgradeRow(GuiGraphics graphics, int slot, int slotY, Item upgrade, Component name) {
        int x = UPGRADE_X;
        graphics.fill(x, slotY, x + 18, slotY + 18, 0xFFFFFFFF);
        graphics.fill(x, slotY, x + 17, slotY + 17, 0xFF373737);
        graphics.fill(x + 1, slotY + 1, x + 17, slotY + 17, 0xFF8B8B8B);
        if (!menu.getSlot(slot).hasItem()) {
            ghost(graphics, new ItemStack(upgrade), x + 1, slotY + 1, 0);
        }
        graphics.drawString(font, name, x + 22, slotY + 5, TAB_TEXT, false);
        int limit = menu.getSlot(slot).getMaxStackSize();
        int installed = menu.getSlot(slot).getItem().getCount();
        String count = installed + "/" + limit;
        graphics.drawString(font, count, imageWidth + TAB_WIDTH - 6 - font.width(count), slotY + 5,
                installed >= limit ? GOOD : 0x5A4A1A, false);
    }

    private int redstoneX(Redstone mode) {
        return imageWidth + (TAB_WIDTH - 3 * REDSTONE_SIZE - 2 * 14) / 2 + mode.ordinal() * (REDSTONE_SIZE + 14);
    }

    private void drawRedstone(GuiGraphics graphics, int mx, int my) {
        int y = tabY(Panel.REDSTONE) + REDSTONE_Y;
        for (Redstone mode : Redstone.values()) {
            int x = redstoneX(mode);
            boolean selected = menu.redstone() == mode;
            drawButton(graphics, x, y, REDSTONE_SIZE, REDSTONE_SIZE, inside(mx, my, x, y, REDSTONE_SIZE, REDSTONE_SIZE), selected);
            graphics.renderItem(redstoneIcon(mode), x + 2, y + 2);
        }
        graphics.drawString(font, menu.redstone().label(), imageWidth + 6, y + REDSTONE_SIZE + 6, TAB_TEXT, false);
    }

    private int stockMinusX() {
        return imageWidth + 6;
    }

    private int stockPlusX() {
        return imageWidth + TAB_WIDTH - 6 - STOCK_BUTTON_W;
    }

    private void drawStock(GuiGraphics graphics, int mx, int my) {
        int top = tabY(Panel.STOCK);
        int x = imageWidth + 6;
        graphics.drawString(font, label("stock_keep"), x, top + 24, TAB_TEXT, false);
        int rowY = top + STOCK_ROW_Y;
        for (int buttonX : new int[] {stockMinusX(), stockPlusX()}) {
            drawButton(graphics, buttonX, rowY, STOCK_BUTTON_W, STOCK_BUTTON_H,
                    inside(mx, my, buttonX, rowY, STOCK_BUTTON_W, STOCK_BUTTON_H), false);
        }
        graphics.drawString(font, "-", stockMinusX() + (STOCK_BUTTON_W - font.width("-")) / 2, rowY + 4, TEXT, false);
        graphics.drawString(font, "+", stockPlusX() + (STOCK_BUTTON_W - font.width("+")) / 2 + 1, rowY + 4, TEXT, false);
        int limit = menu.value(Field.STOCK_LIMIT);
        Component value = limit > 0 ? Component.literal(number(limit)) : label("stock_off");
        int center = (stockMinusX() + STOCK_BUTTON_W + stockPlusX()) / 2;
        graphics.drawString(font, value, center - font.width(value) / 2, rowY + 4, limit > 0 ? TAB_TEXT : 0x5A4A6E, false);
        Component detail = limit > 0 ? label("stock_have", number(menu.value(Field.STOCK_COUNT))) : label("stock_off_hint");
        graphics.drawString(font, detail, x, rowY + STOCK_BUTTON_H + 6, 0x4A3A60, false);
        graphics.drawString(font, label("stock_shift"), x, rowY + STOCK_BUTTON_H + 18, 0x6A5A80, false);
    }

    private static ItemStack redstoneIcon(Redstone mode) {
        return new ItemStack(switch (mode) {
            case ALWAYS -> Items.GUNPOWDER;
            case WITH_SIGNAL -> Items.REDSTONE_TORCH;
            case WITHOUT_SIGNAL -> Items.REDSTONE;
        });
    }

    /** Raised vanilla-style button; pressed buttons are drawn sunken with a green rim. */
    private static void drawButton(GuiGraphics graphics, int x, int y, int w, int h, boolean hovered, boolean pressed) {
        graphics.fill(x, y, x + w, y + h, 0xFF1E1E1E);
        if (pressed) {
            graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF3F8F3F);
            graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF8B8B8B);
            return;
        }
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF555555);
        graphics.fill(x + 1, y + 1, x + w - 2, y + h - 2, 0xFFFFFFFF);
        graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, hovered ? 0xFFDADADA : 0xFFC6C6C6);
    }

    // ---------------------------------------------------------------- tooltips

    private List<Component> tooltip(int x, int y) {
        if (!isOpen(Panel.INFO) && hasProblem()
                && inside(x, y, tabX(Panel.INFO), tabY(Panel.INFO), TAB_HANDLE, TAB_HANDLE)) {
            List<Component> lines = new ArrayList<>();
            lines.add(statusText().copy().withStyle(ChatFormatting.RED));
            if (menu.missingReceiver()) {
                lines.add(receiverWarning());
            }
            lines.add(label("info_open").withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }
        for (Panel panel : Panel.values()) {
            int handleX = panel.left() ? tabX(panel) : imageWidth;
            if (inside(x, y, handleX, tabY(panel), TAB_HANDLE, TAB_HANDLE) && !isOpen(panel)) {
                return List.of(panel.title());
            }
        }
        if (inside(x, y, ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H)) {
            int ticks = Math.max(1, menu.value(Field.TICKS));
            List<Component> lines = new ArrayList<>();
            lines.add(label("energy", number(menu.value(Field.ENERGY)), number(menu.value(Field.CAPACITY))));
            lines.add(label("rate", number((double) menu.value(Field.COST) / ticks)).withStyle(ChatFormatting.GRAY));
            lines.add(label("cost", number(menu.value(Field.COST))).withStyle(ChatFormatting.GRAY));
            return lines;
        }
        if (inside(x, y, PROGRESS_X, PROGRESS_Y, PROGRESS_WIDTH, PROGRESS_HEIGHT)) {
            List<Component> lines = new ArrayList<>();
            lines.add(menu.status() == Status.WORKING
                    ? label("progress", number(menu.value(Field.PROGRESS)), number(menu.value(Field.TICKS)),
                            Mth.floor(100 * fraction(Field.PROGRESS, Field.TICKS)))
                    : statusText().copy().withStyle(hasProblem() ? ChatFormatting.RED : ChatFormatting.GRAY));
            if (ModList.get().isLoaded("jei")) {
                lines.add(label("jei_click").withStyle(ChatFormatting.GRAY));
            }
            return lines;
        }
        if (canImprint() && inside(x, y, IMPRINT_X, IMPRINT_Y, IMPRINT_W, IMPRINT_H)) {
            return List.of(label("imprint"), label("imprint_hint").withStyle(ChatFormatting.GRAY));
        }
        if (inside(x, y, INFO_X, NAME_Y - 2, INFO_WIDTH, 20)) {
            return recipeDetails();
        }
        if (hoveredSlot == null || !hoveredSlot.hasItem()) {
            if (menu.template().isEmpty() && inside(x, y, TEMPLATE_X, TEMPLATE_Y, 18, 18)) {
                return List.of(label("template_slot"), label("template_hint").withStyle(ChatFormatting.GRAY));
            }
            if (recipe != null && inside(x, y, INPUT_X, INPUT_Y, INPUT_COUNT * 18, 18)) {
                int input = (x - INPUT_X) / 18;
                if (input < recipe.getInputs().size()) {
                    GunSmithTableIngredient ingredient = recipe.getInputs().get(input);
                    int missing = InputAllocation.plan(menu.inputs(), recipe.getInputs()).missing()[input];
                    List<Component> lines = new ArrayList<>();
                    lines.add(ingredientName(ingredient));
                    lines.add(label("ingredient_count", number(ingredient.getCount())).withStyle(ChatFormatting.GRAY));
                    if (missing > 0) {
                        lines.add(label("need", number(missing)).withStyle(ChatFormatting.RED));
                    }
                    return lines;
                }
            }
            if (recipe != null && inside(x, y, OUTPUT_X, OUTPUT_Y - 18, 18, 54)) {
                return List.of(recipe.getOutput().getHoverName(),
                        label("yield_line", number(recipe.getOutput().getCount())).withStyle(ChatFormatting.GRAY));
            }
        }
        if (inside(x, y, BOX_X, BOX_IN_Y, 18, BOX_OUT_Y + 18 - BOX_IN_Y)
                && (hoveredSlot == null || !hoveredSlot.hasItem())) {
            if (inside(x, y, BOX_X, BOX_IN_Y, 18, 18)) {
                return List.of(label("box_in"), label("box_in_hint").withStyle(ChatFormatting.GRAY));
            }
            if (inside(x, y, BOX_X, BOX_OUT_Y, 18, 18)) {
                return List.of(label("box_out"), label("box_out_hint").withStyle(ChatFormatting.GRAY));
            }
            return List.of(label("box_filling", Mth.floor(menu.value(Field.BOX_FILL) / 10F)));
        }
        if (isOpen(Panel.SIDES)) {
            for (Face face : Face.values()) {
                if (inside(x, y, faceX(face), faceY(face), 18, 18)) {
                    Mode mode = menu.mode(face);
                    return List.of(
                            label("face_title", face.label(), PressControls.directionLabel(face.direction(menu.facing()))),
                            label("legend." + mode.name().toLowerCase(java.util.Locale.ROOT))
                                    .withStyle(modeStyle(mode)),
                            label("mode_desc." + mode.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GRAY),
                            label("face_hint").withStyle(ChatFormatting.DARK_GRAY));
                }
            }
            int toggleY = tabY(Panel.SIDES) + TOGGLE_Y;
            if (inside(x, y, imageWidth + 6, toggleY - 1, TAB_WIDTH - 10, 11)) {
                return List.of(transferState(false), label("pull_hint").withStyle(ChatFormatting.GRAY));
            }
            if (inside(x, y, imageWidth + 6, toggleY + 12, TAB_WIDTH - 10, 11)) {
                List<Component> lines = new ArrayList<>();
                lines.add(transferState(true));
                lines.add(label("push_hint").withStyle(ChatFormatting.GRAY));
                if (menu.missingReceiver()) {
                    lines.add(receiverWarning());
                }
                return lines;
            }
        }
        if (isOpen(Panel.UPGRADES) && (hoveredSlot == null || !hoveredSlot.hasItem())) {
            // An empty upgrade slot describes the upgrade it takes, the same text as the item's own tooltip.
            for (int slot = SPEED; slot < UPGRADE_END; slot++) {
                Slot target = menu.getSlot(slot);
                if (inside(x, y, target.x - 1, target.y - 1, 18, 18)
                        && UPGRADE_ITEMS.get(slot - SPEED).get() instanceof UpgradeItem upgrade) {
                    List<Component> lines = new ArrayList<>();
                    lines.add(upgrade.getDescription());
                    upgrade.effectLines().forEach(line -> lines.add(line.copy().withStyle(ChatFormatting.GRAY)));
                    lines.add(label("installed", target.getItem().getCount(), upgrade.limit()).withStyle(ChatFormatting.DARK_GRAY));
                    return lines;
                }
            }
        }
        if (isOpen(Panel.STOCK)) {
            int rowY = tabY(Panel.STOCK) + STOCK_ROW_Y;
            boolean minus = inside(x, y, stockMinusX(), rowY, STOCK_BUTTON_W, STOCK_BUTTON_H);
            if (minus || inside(x, y, stockPlusX(), rowY, STOCK_BUTTON_W, STOCK_BUTTON_H)) {
                String key = minus ? "stock_less" : "stock_more";
                return List.of(label(key, number(STOCK_STEP)),
                        label(key + "_shift", number(STOCK_STEP * 10)).withStyle(ChatFormatting.GRAY));
            }
            if (inside(x, y, imageWidth, tabY(Panel.STOCK) + 20, TAB_WIDTH, 14)) {
                return List.of(label("stock_keep"), label("stock_desc").withStyle(ChatFormatting.GRAY),
                        label("stock_desc2").withStyle(ChatFormatting.GRAY));
            }
        }
        if (isOpen(Panel.REDSTONE)) {
            for (Redstone mode : Redstone.values()) {
                if (inside(x, y, redstoneX(mode), tabY(Panel.REDSTONE) + REDSTONE_Y, REDSTONE_SIZE, REDSTONE_SIZE)) {
                    return List.of(mode.label(), label("redstone_desc." + mode.name().toLowerCase(java.util.Locale.ROOT))
                            .withStyle(ChatFormatting.GRAY));
                }
            }
        }
        return List.of();
    }

    private static ChatFormatting modeStyle(Mode mode) {
        return switch (mode) {
            case IN -> ChatFormatting.BLUE;
            case OUT -> ChatFormatting.GOLD;
            case BOTH -> ChatFormatting.GREEN;
            case OFF -> ChatFormatting.GRAY;
        };
    }

    private List<Component> recipeDetails() {
        if (recipe == null) {
            return List.of(statusText());
        }
        List<Component> lines = new ArrayList<>();
        lines.add(recipe.getOutput().getHoverName());
        ResourceLocation id = BlueprintItem.ammoId(menu.template());
        if (id != null) {
            lines.add(Component.literal(id.toString()).withStyle(ChatFormatting.DARK_GRAY));
        }
        for (GunSmithTableIngredient ingredient : recipe.getInputs()) {
            lines.add(label("recipe_ingredient", ingredientName(ingredient), number(ingredient.getCount()))
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(label("yield_line", number(recipe.getOutput().getCount())).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    // ---------------------------------------------------------------- state text

    private boolean canImprint() {
        return menu.value(Field.CAN_IMPRINT) != 0;
    }

    private Component statusText() {
        int index = menu.value(Field.MISSING_INGREDIENT);
        Status status = menu.status();
        if (status == Status.MISSING_INPUTS && recipe != null && index >= 0 && index < recipe.getInputs().size()) {
            return label("missing", ingredientName(recipe.getInputs().get(index)), number(menu.value(Field.MISSING_COUNT)));
        }
        if (status == Status.OUTPUT_FULL && recipe != null) {
            return label("full", number(recipe.getOutput().getCount()));
        }
        if (status == Status.WORKING) {
            return label("working_percent", Mth.floor(100 * fraction(Field.PROGRESS, Field.TICKS)));
        }
        if (status == Status.BLUEPRINT && canImprint()) {
            return label("ready_to_imprint");
        }
        if (status == Status.STOCK_FULL) {
            return label("stock_reached", number(menu.value(Field.STOCK_COUNT)), number(menu.value(Field.STOCK_LIMIT)));
        }
        ResourceLocation ammo = BlueprintItem.ammoId(menu.template());
        return status == Status.UNKNOWN_AMMO && ammo != null ? label("unknown_id", ammo.toString()) : status.label();
    }

    private int statusColor() {
        Status status = menu.status();
        if (status == Status.WORKING) {
            return GOOD;
        }
        return status.isStalled() || status == Status.NO_POWER ? WARNING : MUTED;
    }

    private Component receiverWarning() {
        Face only = null;
        for (Face face : Face.values()) {
            if (menu.mode(face).extracts()) {
                if (only != null) {
                    return label("no_receiver").withStyle(ChatFormatting.GOLD);
                }
                only = face;
            }
        }
        return (only == null ? label("no_receiver") : label("no_receiver_face", only.label())).withStyle(ChatFormatting.GOLD);
    }

    private Component transferState(boolean push) {
        Component name = label(push ? "auto_output" : "auto_input");
        boolean on = push ? menu.autoPush() : menu.autoPull();
        return label("toggle", name, label(on ? "on" : "off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY));
    }

    // ---------------------------------------------------------------- helpers

    private float fraction(Field current, Field max) {
        return Mth.clamp((float) menu.value(current) / Math.max(1, menu.value(max)), 0, 1);
    }

    private static ItemStack displayStack(GunSmithTableIngredient ingredient) {
        ItemStack[] stacks = ingredient.getIngredient().getItems();
        return stacks.length == 0 ? ItemStack.EMPTY : stacks[0];
    }

    private static Component ingredientName(GunSmithTableIngredient ingredient) {
        ItemStack first = displayStack(ingredient);
        return first.isEmpty() ? label("ingredient") : first.getHoverName();
    }

    private Component clip(Component text, int width) {
        String content = text.getString();
        return font.width(content) <= width ? text
                : Component.literal(font.plainSubstrByWidth(content, width - font.width("…")) + "…").withStyle(text.getStyle());
    }

    /** Draws wrapped text and returns the y just below it. */
    private int wrapped(GuiGraphics graphics, Component text, int x, int y, int width, int color) {
        for (FormattedCharSequence line : font.split(text, width)) {
            graphics.drawString(font, line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    private static void sprite(GuiGraphics graphics, int x, int y, int u, int v, int w, int h) {
        graphics.blit(SHEET, x, y, u, v, w, h, SHEET_SIZE, SHEET_SIZE);
    }

    private static int mix(int a, int b, float t) {
        int r = Mth.lerpInt(t, (a >> 16) & 255, (b >> 16) & 255);
        int g = Mth.lerpInt(t, (a >> 8) & 255, (b >> 8) & 255);
        int bl = Mth.lerpInt(t, a & 255, b & 255);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    private static String number(double amount) {
        NumberFormat format = NumberFormat.getNumberInstance();
        format.setMaximumFractionDigits(1);
        return format.format(amount);
    }

    private static boolean inside(int x, int y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private static MutableComponent label(String key, Object... arguments) {
        return Component.translatable("gui.tacz_assembler." + key, arguments);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(TaczAssemblerMod.ID, "textures/gui/" + name + ".png");
    }
}
