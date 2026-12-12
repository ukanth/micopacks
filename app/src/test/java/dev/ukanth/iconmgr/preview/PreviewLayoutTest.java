package dev.ukanth.iconmgr.preview;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class PreviewLayoutTest {
    private final List<String> installed = Arrays.asList("a", "b", "c", "d", "e", "f");

    @Test
    public void myAppsStayInGridByDefault() {
        PreviewLayout layout = new PreviewLayout(installed, Collections.singleton("a"),
                null, null, installed, 12);
        assertEquals(Collections.singletonList("a"), layout.grid);
        assertEquals(Arrays.asList("b", "c", "d", "e"), layout.dock);
    }

    @Test
    public void customOrderSurvivesMissingAppsAndSmallerGrid() {
        PreviewLayout layout = new PreviewLayout(installed, Collections.emptySet(),
                Arrays.asList("e", "deleted", "b", "a"), Arrays.asList("a", "d"), installed, 1);
        assertEquals(Collections.singletonList("e"), layout.grid);
        assertEquals(2, layout.selected);
        assertEquals(Arrays.asList("a", "d"), layout.dock);
    }

    @Test
    public void emptyDockAndNoMyAppsShowInstalledApps() {
        PreviewLayout layout = new PreviewLayout(installed, Collections.emptySet(),
                null, Collections.emptyList(), installed, 12);
        assertTrue(layout.dock.isEmpty());
        assertEquals(installed, layout.grid);
    }
}
