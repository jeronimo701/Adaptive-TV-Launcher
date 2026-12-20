package app.adaptivetv.launcher;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class LauncherUpdateCacheTest {
    @Rule public TemporaryFolder cache=new TemporaryFolder();
    private static final String OLD="verified-11111111111111111111111111111111.apk";
    private static final String NEW="verified-22222222222222222222222222222222.apk";
    private static final String LAST="verified-33333333333333333333333333333333.apk";
    private static final String PART="download-44444444444444444444444444444444.apk";

    @Test public void successfulReplacementLeavesExactlyOneReadyAndKeepsOtherData() throws Exception {
        File old=cache.newFile(OLD);
        File previous=cache.newFile(LAST);
        File unrelated=cache.newFile("unrelated.apk");
        File partial=cache.newFile(PART);
        Files.write(partial.toPath(),new byte[]{1,2,3});
        LauncherUpdateCache.publish(partial,NEW);
        assertFalse(old.exists());
        assertFalse(previous.exists());
        assertFalse(partial.exists());
        assertTrue(unrelated.isFile());
        assertArrayEquals(new byte[]{1,2,3},Files.readAllBytes(new File(cache.getRoot(),NEW).toPath()));
    }

    @Test public void failedPublicationLeavesPreviousReadyUntouched() throws Exception {
        File old=cache.newFile(OLD);
        Files.write(old.toPath(),new byte[]{4,5});
        try {
            LauncherUpdateCache.publish(new File(cache.getRoot(),PART),NEW);
            fail("Missing partial should be rejected");
        } catch (IOException expected) {}
        assertArrayEquals(new byte[]{4,5},Files.readAllBytes(old.toPath()));
        assertFalse(new File(cache.getRoot(),NEW).exists());
    }
}