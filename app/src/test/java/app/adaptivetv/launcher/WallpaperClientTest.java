package app.adaptivetv.launcher;

import org.junit.Test;
import org.json.JSONObject;
import static org.junit.Assert.*;

public class WallpaperClientTest {
    @Test public void bingKeepsCopyrightAndOnlyUsesItsImageEndpoint()throws Exception{WallpaperClient.Photo photo=WallpaperClient.bing(new JSONObject("{\"images\":[{\"wp\":true,\"url\":\"/th?id=OHR.Photo.jpg\",\"title\":\"Title\",\"copyright\":\"Author\"}]}"));assertEquals("Author",photo.credit);assertEquals("https://www.bing.com/th?id=OHR.Photo.jpg",photo.url);}
    @Test(expected=java.io.IOException.class)public void bingCannotRedirectToArbitraryHost()throws Exception{WallpaperClient.bing(new JSONObject("{\"images\":[{\"wp\":true,\"url\":\"https://localhost/image.jpg\"}]}"));}
    @Test(expected=java.io.IOException.class)public void bingWallpaperRestrictionIsRespected()throws Exception{WallpaperClient.bing(new JSONObject("{\"images\":[{\"wp\":false,\"url\":\"/th?id=x\"}]}"));}
    @Test public void redditSkipsUnsafePostsAndRetainsAttribution()throws Exception{WallpaperClient.Photo photo=WallpaperClient.reddit(new JSONObject("{\"data\":{\"children\":[{\"data\":{\"url\":\"https://i.redd.it/private.jpg\",\"over_18\":true}},{\"data\":{\"url\":\"http://127.0.0.1/image.jpg\"}},{\"data\":{\"url\":\"https://i.redd.it/scenery.jpg\",\"author\":\"artist\",\"title\":\"Scenery\",\"permalink\":\"/r/EarthPorn/x\"}}]}}"));assertEquals("u/artist",photo.credit);assertEquals("https://i.redd.it/scenery.jpg",photo.url);}
    @Test(expected=java.io.IOException.class)public void redditRequiresTokenBeforeAnyRequest()throws Exception{new WallpaperClient().photo("reddit_earth","");}
    @Test(expected=java.io.IOException.class)public void cancelledDownloadNeverStartsRequest()throws Exception{WallpaperClient client=new WallpaperClient();client.cancel();client.photo("bing","");}
}
