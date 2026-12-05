package kr.ac.chungbuk.closet.closet;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The 22 clothes of design 3.5, same ids and names as closet-server PR #18 data/clothes.json.
 * Images are assets/clothes/&lt;id&gt;.png. ACC items pick the avatar layer: the knit beanie is a hat,
 * the gray scarf is a scarf.
 */
public final class Clothes {
    public static final String OUTER = "OUTER";
    public static final String TOP = "TOP";
    public static final String BOTTOM = "BOTTOM";
    public static final String ACC = "ACC";
    public static final String[] SLOTS = {OUTER, TOP, BOTTOM, ACC};

    public static final class Item {
        public final String id;
        public final String name;
        public final String slot;
        /** Cumulative collections that grant this item (5, 10, 20), or 0. */
        public final int milestone;
        public final boolean isDefault;
        /** Avatar layer: outer, top, bottom, scarf or hat. */
        public final String layer;

        Item(String id, String name, String slot, int milestone, boolean isDefault, String layer) {
            this.id = id;
            this.name = name;
            this.slot = slot;
            this.milestone = milestone;
            this.isDefault = isDefault;
            this.layer = layer;
        }
    }

    private static final List<Item> ALL = Collections.unmodifiableList(Arrays.asList(
            outer("padding_long_01", "롱패딩", 20, false),
            outer("padding_short_01", "숏패딩", 5, false),
            outer("puffer_over_01", "오버핏 푸퍼", 0, false),
            outer("down_sport_01", "스포츠 다운 점퍼", 0, false),
            outer("coat_wool_01", "울 코트", 0, true),
            outer("fleece_basic_01", "플리스 재킷", 0, false),
            outer("jumper_over_01", "오버핏 점퍼", 0, false),
            outer("padding_light_01", "경량 패딩", 0, false),
            outer("jacket_tailored_01", "테일러드 재킷", 0, false),
            outer("cardigan_thin_01", "얇은 가디건", 0, false),
            outer("jacket_denim_01", "데님 재킷", 0, false),
            outer("windbreaker_basic_01", "바람막이", 0, false),
            new Item("knit_thick_01", "두꺼운 니트", TOP, 0, false, "top"),
            new Item("knit_basic_01", "기본 니트", TOP, 0, true, "top"),
            new Item("mtm_basic_01", "맨투맨", TOP, 0, false, "top"),
            new Item("tshirt_long_01", "긴팔 티셔츠", TOP, 0, false, "top"),
            new Item("tshirt_short_01", "반팔 티셔츠", TOP, 0, false, "top"),
            new Item("pants_fleece_01", "기모 바지", BOTTOM, 0, false, "bottom"),
            new Item("pants_slacks_01", "슬랙스", BOTTOM, 0, true, "bottom"),
            new Item("pants_cotton_01", "면바지", BOTTOM, 0, false, "bottom"),
            new Item("beanie_knit_01", "니트 비니", ACC, 10, false, "hat"),
            new Item("scarf_gray_01", "회색 목도리", ACC, 0, true, "scarf")));

    private Clothes() {}

    private static Item outer(String id, String name, int milestone, boolean isDefault) {
        return new Item(id, name, OUTER, milestone, isDefault, "outer");
    }

    public static List<Item> all() {
        return ALL;
    }

    public static Item find(String id) {
        for (Item item : ALL) {
            if (item.id.equals(id)) {
                return item;
            }
        }
        return null;
    }

    public static List<Item> forSlot(String slot) {
        List<Item> items = new ArrayList<>();
        for (Item item : ALL) {
            if (item.slot.equals(slot)) {
                items.add(item);
            }
        }
        return items;
    }

    /** The item granted at this collection count, or null. */
    public static Item milestoneReward(int collections) {
        for (Item item : ALL) {
            if (item.milestone == collections) {
                return item;
            }
        }
        return null;
    }

    /** Avatar layer for an item worn in a slot. Unknown ACC items: hats by id, everything else a scarf. */
    public static String layerFor(String slot, String itemId) {
        Item item = find(itemId);
        if (item != null) {
            return item.layer;
        }
        switch (slot) {
            case OUTER: return "outer";
            case TOP: return "top";
            case BOTTOM: return "bottom";
            default:
                return itemId != null && (itemId.contains("beanie") || itemId.contains("hat")
                        || itemId.contains("cap")) ? "hat" : "scarf";
        }
    }

    public static String slotLabel(String slot) {
        switch (slot) {
            case OUTER: return "아우터";
            case TOP: return "상의";
            case BOTTOM: return "하의";
            case ACC: return "소품";
            default: return slot;
        }
    }
}
