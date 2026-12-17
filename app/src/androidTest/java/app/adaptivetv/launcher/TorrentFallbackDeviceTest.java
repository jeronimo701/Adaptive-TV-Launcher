package app.adaptivetv.launcher;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TorrentFallbackDeviceTest {
    private static final class Fixture implements AutoCloseable {
        final ServerSocket server;
        final ExecutorService executor=Executors.newSingleThreadExecutor();
        final Future<List<String>> requests;
        Fixture(int[] codes,String[] bodies)throws IOException {
            server=new ServerSocket(0,5,InetAddress.getByName("127.0.0.1"));
            server.setSoTimeout(4000);
            requests=executor.submit(()->{
                List<String> seen=new ArrayList<>();
                for(int i=0;i<codes.length;i++)try(Socket s=server.accept()){
                    s.setSoTimeout(3000);
                    BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.US_ASCII));
                    StringBuilder req=new StringBuilder();
                    for(String line;(line=in.readLine())!=null&&!line.isEmpty();)req.append(line).append("\n");
                    seen.add(req.toString());
                    byte[] payload=bodies[i].getBytes(StandardCharsets.UTF_8);
                    OutputStream out=s.getOutputStream();
                    out.write(("HTTP/1.1 "+codes[i]+" Fixture\r\nContent-Length: "+payload.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    out.write(payload);out.flush();
                }
                return seen;
            });
        }
        String url(){return "http://127.0.0.1:"+server.getLocalPort();}
        public void close()throws IOException{server.close();executor.shutdownNow();}
    }
    @Test public void switchesOn404AndAcceptsJackettEmpty()throws Exception{
        try(Fixture f=new Fixture(new int[]{404,200}, new String[]{"", "{\"Results\":[]}"})){
            TorrentClient.SearchResult result=new TorrentClient().searchWithFallback(f.url(),"fixture-key","test film",false,()->true);
            assertTrue(result.switchedToJackett);
            assertTrue(result.hits.isEmpty());
            List<String> req=f.requests.get(5,TimeUnit.SECONDS);
            assertTrue(req.get(0).contains("/api/v1.0/torrents?search=test+film"));
            assertTrue(req.get(1).contains("/api/v2.0/indexers/all/results?query=test+film"));
            for(String raw:req)assertTrue(raw.toLowerCase(Locale.ROOT).contains("x-api-key: fixture-key"));
        }
    }
    @Test public void malformedNativeFallsBackButValidEmptyDoesNot()throws Exception{
        try(Fixture f=new Fixture(new int[]{200,200},new String[]{"<html>wrong service</html>","{\"Results\":[]}"})){
            assertTrue(new TorrentClient().searchWithFallback(f.url(),"","film",false,()->true).switchedToJackett);
            assertEquals(2,f.requests.get(5,TimeUnit.SECONDS).size());
        }
        try(Fixture f=new Fixture(new int[]{200},new String[]{"[]"})){
            TorrentClient.SearchResult result=new TorrentClient().searchWithFallback(f.url(),"","film",false,()->true);
            assertFalse(result.switchedToJackett);assertTrue(result.hits.isEmpty());
        }
    }
    @Test public void authRateLimitsAndStaleRequestsDoNotRetry()throws Exception{
        for(int code:new int[]{401,403,429,404})try(Fixture f=new Fixture(new int[]{code},new String[]{""})){
            try {
                new TorrentClient().searchWithFallback(f.url(),"","film",false,()->code!=404);
                fail("Expected original failure");
            }catch(IOException e){assertTrue(e.getMessage().contains("HTTP "+code));}
        }
    }
}
