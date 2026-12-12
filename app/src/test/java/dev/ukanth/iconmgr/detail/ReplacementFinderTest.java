package dev.ukanth.iconmgr.detail;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ReplacementFinderTest {
    private final ReplacementFinder finder = new ReplacementFinder("app/Main", "My Mail");

    @Test
    public void matchWholeWordsAndIgnoreEditionSuffix() {
        ReplacementFinder search = new ReplacementFinder("app/Main", "Gemini Lite");
        search.addPack("a", "Alpha", Collections.emptyMap(),
                Arrays.asList("google_gemini_alt", "geminiman_wearos", "chatgemini"));
        assertEquals(1, search.items().size());
        assertEquals("google_gemini_alt", search.items().get(0).drawable);
    }

    @Test
    public void exactBeforeAlternativesWithPackIdentityAndNoDuplicates() {
        finder.addPack("a", "Alpha", Collections.singletonMap("app/Other", "inbox"),
                Arrays.asList("my_mail_alt", "inbox", "other"));
        finder.addPack("b", "Beta", Collections.singletonMap("app/Main", "my_mail"),
                Arrays.asList("my_mail", "mymail2"));
        List<IconItem> items = finder.items();
        assertEquals(1, finder.exactCount());
        assertEquals(4, items.size());
        assertEquals("b", items.get(0).packPackage);
        assertEquals("Beta", items.get(0).title);
        assertEquals("my_mail", items.get(0).drawable);
        assertEquals("inbox", items.get(1).drawable);
        assertEquals("my_mail_alt", items.get(2).drawable);
    }

    @Test
    public void unrelatedPackagePrefixIsNotAMatch() {
        finder.addPack("a", "Alpha", Collections.singletonMap("app.more/Main", "other"), Collections.emptyList());
        assertTrue(finder.items().isEmpty());
    }

    @Test
    public void activityIdentitySurvivesMultipleLauncherEntries() {
        assertNotEquals(IconItem.missingApp("A", "app", "app/Main").key(),
                IconItem.missingApp("A", "app", "app/Other").key());
    }
}
