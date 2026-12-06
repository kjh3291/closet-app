package kr.ac.chungbuk.closet.closet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

public class ClothesTest {
    @Test public void catalogMatchesDesignClothes() {
        assertEquals(22, Clothes.all().size());
        Set<String> ids = new HashSet<>();
        for (Clothes.Item item : Clothes.all()) {
            assertTrue(item.id, ids.add(item.id));
            assertTrue(item.id, item.id.matches("[a-z0-9_]+"));
        }
        assertEquals(12, Clothes.forSlot(Clothes.OUTER).size());
        assertEquals(5, Clothes.forSlot(Clothes.TOP).size());
        assertEquals(3, Clothes.forSlot(Clothes.BOTTOM).size());
        assertEquals(2, Clothes.forSlot(Clothes.ACC).size());
    }

    @Test public void defaultsAndMilestones() {
        int defaults = 0;
        for (Clothes.Item item : Clothes.all()) {
            if (item.isDefault) {
                defaults++;
            }
        }
        assertEquals(4, defaults);
        assertEquals("padding_short_01", Clothes.milestoneReward(5).id);
        assertEquals("beanie_knit_01", Clothes.milestoneReward(10).id);
        assertEquals("padding_long_01", Clothes.milestoneReward(20).id);
        assertNull(Clothes.milestoneReward(7));
    }

    @Test public void accessoriesUseHatOrScarfLayers() {
        assertEquals("hat", Clothes.layerFor(Clothes.ACC, "beanie_knit_01"));
        assertEquals("scarf", Clothes.layerFor(Clothes.ACC, "scarf_gray_01"));
        assertEquals("outer", Clothes.layerFor(Clothes.OUTER, "coat_wool_01"));
        assertEquals("hat", Clothes.layerFor(Clothes.ACC, "cap_new_01"));
        assertEquals("scarf", Clothes.layerFor(Clothes.ACC, "gloves_new_01"));
    }

    @Test public void everyItemHasAnImageInAssets() {
        File clothes = new File("src/main/assets/clothes");
        for (Clothes.Item item : Clothes.all()) {
            assertTrue(item.id, new File(clothes, item.id + ".png").isFile());
        }
        for (String layer : new String[]{"body", "hands", "face"}) {
            assertTrue(layer, new File("src/main/assets/avatar/" + layer + ".png").isFile());
        }
        for (String season : new String[]{"spring", "summer", "autumn", "winter"}) {
            assertTrue(season, new File("src/main/assets/backgrounds/" + season + ".png").isFile());
        }
    }
}
