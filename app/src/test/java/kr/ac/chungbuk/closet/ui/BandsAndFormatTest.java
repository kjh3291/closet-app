package kr.ac.chungbuk.closet.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import java.time.Instant;

public class BandsAndFormatTest {
    @Test public void bandsIncludeLowerBoundAndExcludeUpper() {
        assertEquals("B1", Bands.of(-5.01));
        assertEquals("B2", Bands.of(-5));
        assertEquals("B2", Bands.of(-0.01));
        assertEquals("B3", Bands.of(0));
        assertEquals("B3", Bands.of(4.99));
        assertEquals("B4", Bands.of(5));
        assertEquals("B5", Bands.of(10));
        assertEquals("B6", Bands.of(15));
    }

    @Test public void bandLabelsAndColors() {
        assertEquals("B3 · 0~5℃", Bands.label("B3"));
        assertEquals("B1 · -5℃ 미만", Bands.label("B1"));
        assertEquals("B6 · 15℃ 이상", Bands.label("B6"));
        assertEquals(0xFF157A6D, Bands.color("B3"));
        for (String band : new String[]{"B1", "B2", "B4", "B5", "B6"}) {
            assertNotEquals(Palette.DARK_GRAY, Bands.color(band));
        }
    }

    @Test public void formatsPointsTemperaturesAndOffsets() {
        assertEquals("1,350P", Format.points(1350));
        assertEquals("+100P", Format.signedPoints(100));
        assertEquals("-1,000P", Format.signedPoints(-1000));
        assertEquals("0P", Format.signedPoints(0));
        assertEquals("1.6℃", Format.temp(1.6));
        assertEquals("0.0℃", Format.temp(-0.04));
        assertEquals("-3.1℃", Format.temp(-3.12));
        assertEquals("+0.5", Format.offset(0.5));
        assertEquals("-1.0", Format.offset(-1));
        assertEquals("0.0", Format.offset(0));
    }

    @Test public void showsKoreaTime() {
        Instant morning = Instant.parse("2026-12-03T00:09:00Z");
        assertEquals("오전 9:09", KoreanTime.clock(morning));
        assertEquals("12월 3일 목요일", KoreanTime.date(morning));
        assertEquals("2026년 12월 10일 오후 11:59", KoreanTime.full(Instant.parse("2026-12-10T14:59:59Z")));
        assertEquals(morning, KoreanTime.parse("2026-12-03T09:09:00+09:00"));
        assertEquals(null, KoreanTime.parse("not a time"));
        assertEquals(null, KoreanTime.parse(null));
    }

    @Test public void autoBackgroundFollowsMonth() {
        assertEquals(HeroBackground.Choice.WINTER, HeroBackground.seasonForMonth(12));
        assertEquals(HeroBackground.Choice.WINTER, HeroBackground.seasonForMonth(2));
        assertEquals(HeroBackground.Choice.SPRING, HeroBackground.seasonForMonth(3));
        assertEquals(HeroBackground.Choice.SUMMER, HeroBackground.seasonForMonth(8));
        assertEquals(HeroBackground.Choice.AUTUMN, HeroBackground.seasonForMonth(11));
        assertEquals(HeroBackground.Choice.SUMMER, HeroBackground.resolve(HeroBackground.Choice.SUMMER, 12));
        assertEquals(HeroBackground.Choice.WINTER, HeroBackground.resolve(HeroBackground.Choice.AUTO, 1));
    }
}
