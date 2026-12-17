package app.adaptivetv.launcher;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class CategoryPresetsTest {
    @Test public void originalPresetsUseCanonicalIdsAndAreNotOfferedTwice() {
        List<Category> originals=Category.presets().subList(0,4);
        assertEquals(List.of("cinema","tv","players","youtube"),originals.stream().map(c->c.id).collect(java.util.stream.Collectors.toList()));
        assertEquals(List.of("Онлайн-кинотеатры","Телевидение","Видеоплееры","YouTube"),originals.stream().map(c->c.title).collect(java.util.stream.Collectors.toList()));
        List<Category> existing=new ArrayList<>(Category.defaults());
        assertEquals(List.of("Музыка","Игры","Приложения"),Category.availablePresets(existing).stream().map(c->c.title).collect(java.util.stream.Collectors.toList()));
        existing.remove(Category.TV);
        assertEquals("tv",Category.availablePresets(existing).get(0).id);
        existing.add(new Category("tv","Кабельное ТВ"));
        assertFalse(Category.availablePresets(existing).contains(Category.TV));
        existing.add(new Category("custom","  мУзЫкА  "));
        assertFalse(Category.availablePresets(existing).stream().anyMatch(c->c.title.equals("Музыка")));
    }

    @Test public void addedApplicationsPresetDoesNotUseTheLegacyRetiredId() {
        Category apps=Category.presets().stream().filter(c->c.title.equals("Приложения")).findFirst().orElseThrow();
        assertFalse(CategoryMigration.retired(apps.id));
        assertFalse(Category.presets().contains(Category.SYSTEM));
        for(Category c:Category.presets())assertFalse(CategoryMigration.retired(c.id));
    }
}