package app.adaptivetv.launcher;

import static org.junit.Assert.*;
import java.net.URI;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class LauncherReleaseCheckTest {
    private static final String NAME="Adaptive-TV-Launcher-1.10.0.apk";
    private static final String LINK="https://github.com/jeronimo701/Adaptive-TV-Launcher/releases/download/v1.10.0/"+NAME;
    private static final String SHA="sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private JSONObject asset(String name,String url,long size,String digest) throws Exception {
        return new JSONObject().put("name",name).put("browser_download_url",url)
                .put("state","uploaded").put("size",size).put("digest",digest);
    }
    private JSONObject release(JSONObject... assets) throws Exception {
        JSONArray array=new JSONArray();
        for(JSONObject asset:assets)array.put(asset);
        return new JSONObject().put("tag_name","v1.10.0").put("draft",false)
                .put("prerelease",false).put("assets",array);
    }

    @Test public void stableAssetUsesNumericalComparisonAndKeepsDigest() throws Exception {
        var entry=LauncherReleaseCheck.parseLatest(release(
                asset("SHA256SUMS.txt",LINK,30,SHA),
                asset(NAME,LINK,12345,SHA)).toString(),"1.9.9");
        assertEquals("1.10.0",entry.version());
        assertFalse(entry.reinstall());
        assertEquals(LINK,entry.url().toString());
        assertEquals(12345L,entry.size());
        assertEquals(SHA,entry.digest());
    }

    @Test public void sameIsExplicitReinstallAndOlderIsNotOffered() throws Exception {
        String body=release(asset(NAME,LINK,12345,SHA)).toString();
        assertTrue(LauncherReleaseCheck.parseLatest(body,"1.10.0").reinstall());
        assertNull(LauncherReleaseCheck.parseLatest(body,"2.0.0"));
        assertNull(LauncherReleaseCheck.normalized("v1.10.1-alpha"));
    }

    @Test public void draftsAndPrereleasesAreNotOffered() throws Exception {
        JSONObject r=release(asset(NAME,LINK,12345,SHA));
        assertNull(LauncherReleaseCheck.parseLatest(r.put("draft",true).toString(),"1.9.0"));
        assertNull(LauncherReleaseCheck.parseLatest(r.put("draft",false).put("prerelease",true).toString(),"1.9.0"));
    }

    @Test public void newReleaseWithoutTrustedApkFailsClosed() throws Exception {
        String[] unsafe={LINK.replace("jeronimo701","someone"),LINK.replace("https:","http:"),
                LINK+"?anything=yes",LINK.replace("github.com","github.com.evil.example")};
        for(String url:unsafe)assertThrows(java.io.IOException.class,()->LauncherReleaseCheck.parseLatest(
                release(asset(NAME,url,12345,SHA)).toString(),"1.9.0"));
        assertThrows(java.io.IOException.class,()->LauncherReleaseCheck.parseLatest(
                release(asset(NAME,LINK,500_000_000L,SHA)).toString(),"1.9.0"));
        assertThrows(java.io.IOException.class,()->LauncherReleaseCheck.parseLatest(
                release(asset(NAME,LINK,12345,"sha256:wrong")).toString(),"1.9.0"));
        assertThrows(java.io.IOException.class,()->LauncherReleaseCheck.parseLatest(
                release(asset(NAME,LINK,12345,SHA),asset(NAME,LINK,12345,SHA)).toString(),"1.9.0"));
    }

    @Test public void equalCodeRequiresSameVersionAndExplicitReinstall() {
        assertTrue(LauncherReleaseCheck.versionAllowed(32,"1.1.12",32,"1.1.12",true));
        assertFalse(LauncherReleaseCheck.versionAllowed(32,"1.1.12",32,"1.1.12",false));
        assertFalse(LauncherReleaseCheck.versionAllowed(32,"1.1.12",31,"1.1.12",true));
        assertFalse(LauncherReleaseCheck.versionAllowed(32,"1.1.12",33,"1.1.11",true));
        assertFalse(LauncherReleaseCheck.versionAllowed(32,"1.1.12",32,"1.1.13",true));
        assertTrue(LauncherReleaseCheck.versionAllowed(32,"1.1.12",33,"1.1.13",false));
    }

    @Test public void onlyHttpsGithubReleaseCdnMayFollowAssetLink() {
        assertTrue(LauncherReleaseCheck.permittedCdn(URI.create(
                "https://release-assets.githubusercontent.com/github-production-release-asset/1474682100/57ed9edb-a3cb-45d4-ac8f-11cbfd0e9d80?sig=example")));
        assertFalse(LauncherReleaseCheck.permittedCdn(URI.create(
                "http://release-assets.githubusercontent.com/github-production-release-asset/1474682100/57ed9edb-a3cb-45d4-ac8f-11cbfd0e9d80")));
        assertFalse(LauncherReleaseCheck.permittedCdn(URI.create(
                "https://release-assets.githubusercontent.com.evil.example/github-production-release-asset/1474682100/57ed9edb-a3cb-45d4-ac8f-11cbfd0e9d80")));
        assertFalse(LauncherReleaseCheck.permittedCdn(URI.create(
                "https://release-assets.githubusercontent.com/not-a-release/file")));
        assertFalse(LauncherReleaseCheck.permittedCdn(URI.create(
                "https://someone@release-assets.githubusercontent.com/github-production-release-asset/1474682100/57ed9edb-a3cb-45d4-ac8f-11cbfd0e9d80")));
    }
}
