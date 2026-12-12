package dev.xyat.kineticcore.internal.client.selector;

import dev.xyat.kineticcore.internal.client.gui.render.VanillaGuiDraw;

import dev.xyat.kineticcore.api.client.search.KineticSuggestion;

import dev.xyat.kineticcore.internal.client.gui.text.KineticText;
import dev.xyat.kineticcore.internal.client.gui.screen.KineticScreen;
import dev.xyat.kineticcore.api.client.search.KineticItemSearch;
import dev.xyat.kineticcore.api.client.gui.selector.KineticSelectors.ItemSelectorOptions;
import dev.xyat.kineticcore.api.client.gui.selector.KineticSelectors.ItemSelectorPreset;
import dev.xyat.kineticcore.api.client.gui.selector.KineticSelectors.ItemSource;
import dev.xyat.kineticcore.internal.client.gui.theme.GuiTheme;
import dev.xyat.kineticcore.api.client.gui.widget.list.ItemGridDensity;
import dev.xyat.kineticcore.internal.client.gui.widget.list.ItemGridLayout;
import dev.xyat.kineticcore.internal.client.gui.widget.input.KineticAutoComplete;
import dev.xyat.kineticcore.api.runtime.KineticClientRuntime;
import dev.xyat.kineticcore.internal.client.gui.widget.scroll.KineticScroll.GridScrollController;

import net.minecraft.client.gui.GuiGraphics;
import dev.xyat.kineticcore.internal.client.gui.widget.button.KineticButtons.StateButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

public class ItemSelectorScreen extends KineticScreen {
    private static final int COUNT_TEXT_WIDTH = 90;

    public enum SelectionType {
        ITEM,
        TAG,
        MOD
    }

    public record Selection(SelectionType type, ItemStack stack, String value) {
        public static Selection item(ItemStack stack) {
            return new Selection(SelectionType.ITEM, stack == null ? ItemStack.EMPTY : stack.copy(), "");
        }

        public static Selection tag(String value) {
            return new Selection(SelectionType.TAG, ItemStack.EMPTY, value == null ? "" : value);
        }

        public static Selection mod(String value) {
            return new Selection(SelectionType.MOD, ItemStack.EMPTY, value == null ? "" : value);
        }

        public boolean isItem() {
            return type == SelectionType.ITEM && stack != null && !stack.isEmpty();
        }

        public boolean isTag() {
            return type == SelectionType.TAG && value != null && !value.isBlank();
        }

        public boolean isMod() {
            return type == SelectionType.MOD && value != null && !value.isBlank();
        }
    }

    private record DisplayCacheKey(int mode, String query, int filterType, String filterValue, String categoryKey) {
    }

    private enum CategoryType {
        MODE,
        VANILLA,
        MOD,
        HEADER
    }

    private record CategoryEntry(CategoryType type, int mode, String key, Component label) {
        boolean selectable() {
            return type != CategoryType.HEADER;
        }
    }

    private record VisibleSlot(int displayIndex, ItemStack stack, int x, int y) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + SLOT_SIZE
                    && mouseY >= y && mouseY < y + SLOT_SIZE;
        }
    }

    private final Consumer<Selection> onSelect;
    private final ItemSelectorOptions options;
    private final List<KineticItemSearch.CachedItem> additionalItems = new ArrayList<>();
    private final List<KineticItemSearch.CachedItem> invItems = new ArrayList<>();
    private List<KineticItemSearch.CachedItem> displayList = new ArrayList<>();

    private static String rememberedSearch = "";
    private static int rememberedMode = 0;
    private static String rememberedFilterValue = null;
    private static int rememberedFilterType = 0;
    private static String rememberedCategoryKey = null;

    private String searchText = rememberedSearch;
    private KineticAutoComplete.AutoCompleteBox searchBox;
    private int mode = rememberedMode;
    private final GridScrollController mainScroll =
            new GridScrollController();

    private static final ItemGridDensity GRID_DENSITY = ItemGridDensity.COMPACT;
    private static final int SLOT_SIZE = GRID_DENSITY.slotSize();
    private static final int CELL_SIZE = GRID_DENSITY.cellPitch();
    // Exactly twenty columns plus the two-pixel viewport inset, so the last column keeps the same gap to the scrollbar
    // as the first column keeps to the category list.
    private static final int GRID_VIEWPORT_WIDTH = 482;
    // Exactly thirteen complete rows, including the two-pixel viewport inset. No partial stationary row.
    private static final int GRID_VIEWPORT_HEIGHT = 314;
    // Category origins remain where they were, independently of the item grid density.
    private static final int CATEGORY_CELL_SIZE = 19;
    private static final int CATEGORY_BUTTON_HEIGHT = 17;
    private static final int CATEGORY_ROWS_VISIBLE = 17;
    private static final int CATEGORY_VIEWPORT_HEIGHT = CATEGORY_ROWS_VISIBLE * CATEGORY_CELL_SIZE;
    private static final int CATEGORY_WIDTH = 116;
    private static final int CATEGORY_BUTTON_SHIFT_X = -4;
    private static final int CATEGORY_BUTTON_WIDTH = 129;
    private static final int CATEGORY_SCROLL_GAP = 2;
    private static final int CATEGORY_GAP = 5;
    private static final int GRID_SHIFT_LEFT = -10;
    private static final int CATEGORY_SCROLLBAR_SHIFT_X = 1;
    private static final int CATEGORY_SCROLLBAR_WIDTH = 4;
    private static final int MAIN_SCROLL_GAP = 2;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SEARCH_CACHE_LIMIT = 64;
    private int gridX;
    private int gridY;
    private int gridCols;
    private int gridRowsVisible;
    private ItemGridLayout itemGrid;
    private int categoryX;
    private int categoryY;
    private int topInfoY;

    private List<KineticItemSearch.CachedItem> cachedAllSource = List.of();
    private List<KineticItemSearch.CachedItem> cachedInventorySource = List.of();
    private List<KineticItemSearch.CachedItem> cachedItemSearchIndexIdentity = List.of();
    private Map<String, List<KineticItemSearch.CachedItem>> cachedVanillaCategorySources = Map.of();
    private Map<String, List<KineticItemSearch.CachedItem>> cachedModSources = Map.of();
    private final Map<DisplayCacheKey, List<KineticItemSearch.CachedItem>> displayCache =
            new LinkedHashMap<>(SEARCH_CACHE_LIMIT, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<DisplayCacheKey, List<KineticItemSearch.CachedItem>> eldest) {
                    return size() > SEARCH_CACHE_LIMIT;
                }
            };
    private final List<VisibleSlot> visibleSlotCache = new ArrayList<>();
    private int displayVersion = 0;

    private final List<String> allMods = new ArrayList<>();
    private final List<String> allTags = new ArrayList<>();
    private final List<CategoryEntry> categoryEntries = new ArrayList<>();
    private final List<StateButton> categoryButtons = new ArrayList<>();
    private final GridScrollController categoryScroll = new GridScrollController()
            .bindSelection(this::activeCategoryIndex);
    private String categoryKey = rememberedCategoryKey;

    private String activeFilterValue = rememberedFilterValue;
    private int activeFilterType = rememberedFilterType;
    private StateButton applyFilterBtn = null;
    private int btnAreaStartX;

    public ItemSelectorScreen(Screen parent, Consumer<Selection> onSelect) {
        this(parent, onSelect, ItemSelectorOptions.defaults());
    }

    /** Applies one request's selector options without sharing mutable initial state with other pending opens. */
    public ItemSelectorScreen(Screen parent, Consumer<Selection> onSelect, ItemSelectorOptions options) {
        this(KineticText.translatable("gui.kineticcore.items.item_selector.title"), parent, onSelect, options);
    }

    protected ItemSelectorScreen(Component title, Screen parent, Consumer<Selection> onSelect, ItemSelectorOptions options) {
        super(title);
        setParentScreen(parent);
        this.onSelect = onSelect;
        this.options = options == null ? ItemSelectorOptions.defaults() : options;
        ItemSelectorPreset preset = this.options.preset();
        if (preset != null) {
            mode = preset.source() == ItemSource.INVENTORY ? 1 : 0;
            activeFilterType = switch (preset.filter()) {
                case NONE -> 0;
                case MOD -> 1;
                case TAG -> 2;
            };
            activeFilterValue = activeFilterType == 0 || preset.filterValue().isBlank()
                    ? null : preset.filterValue();
            categoryKey = mode == 0 && !preset.categoryKey().isBlank() ? preset.categoryKey() : null;
            searchText = preset.search();
            rememberedMode = mode;
            rememberedFilterType = activeFilterType;
            rememberedFilterValue = activeFilterValue;
            rememberedCategoryKey = categoryKey;
            rememberedSearch = searchText;
        }
        loadAdditionalStacks();
        loadPlayerStacks();
        loadFilters();
        rebuildCategoryEntries();
        // Reveal a requested category once. Later UI rebuilds must preserve manual scrolling.
        if (preset != null && categoryKey != null) {
            int selected = activeCategoryIndex();
            if (selected >= 0) categoryScroll.setOffset(selected - CATEGORY_ROWS_VISIBLE / 2);
        }
        if (mode != 0 && mode != 1) {
            mode = 0;
        }
        if (mode != 0) {
            categoryKey = null;
        }
    }


    private void loadAdditionalStacks() {
        for (ItemStack stack : options.additionalItems()) {
            if (stack != null && !stack.isEmpty() && options.accepts(stack)) {
                additionalItems.add(KineticItemSearch.snapshot(stack));
            }
        }
    }

    private void loadPlayerStacks() {
        Player player = KineticClientRuntime.localPlayer();
        if (player == null) return;

        player.getInventory().items.forEach(this::addInventoryStack);
        //? if >=26.1 {
        /*for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            if (slot.getType() == net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR) addInventoryStack(player.getItemBySlot(slot));
        }
        *///?} else {
        player.getArmorSlots().forEach(this::addInventoryStack);
        //?}
        addInventoryStack(player.getOffhandItem());

        ItemSelectorInventorySources.collect(player, this::addInventoryStack);
    }

    private void addInventoryStack(ItemStack stack) {
        if (stack != null && !stack.isEmpty() && options.accepts(stack)) {
            invItems.add(KineticItemSearch.snapshot(stack));
        }
    }

    private void loadFilters() {
        Set<String> modSet = new TreeSet<>();
        Set<String> tagSet = new TreeSet<>();
        List<KineticItemSearch.CachedItem> allowed = new ArrayList<>(buildSelectableSource(KineticItemSearch.items()));
        allowed.addAll(buildSelectableSource(additionalItems));
        for (KineticItemSearch.CachedItem item : allowed) {
            if (item == null) continue;
            String namespace = item.namespace();
            if (namespace != null && !namespace.isBlank()) {
                modSet.add(namespace);
            }
            tagSet.addAll(item.tagIds());
        }
        allMods.addAll(modSet);
        allTags.addAll(tagSet);
    }

    private void rebuildCategoryEntries() {
        categoryEntries.clear();
        categoryEntries.add(new CategoryEntry(CategoryType.MODE, 0, null, KineticText.translatable("gui.kineticcore.items.mode.all")));
        categoryEntries.add(new CategoryEntry(CategoryType.MODE, 1, null, KineticText.translatable("gui.kineticcore.items.mode.inv")));
        categoryEntries.add(new CategoryEntry(CategoryType.VANILLA, 0, "blocks", KineticText.translatable("gui.kineticcore.items.category.blocks")));
        categoryEntries.add(new CategoryEntry(CategoryType.VANILLA, 0, "redstone", KineticText.translatable("gui.kineticcore.items.category.redstone")));
        categoryEntries.add(new CategoryEntry(CategoryType.VANILLA, 0, "tools", KineticText.translatable("gui.kineticcore.items.category.tools")));
        categoryEntries.add(new CategoryEntry(CategoryType.VANILLA, 0, "combat", KineticText.translatable("gui.kineticcore.items.category.combat")));
        categoryEntries.add(new CategoryEntry(CategoryType.VANILLA, 0, "food", KineticText.translatable("gui.kineticcore.items.category.food")));
        categoryEntries.add(new CategoryEntry(CategoryType.VANILLA, 0, "ingredients", KineticText.translatable("gui.kineticcore.items.category.ingredients")));
        categoryEntries.add(new CategoryEntry(CategoryType.VANILLA, 0, "spawn_eggs", KineticText.translatable("gui.kineticcore.items.category.spawn_eggs")));
        categoryEntries.add(new CategoryEntry(CategoryType.HEADER, 0, null, KineticText.translatable("gui.kineticcore.items.category.mods")));
        for (String modId : allMods) {
            categoryEntries.add(new CategoryEntry(CategoryType.MOD, 0, modId, Component.literal("@" + modId)));
        }
        categoryScroll.update(categoryEntries.size(), CATEGORY_ROWS_VISIBLE);
    }

    @Override
    protected void buildUi() {
        resetScrollableWidgets();
        if (!KineticItemSearch.ready()) {
            KineticItemSearch.prepare(() -> KineticClientRuntime.execute(() -> {
                if (KineticClientRuntime.currentScreen() == this) {
                    rebuildUi();
                }
            }));
            return;
        }

        // Standard header: divider at y 24, content from y 28.
        gridY = 28;
        categoryY = gridY;

        int contentW = gridContentWidth();
        // Centre the visible span: from the category buttons' left edge to the item scrollbar's right edge.
        int leadIn = -CATEGORY_BUTTON_SHIFT_X;
        int totalWidth = leadIn
                + CATEGORY_WIDTH
                + CATEGORY_SCROLLBAR_WIDTH
                + CATEGORY_GAP
                - GRID_SHIFT_LEFT
                + contentW
                + MAIN_SCROLL_GAP
                + SCROLLBAR_WIDTH;

        categoryX = Math.max(4, (canvasWidth() - totalWidth) / 2) + leadIn;
        gridX = categoryX + CATEGORY_WIDTH + CATEGORY_SCROLLBAR_WIDTH + CATEGORY_GAP - GRID_SHIFT_LEFT;
        itemGrid = new ItemGridLayout(gridX, gridY, GRID_VIEWPORT_WIDTH, GRID_VIEWPORT_HEIGHT, GRID_DENSITY);
        gridCols = itemGrid.columns();
        gridRowsVisible = itemGrid.visibleRows();

        int gap = 4;
        int topY = 4;
        int backBtnW = 40;
        int applyBtnW = 40;
        int rightEdge = gridX + contentW + SCROLLBAR_WIDTH + 4;

        int backBtnX = 4;
        int applyBtnX = rightEdge - applyBtnW - 2 - extraToolbarWidth();
        btnAreaStartX = applyBtnX;
        topInfoY = topY + 6;

        addButton(
                backBtnX, topY, backBtnW,
                KineticText.translatable("gui.kineticcore.config.back"),
                null,
                this::navigateBack
        );

        applyFilterBtn = addButton(
                applyBtnX, topY, applyBtnW,
                KineticText.translatable("gui.kineticcore.items.filter.apply"),
                null,
                this::applyFilterAsResult
        );
        applyFilterBtn.setVisible(false);
        applyFilterBtn.setEnabled(false);

        int searchX = backBtnX + backBtnW + gap;
        int maxSearchWidth = Math.max(100, applyBtnX - gap - searchX);
        int searchWidth = Math.min(260, maxSearchWidth);

        searchBox = addAutoCompleteField(
                searchX, topY, searchWidth, Component.empty(),
                KineticText.translatable("gui.kineticcore.items.search.hint"),
                this::autoCompleteSuggestions,
                null
        );

        searchBox.setMaxLength(1024);
        searchBox.setMaxVisibleSuggestions(10);
        searchBox.setResponder(this::onSearchInput);
        searchBox.setSelectionResponder(this::applySelectedSuggestion);
        searchBox.setValue(searchText);

        buildExtraToolbar(rightEdge - 2, topY);
        categoryScroll.update(categoryEntries.size(), CATEGORY_ROWS_VISIBLE);
        createCategoryButtons();
        refreshDisplay();
    }



    private void onSearchInput(String text) {
        searchText = text == null ? "" : text;
        rememberedSearch = searchText;
        refreshDisplay();
    }

    private List<KineticSuggestion> autoCompleteSuggestions() {
        String current = searchBox == null ? searchText : searchBox.getValue();
        String trimmed = current == null ? "" : current.trim();
        if (trimmed.startsWith("@")) {
            return java.util.stream.Stream.concat(allMods.stream().map(mod -> "@" + mod), additionalRuleCandidates().stream().filter(rule -> rule.startsWith("@")))
                    .distinct().filter(this::acceptsRule)
                    .map(rule -> new KineticSuggestion(rule, Component.empty()))
                    .toList();
        }
        if (trimmed.startsWith("#")) {
            return java.util.stream.Stream.concat(allTags.stream().map(tag -> "#" + tag), additionalRuleCandidates().stream().filter(rule -> rule.startsWith("#")))
                    .distinct().filter(this::acceptsRule)
                    .map(rule -> new KineticSuggestion(rule, Component.empty()))
                    .toList();
        }
        return List.of();
    }

    private void applySelectedSuggestion(String value) {
        if (value == null || value.length() < 2) {
            return;
        }
        if (value.startsWith("@")) {
            activeFilterType = 1;
            activeFilterValue = value.substring(1);
        } else if (value.startsWith("#")) {
            activeFilterType = 2;
            activeFilterValue = value.substring(1);
        } else {
            return;
        }
        rememberedFilterType = activeFilterType;
        rememberedFilterValue = activeFilterValue;
        refreshDisplay();
    }

    private void refreshDisplay() {
        ensureSourceCache();

        String text = searchBox != null ? searchBox.getValue() : "";
        String query = text.toLowerCase(Locale.ROOT).trim();
        mainScroll.reset();

        DisplayCacheKey cacheKey = new DisplayCacheKey(
                mode,
                query,
                activeFilterType,
                activeFilterValue == null ? "" : activeFilterValue,
                categoryKey == null ? "" : categoryKey
        );
        List<KineticItemSearch.CachedItem> cached = displayCache.get(cacheKey);
        if (cached != null) {
            displayList = cached;
        } else {
            List<KineticItemSearch.CachedItem> source = sourceForMode();
            if (activeFilterType == 0 && query.isEmpty()) {
                displayList = source;
            } else {
                List<KineticItemSearch.CachedItem> scanSource = findCachedSearchBase(cacheKey, source);
                List<KineticItemSearch.CachedItem> filtered = new ArrayList<>();

                String extraQuery = query;
                if (activeFilterType != 0 && (extraQuery.startsWith("@") || extraQuery.startsWith("#"))) {
                    extraQuery = "";
                }

                for (KineticItemSearch.CachedItem item : scanSource) {
                    if (failsActiveFilter(item)) {
                        continue;
                    }
                    if (failsSearch(item, query, extraQuery)) {
                        continue;
                    }
                    filtered.add(item);
                }

                displayList = List.copyOf(filtered);
            }
            displayCache.put(cacheKey, displayList);
        }

        updateMainScroll();
        markDisplayChanged();
        updateApplyButton();
    }

    private void ensureSourceCache() {
        List<KineticItemSearch.CachedItem> currentItems = KineticItemSearch.items();
        if (currentItems == cachedItemSearchIndexIdentity) {
            return;
        }

        cachedItemSearchIndexIdentity = currentItems;
        List<KineticItemSearch.CachedItem> allItems = new ArrayList<>(buildSelectableSource(currentItems));
        allItems.addAll(buildSelectableSource(additionalItems));
        cachedAllSource = List.copyOf(allItems);
        cachedInventorySource = buildSelectableSource(invItems);

        Map<String, List<KineticItemSearch.CachedItem>> groupedMods = new LinkedHashMap<>();
        Map<String, List<KineticItemSearch.CachedItem>> groupedVanilla = new LinkedHashMap<>();
        groupedVanilla.put("blocks", new ArrayList<>());
        groupedVanilla.put("redstone", new ArrayList<>());
        groupedVanilla.put("tools", new ArrayList<>());
        groupedVanilla.put("combat", new ArrayList<>());
        groupedVanilla.put("food", new ArrayList<>());
        groupedVanilla.put("ingredients", new ArrayList<>());
        groupedVanilla.put("spawn_eggs", new ArrayList<>());

        for (KineticItemSearch.CachedItem item : cachedAllSource) {
            String namespace = getNamespace(item);
            if (!namespace.isEmpty()) {
                groupedMods.computeIfAbsent(namespace, key -> new ArrayList<>()).add(item);
            }
            for (String category : groupedVanilla.keySet()) {
                if (belongsToVanillaCategory(item, category)) {
                    groupedVanilla.get(category).add(item);
                }
            }
        }

        cachedModSources = freezeGroupedSources(groupedMods);
        cachedVanillaCategorySources = freezeGroupedSources(groupedVanilla);
        displayCache.clear();
    }

    private List<KineticItemSearch.CachedItem> buildSelectableSource(List<KineticItemSearch.CachedItem> source) {
        List<KineticItemSearch.CachedItem> result = new ArrayList<>();
        for (KineticItemSearch.CachedItem item : source) {
            if (isSelectable(item)) {
                result.add(item);
            }
        }
        return List.copyOf(result);
    }

    private boolean isSelectable(KineticItemSearch.CachedItem item) {
        if (item == null) return false;
        ItemStack stack = item.stack();
        return !stack.isEmpty() && options.accepts(stack);
    }

    private Map<String, List<KineticItemSearch.CachedItem>> freezeGroupedSources(Map<String, List<KineticItemSearch.CachedItem>> grouped) {
        Map<String, List<KineticItemSearch.CachedItem>> immutable = new LinkedHashMap<>();
        for (Map.Entry<String, List<KineticItemSearch.CachedItem>> entry : grouped.entrySet()) {
            immutable.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return Map.copyOf(immutable);
    }

    private boolean belongsToVanillaCategory(KineticItemSearch.CachedItem cachedItem, String category) {
        ItemStack stack = cachedItem.stack();
        Item item = stack.getItem();
        String path = registryPath(cachedItem);

        return switch (category) {
            case "blocks" -> item instanceof BlockItem;
            case "redstone" -> isRedstoneItem(item, path);
            case "tools" -> isToolItem(item, path);
            case "combat" -> isCombatItem(item, path);
            //? if >=1.20.5 {
            /*case "food" -> stack.has(net.minecraft.core.component.DataComponents.FOOD) || item instanceof PotionItem;
            *///?} else {
            case "food" -> stack.isEdible() || item instanceof PotionItem;
            //?}
            case "ingredients" -> isIngredientItem(cachedItem, path);
            case "spawn_eggs" -> item instanceof SpawnEggItem;
            default -> false;
        };
    }

    private boolean isRedstoneItem(Item item, String path) {
        if (!(item instanceof BlockItem)) {
            return path.equals("redstone") || path.equals("repeater") || path.equals("comparator");
        }
        return containsAny(path,
                "redstone", "repeater", "comparator", "piston", "observer", "lever", "button",
                "pressure_plate", "tripwire", "dispenser", "dropper", "hopper", "target",
                "daylight_detector", "note_block", "jukebox", "tnt", "rail", "sculk_sensor",
                "lightning_rod");
    }

    private boolean isToolItem(Item item, String path) {
        //? if >=26.1 {
        /*var holder = item.builtInRegistryHolder();
        boolean digger = holder.is(net.minecraft.tags.ItemTags.PICKAXES) || holder.is(net.minecraft.tags.ItemTags.AXES)
                || holder.is(net.minecraft.tags.ItemTags.SHOVELS) || holder.is(net.minecraft.tags.ItemTags.HOES);
        *///?} else {
        boolean digger = item instanceof DiggerItem;
        //?}
        return digger
                || item instanceof ShearsItem
                || item instanceof FishingRodItem
                || item instanceof FlintAndSteelItem
                || item instanceof BrushItem
                || item instanceof BucketItem
                || item instanceof CompassItem
                || containsAny(path, "clock", "spyglass", "lead", "name_tag", "saddle");
    }

    private boolean isCombatItem(Item item, String path) {
        //? if >=26.1 {
        /*var holder = item.builtInRegistryHolder();
        boolean sword = holder.is(net.minecraft.tags.ItemTags.SWORDS);
        boolean armor = holder.is(net.minecraft.tags.ItemTags.HEAD_ARMOR) || holder.is(net.minecraft.tags.ItemTags.CHEST_ARMOR)
                || holder.is(net.minecraft.tags.ItemTags.LEG_ARMOR) || holder.is(net.minecraft.tags.ItemTags.FOOT_ARMOR);
        *///?} else {
        boolean sword = item instanceof SwordItem;
        boolean armor = item instanceof ArmorItem;
        //?}
        return sword
                || armor
                || item instanceof BowItem
                || item instanceof CrossbowItem
                || item instanceof TridentItem
                || item instanceof ShieldItem
                || item instanceof ArrowItem
                || containsAny(path, "totem_of_undying");
    }

    private boolean isIngredientItem(KineticItemSearch.CachedItem item, String path) {
        if (containsAny(path,
                "ingot", "nugget", "diamond", "emerald", "lapis", "quartz", "amethyst", "coal",
                "charcoal", "scrap", "shard", "crystal", "dust", "powder", "rod", "stick",
                "string", "feather", "leather", "paper", "book", "brick", "flint", "bone",
                "gunpowder", "slime_ball", "magma_cream", "ghast_tear", "ender_pearl", "ender_eye",
                "membrane", "shell", "heart_of_the_sea", "echo_shard", "raw_")) {
            return true;
        }
        String searchData = String.join(" ", item.tagIds());
        return containsAny(searchData,
                "#forge:ingots/", "#forge:nuggets/", "#forge:gems/", "#forge:dusts/",
                "#forge:raw_materials/", "#forge:rods/", "#forge:plates/", "#forge:shards/",
                "#forge:crystals/");
    }

    private boolean containsAny(String value, String... tokens) {
        for (String token : tokens) {
            if (value.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private String registryPath(KineticItemSearch.CachedItem item) {
        if (item == null || item.id() == null) {
            return "";
        }
        int colon = item.id().indexOf(':');
        String path = colon >= 0 && colon + 1 < item.id().length()
                ? item.id().substring(colon + 1)
                : item.id();
        return path.toLowerCase(Locale.ROOT);
    }

    private List<KineticItemSearch.CachedItem> sourceForMode() {
        if (mode == 1) {
            return cachedInventorySource;
        }
        if (categoryKey == null || categoryKey.isBlank()) {
            return cachedAllSource;
        }
        if (categoryKey.startsWith("vanilla:")) {
            return cachedVanillaCategorySources.getOrDefault(categoryKey.substring("vanilla:".length()), List.of());
        }
        if (categoryKey.startsWith("mod:")) {
            return cachedModSources.getOrDefault(categoryKey.substring("mod:".length()), List.of());
        }
        return cachedAllSource;
    }

    private List<KineticItemSearch.CachedItem> rawSourceForMode() {
        return sourceForMode();
    }

    private String getNamespace(KineticItemSearch.CachedItem item) {
        return item == null ? "" : item.namespace().toLowerCase(Locale.ROOT);
    }

    private boolean failsActiveFilter(KineticItemSearch.CachedItem item) {
        if (activeFilterType == 1 && activeFilterValue != null) {
            return !matchesRuleFilter(item, "@" + activeFilterValue);
        }
        if (activeFilterType == 2 && activeFilterValue != null) {
            return !matchesRuleFilter(item, "#" + activeFilterValue);
        }
        return false;
    }

    protected List<String> additionalRuleCandidates() { return List.of(); }

    protected boolean matchesRuleFilter(KineticItemSearch.CachedItem item, String rule) {
        return rule.startsWith("@") ? item.namespace().equals(rule.substring(1)) : item.tagIds().contains(rule.substring(1));
    }

    protected boolean matchesRuleQuery(KineticItemSearch.CachedItem item, String query) {
        return query.startsWith("@") ? item.namespace().contains(query.substring(1))
                : item.tagIds().stream().anyMatch(tag -> tag.contains(query.substring(1)));
    }

    private boolean failsSearch(KineticItemSearch.CachedItem item, String query, String extraQuery) {
        if (activeFilterType != 0) {
            return !extraQuery.isEmpty() && !item.matches(extraQuery);
        }
        if (query.startsWith("@") && query.length() > 1) {
            return !matchesRuleQuery(item, query);
        }
        if (query.startsWith("#") && query.length() > 1) {
            return !matchesRuleQuery(item, query);
        }
        return !query.isEmpty() && !item.matches(query);
    }

    private List<KineticItemSearch.CachedItem> findCachedSearchBase(
            DisplayCacheKey requested,
            List<KineticItemSearch.CachedItem> fallback
    ) {
        List<KineticItemSearch.CachedItem> best = fallback;
        int bestLength = -1;

        for (Map.Entry<DisplayCacheKey, List<KineticItemSearch.CachedItem>> entry : displayCache.entrySet()) {
            DisplayCacheKey candidate = entry.getKey();
            if (candidate.mode() != requested.mode()
                    || candidate.filterType() != requested.filterType()
                    || !candidate.filterValue().equals(requested.filterValue())
                    || !candidate.categoryKey().equals(requested.categoryKey())
                    || candidate.query().length() >= requested.query().length()
                    || !requested.query().startsWith(candidate.query())) {
                continue;
            }

            if (candidate.query().length() > bestLength) {
                bestLength = candidate.query().length();
                best = entry.getValue();
            }
        }

        return best;
    }

    private void updateApplyButton() {
        if (applyFilterBtn == null) return;
        boolean canApply = !options.itemResultsOnly()
                && activeFilterType != 0 && activeFilterValue != null && !activeFilterValue.isBlank()
                && acceptsRule((activeFilterType == 1 ? "@" : "#") + activeFilterValue);
        applyFilterBtn.setVisible(canApply);
        applyFilterBtn.setEnabled(canApply);
    }

    protected boolean acceptsRule(String rule) { return true; }



    private void clearActiveFilter() {
        activeFilterType = 0;
        activeFilterValue = null;
        rememberedFilterType = 0;
        rememberedFilterValue = null;
        searchText = "";
        rememberedSearch = "";
        searchBox.setValue("");
        refreshDisplay();
    }

    protected int extraToolbarWidth() { return 0; }

    protected void buildExtraToolbar(int right, int top) { }

    protected boolean selected(ItemStack stack) { return false; }

    protected void choose(Selection selection, int mouseButton) {
        if (mouseButton != 0) return;
        if (onSelect != null) onSelect.accept(selection);
        navigateBack();
    }

    private void applyFilterAsResult() {
        if (activeFilterType == 2 && activeFilterValue != null) choose(Selection.tag(activeFilterValue), 0);
        else if (activeFilterType == 1 && activeFilterValue != null) choose(Selection.mod(activeFilterValue), 0);
    }

    @Override
    protected void renderCanvasBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (KineticItemSearch.ready()) {
            syncCategoryButtons();
        }
        dev.xyat.kineticcore.internal.client.gui.LayoutFrameRecorder.backdrop(graphics, 0, 0, this.canvasWidth(), this.canvasHeight());
        dev.xyat.kineticcore.internal.client.gui.theme.GuiTheme.panel(graphics, 0, 0, this.canvasWidth(), this.canvasHeight());
        dev.xyat.kineticcore.internal.client.gui.theme.GuiTheme.separator(graphics, 4, this.gridY - 4, this.canvasWidth() - 8);

    }

    @Override
    protected void renderCanvasForeground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!KineticItemSearch.ready()) return;
        renderTopInfo(graphics, mouseX, mouseY);
        renderCategories(graphics, mouseX, mouseY);
        renderItems(graphics, mouseX, mouseY);
        renderMainScrollbar(
                graphics,
                mouseX,
                mouseY
        );
    }

    private void renderTopInfo(GuiGraphics graphics, int mouseX, int mouseY) {
        if (searchBox == null) return;
        int infoX = searchBox.getX() + searchBox.getWidth() + 6;

        int infoY =
                topInfoY;

        int maxInfoX =
                btnAreaStartX - 6;
        List<KineticItemSearch.CachedItem> src = rawSourceForMode();
        Component countText = KineticText.translatable(
                "gui.kineticcore.items.count",
                Component.literal(String.format("%,d", displayList.size())),
                Component.literal(String.format("%,d", src.size()))
        );
        // The count has a fixed area in every language and scrolls inside it, so the filter label after it never moves.
        int countWidth = Math.min(COUNT_TEXT_WIDTH, Math.max(0, maxInfoX - infoX));
        dev.xyat.kineticcore.internal.client.gui.render.GuiGraphicsAdapter.wrap(graphics)
                .scrollingText(countText, infoX, infoY, countWidth, 0xFFFFFF, true);

        int nextX = infoX + COUNT_TEXT_WIDTH + 8;

        if (activeFilterType == 0 || activeFilterValue == null || nextX >= maxInfoX) return;
        String prefix = activeFilterType == 1 ? "@" : "#";
        String fullLabel = prefix + activeFilterValue;
        int filterW = Math.max(14, maxInfoX - nextX);
        int availW = Math.max(0, filterW - 14);
        Component filterComp = KineticText.translatable("gui.kineticcore.items.filter.label", Component.literal(fullLabel));
        int badgeY = searchBox.getY() + 2;

        graphics.fill(nextX, badgeY, nextX + filterW, badgeY + 16, 0xCC2A2A2A);
        GuiTheme.stateOutline(graphics, nextX, badgeY, filterW, 16, false, false, false);
        KineticText.drawScrollingLeft(graphics, this.font, filterComp, nextX + 3, badgeY + 4, availW, 0xFFFFFF, false);

        int closeX = nextX + filterW - 11;
        int closeY = badgeY + 4;
        boolean closeHovered = mouseX >= closeX - 1 && mouseX < closeX + 7 && mouseY >= closeY - 1 && mouseY < closeY + 9;
        VanillaGuiDraw.text(graphics, this.font, "✕", closeX, closeY, closeHovered ? 0xFFFFFF : 0xFF5555, false);
    }

    private void renderCategories(GuiGraphics graphics, int mouseX, int mouseY) {
        syncCategoryButtons();
        categoryScroll.render(
                graphics,
                mouseX,
                mouseY,
                categoryScrollbarX(),
                categoryY,
                CATEGORY_SCROLLBAR_WIDTH,
                CATEGORY_VIEWPORT_HEIGHT,
                20
        );
    }

    private void createCategoryButtons() {
        categoryButtons.clear();
        for (int index = 0; index < categoryEntries.size(); index++) {
            int categoryIndex = index;
            StateButton button = addCompactScrollableButton(
                    categoryButtonX(),
                    categoryY + index * CATEGORY_CELL_SIZE,
                    CATEGORY_BUTTON_WIDTH,
                    Component.empty(),
                    null,
                    () -> selectCategoryIndex(categoryIndex),
                    categoryButtonX(),
                    categoryY,
                    categoryButtonX() + CATEGORY_BUTTON_WIDTH,
                    categoryY + CATEGORY_VIEWPORT_HEIGHT,
                    () -> categoryScroll.smoothOffset() * CATEGORY_CELL_SIZE
            );
            button.setHeight(CATEGORY_BUTTON_HEIGHT);
            categoryButtons.add(button);
        }
        syncCategoryButtons();
    }

    private void syncCategoryButtons() {
        categoryScroll.update(categoryEntries.size(), CATEGORY_ROWS_VISIBLE);
        for (int index = 0; index < categoryButtons.size(); index++) {
            StateButton button = categoryButtons.get(index);
            if (index >= categoryEntries.size()) {
                button.setVisible(false);
                button.setEnabled(false);
                button.setSelected(false);
                continue;
            }

            CategoryEntry entry = categoryEntries.get(index);
            button.setVisible(true);
            button.setText(entry.label());
            button.setEnabled(entry.selectable());
            button.setSelected(entry.selectable() && isCategoryActive(entry));
            button.setInvertedFlash(categoryScroll.isSelectionFlashInverted(index));
        }
    }

    private int activeCategoryIndex() {
        for (int index = 0; index < categoryEntries.size(); index++) {
            CategoryEntry entry = categoryEntries.get(index);
            if (entry.selectable() && isCategoryActive(entry)) return index;
        }
        return -1;
    }

    private void selectCategoryIndex(int index) {
        if (index < 0 || index >= categoryEntries.size()) {
            return;
        }

        CategoryEntry entry = categoryEntries.get(index);
        if (!entry.selectable()) {
            return;
        }

        mode = entry.mode();
        categoryKey = switch (entry.type()) {
            case VANILLA -> "vanilla:" + entry.key();
            case MOD -> "mod:" + entry.key();
            default -> null;
        };
        rememberedMode = mode;
        rememberedCategoryKey = categoryKey;
        refreshDisplay();
        syncCategoryButtons();
        if (searchBox != null) searchBox.clearSuggestions();
    }

    private boolean isCategoryActive(CategoryEntry entry) {
        return switch (entry.type()) {
            case MODE -> categoryKey == null && mode == entry.mode();
            case VANILLA -> mode == 0 && ("vanilla:" + entry.key()).equals(categoryKey);
            case MOD -> mode == 0 && ("mod:" + entry.key()).equals(categoryKey);
            case HEADER -> false;
        };
    }

    private boolean handleCategoryClick(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }

        categoryScroll.update(categoryEntries.size(), CATEGORY_ROWS_VISIBLE);
        if (categoryScroll.beginDrag(
                mouseX,
                mouseY,
                categoryScrollbarX(),
                categoryY,
                CATEGORY_SCROLLBAR_WIDTH,
                CATEGORY_VIEWPORT_HEIGHT,
                20,
                0
        )) {
            return true;
        }
        if (mouseX >= categoryButtonX()
                && mouseX < categoryButtonX() + CATEGORY_BUTTON_WIDTH
                && mouseY >= categoryY
                && mouseY < categoryY + CATEGORY_VIEWPORT_HEIGHT) {
            double contentY = mouseY - categoryY + categoryScroll.smoothOffset() * CATEGORY_CELL_SIZE;
            int index = (int) Math.floor(contentY / CATEGORY_CELL_SIZE);
            int within = (int) Math.floor(contentY - index * CATEGORY_CELL_SIZE);
            if (within < CATEGORY_BUTTON_HEIGHT) {
                selectCategoryIndex(index);
                return true;
            }
        }
        return false;
    }

    private int categoryButtonX() {
        return categoryX + CATEGORY_BUTTON_SHIFT_X;
    }

    private int categoryScrollbarX() {
        return categoryButtonX() + CATEGORY_BUTTON_WIDTH + CATEGORY_SCROLL_GAP + CATEGORY_SCROLLBAR_SHIFT_X;
    }

    private int mainScrollbarX() {
        return gridX + gridContentWidth() + MAIN_SCROLL_GAP;
    }

    private void renderItems(GuiGraphics graphics, int mouseX, int mouseY) {
        ensureVisibleSlotCache();
        enableUiScissor(
                graphics,
                itemGrid.clipLeft(),
                itemGrid.clipTop(),
                itemGrid.clipRight(),
                itemGrid.clipBottom()
        );
        try {
            boolean mouseInGrid = itemGrid.insideClip(mouseX, mouseY);
            for (VisibleSlot slot : visibleSlotCache) {
                boolean hovered = mouseInGrid && slot.contains(mouseX, mouseY);
                GuiTheme.itemSlot(graphics, slot.x(), slot.y(), SLOT_SIZE, SLOT_SIZE, 2, false, hovered, false);
                if (selected(slot.stack())) GuiTheme.indicatorOutline(graphics, slot.x(), slot.y(), SLOT_SIZE, SLOT_SIZE, dev.xyat.kineticcore.api.client.gui.theme.KineticTheme.Indicator.SUCCESS);
                GuiTheme.item(graphics, this.font, slot.stack(), slot.x(), slot.y(), SLOT_SIZE, 1.0F, false);
            }
        } finally {
            disableUiScissor(graphics);
        }
    }



    private void ensureVisibleSlotCache() {
        visibleSlotCache.clear();
        int firstRow = mainScroll.smoothIndexOffset();
        int shiftY = mainScroll.visualShift(CELL_SIZE);
        int startIndex = firstRow * gridCols;
        int endIndex = itemGrid.renderEndIndex(firstRow, shiftY, displayList.size());

        for (int index = startIndex; index < endIndex; index++) {
            int x = itemGrid.slotX(index);
            int y = itemGrid.slotY(index, firstRow, shiftY);
            if (!itemGrid.rowIntersects(index, firstRow, shiftY)) continue;
            ItemStack stack = displayList.get(index).stack();
            visibleSlotCache.add(new VisibleSlot(index, stack, x, y));
        }
    }

    private void invalidateVisibleSlotCache() {
        visibleSlotCache.clear();
    }

    private void markDisplayChanged() {
        displayVersion++;
        invalidateVisibleSlotCache();
    }

    private int gridContentWidth() {
        return GRID_VIEWPORT_WIDTH;
    }

    private int gridContentHeight() {
        return GRID_VIEWPORT_HEIGHT;
    }

    private void updateMainScroll() {
        int rows = totalDisplayRows();
        mainScroll.updateContent(rows == 0 ? 0 : GRID_DENSITY.padding() * 2 + (rows - 1) * CELL_SIZE + SLOT_SIZE,
                GRID_VIEWPORT_HEIGHT, CELL_SIZE);
    }

    private int totalDisplayRows() {
        return (int) Math.ceil((double) displayList.size() / Math.max(1, gridCols));
    }

    private VisibleSlot findVisibleSlot(double mouseX, double mouseY) {
        if (itemGrid == null || !itemGrid.insideClip(mouseX, mouseY)) {
            return null;
        }
        int index = itemGrid.itemAt(mouseX, mouseY, mainScroll.smoothIndexOffset(),
                mainScroll.visualShift(CELL_SIZE), displayList.size());
        if (index < 0) return null;
        ensureVisibleSlotCache();
        for (VisibleSlot slot : visibleSlotCache) {
            if (slot.displayIndex() == index) {
                return slot;
            }
        }
        return null;
    }

    private void renderMainScrollbar(
            GuiGraphics graphics,
            int mouseX,
            int mouseY
    ) {
        updateMainScroll();

        mainScroll.render(
                graphics,
                mouseX,
                mouseY,
                mainScrollbarX(),
                gridY,
                SCROLLBAR_WIDTH,
                gridContentHeight(),
                20
        );
    }



    @Override
    protected void renderTooltips(GuiGraphics graphics, int scaledMouseX, int scaledMouseY, int rawMouseX, int rawMouseY) {
        if (!KineticItemSearch.ready() || (searchBox != null && searchBox.isSuggestionPopupOpen())) {
            return;
        }
        VisibleSlot slot = findVisibleSlot(scaledMouseX, scaledMouseY);
        if (slot == null) {
            return;
        }
        showItemTooltip(slot.stack());
    }

    @Override
    protected boolean canvasMouseClicked(double mouseX, double mouseY, int button) {
        unfocusSearchIfNeeded(mouseX, mouseY);
        if (handleFilterCloseClick(mouseX, mouseY, button)) return true;
        if (handleCategoryClick(mouseX, mouseY, button)) {
            if (searchBox != null) searchBox.clearSuggestions();
            return true;
        }
        if (super.canvasMouseClicked(mouseX, mouseY, button)) return true;
        if ((button == 0 || button == 1) && KineticItemSearch.ready()) return handleListClick(mouseX, mouseY, button);
        return false;
    }

    private void unfocusSearchIfNeeded(double mouseX, double mouseY) {
        if (this.searchBox == null || this.searchBox.isMouseOver(mouseX, mouseY)) return;
        blurControl(this.searchBox);
    }

    private boolean handleFilterCloseClick(double mouseX, double mouseY, int button) {
        if (activeFilterType == 0 || activeFilterValue == null || searchBox == null || button != 0) return false;
        int infoX = searchBox.getX() + searchBox.getWidth() + 6;
        List<KineticItemSearch.CachedItem> src = rawSourceForMode();
        Component countText = KineticText.translatable(
                "gui.kineticcore.items.count",
                Component.literal(String.format("%,d", displayList.size())),
                Component.literal(String.format("%,d", src.size()))
        );
        int nextX = infoX + COUNT_TEXT_WIDTH + 8;
        int maxInfoX = btnAreaStartX - 6;
        if (nextX >= maxInfoX) return false;

        String prefix = activeFilterType == 1 ? "@" : "#";
        String fullLabel = prefix + activeFilterValue;
        int filterW = Math.max(14, maxInfoX - nextX);
        int availW = Math.max(0, filterW - 14);
        Component filterComp = KineticText.translatable("gui.kineticcore.items.filter.label", Component.literal(fullLabel));
        int closeX = nextX + filterW - 11;
        int closeY = searchBox.getY() + 6;
        if (mouseX >= closeX - 2 && mouseX < closeX + 8 && mouseY >= closeY - 2 && mouseY < closeY + 10) {
            clearActiveFilter();
            return true;
        }
        return false;
    }



    private boolean handleListClick(double mouseX, double mouseY, int button) {
        int contentWidth = gridContentWidth();
        int contentHeight = gridContentHeight();
        updateMainScroll();

        if (mainScroll.beginDrag(
                mouseX,
                mouseY,
                gridX
                        + contentWidth
                        + MAIN_SCROLL_GAP,
                gridY,
                SCROLLBAR_WIDTH,
                contentHeight,
                20,
                0
        )) {
            invalidateVisibleSlotCache();
            return true;
        }

        VisibleSlot slot = findVisibleSlot(mouseX, mouseY);
        if (slot == null || slot.displayIndex() < 0 || slot.displayIndex() >= displayList.size()) {
            return false;
        }

        ItemStack selected = displayList.get(slot.displayIndex()).stack();
        if (!options.accepts(selected)) {
            return true;
        }
        choose(Selection.item(selected), button);
        return true;
    }


    @Override
    protected boolean canvasMouseReleased(
            double mouseX,
            double mouseY,
            int button
    ) {
        boolean handled = mainScroll.release(button);
        handled |= categoryScroll.release(button);
        return handled || super.canvasMouseReleased(mouseX, mouseY, button);
    }

    @Override
    protected boolean canvasMouseDragged(
            double mouseX,
            double mouseY,
            int button,
            double dragX,
            double dragY
    ) {
        if (categoryScroll.drag(mouseY, categoryY, CATEGORY_VIEWPORT_HEIGHT, 20)) {
            return true;
        }
        if (mainScroll.drag(mouseY, gridY, gridContentHeight(), 20)) {
            invalidateVisibleSlotCache();
            return true;
        }
        return super.canvasMouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    protected boolean canvasMouseScrolled(
            double mouseX,
            double mouseY,
            double delta
    ) {
        if (mouseX >= categoryButtonX()
                && mouseX < categoryScrollbarX() + CATEGORY_SCROLLBAR_WIDTH + 2
                && mouseY >= categoryY
                && mouseY < categoryY + CATEGORY_VIEWPORT_HEIGHT) {
            categoryScroll.update(categoryEntries.size(), CATEGORY_ROWS_VISIBLE);
            if (categoryScroll.scroll(delta, 1.0D)) {
                return true;
            }
        }
        updateMainScroll();
        if (mainScroll.scroll(delta, 1.0D)) {
            invalidateVisibleSlotCache();
            return true;
        }
        return super.canvasMouseScrolled(mouseX, mouseY, delta);
    }

}
