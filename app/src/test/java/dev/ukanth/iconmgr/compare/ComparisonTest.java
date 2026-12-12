package dev.ukanth.iconmgr.compare;

import org.junit.Test;

import static org.junit.Assert.*;

public class ComparisonTest {
    @Test
    public void countByActivityAndKeepColumnsAligned() {
        Comparison data = new Comparison(3);
        data.add(new Comparison.Row("A", "a/Main", true, "a", null, "a"));
        data.add(new Comparison.Row("A", "a/Other", false, null, "a", "other"));
        data.add(new Comparison.Row("B", "b/Main", true, null, null, null));
        data.add(new Comparison.Row("C", "c/Main", false, "c", "c", "c"));
        assertArrayEquals(new int[]{2, 2, 3}, data.covered);
        assertArrayEquals(new int[]{1, 0, 1}, data.personalCovered);
        assertEquals(2, data.personalCount);
        assertEquals(3, data.filter(Comparison.Filter.MISSING, false).size());
        assertEquals(2, data.filter(Comparison.Filter.DIFFERENT, false).size());
        assertEquals(1, data.filter(Comparison.Filter.DIFFERENT, true).size());
        assertEquals("a/Main", data.filter(Comparison.Filter.DIFFERENT, true).get(0).component);
    }

    @Test
    public void twoPacksWithSameCoverageHaveNoDifferences() {
        Comparison data = new Comparison(2);
        data.add(new Comparison.Row("A", "a/Main", false, "a", "other"));
        data.add(new Comparison.Row("B", "b/Main", false, null, null));
        assertEquals(2, data.filter(Comparison.Filter.ALL, false).size());
        assertTrue(data.filter(Comparison.Filter.DIFFERENT, false).isEmpty());
        assertTrue(data.filter(Comparison.Filter.ALL, true).isEmpty());
    }
}
