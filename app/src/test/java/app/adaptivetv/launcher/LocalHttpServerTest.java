package app.adaptivetv.launcher;

import org.junit.Test;
import org.json.JSONObject;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

public class LocalHttpServerTest {
    static class Backend implements AdminApi.Backend {
        int writes,remote,stops;
        public JSONObject state() throws Exception{return new JSONObject().put("revision","one");}
        public JSONObject configure(JSONObject command)throws Exception{writes++;return state();}
        public JSONObject remote(JSONObject command)throws Exception{remote++;return state();}
        public String backup(){return "{\"kind\":\"adaptive-tv-launcher\"}";}
        public JSONObject restore(String json,String revision)throws Exception{writes++;return state();}
        public byte[] icon(String app){return new byte[]{1,2,3};}
        public void stopSoon(){stops++;}
    }
    static String request(int port,String method,String path,String body,String extra) throws Exception {
        byte[] payload=body.getBytes(StandardCharsets.UTF_8);
        try(Socket socket=new Socket("127.0.0.1",port)){socket.setSoTimeout(2000);String header=method+" "+path+" HTTP/1.1\r\nHost: 127.0.0.1:"+port+"\r\nContent-Type: application/json\r\nX-Adaptive-TV: 1\r\nContent-Length: "+payload.length+"\r\n"+extra+"\r\n";socket.getOutputStream().write(header.getBytes(StandardCharsets.UTF_8));socket.getOutputStream().write(payload);return new String(socket.getInputStream().readAllBytes(),StandardCharsets.UTF_8);}
    }
    static String pair(LocalHttpServer server,AdminApi api)throws Exception{String reply=request(server.port(),"POST","/api/pair",new JSONObject().put("code",api.pin()).toString(),"");assertTrue(reply.startsWith("HTTP/1.1 200"));for(String line:reply.split("\r\n"))if(line.startsWith("Set-Cookie: "))return line.substring(12).split(";",2)[0];throw new AssertionError("Missing cookie");}
    @Test public void pairingProtectsConfigurationAndRemoteActions()throws Exception{
        Backend backend=new Backend();AdminApi api=new AdminApi(backend,"<script nonce=\"__NONCE__\"></script>");
        try(LocalHttpServer server=new LocalHttpServer(InetAddress.getLoopbackAddress(),0,api)){
            assertTrue(request(server.port(),"GET","/api/state","","").startsWith("HTTP/1.1 401"));
            assertTrue(request(server.port(),"POST","/api/remote","{}","").startsWith("HTTP/1.1 401"));assertEquals(0,backend.remote);
            String cookie=pair(server,api);String state=request(server.port(),"GET","/api/state","","Cookie: "+cookie+"\r\n");assertTrue(state.startsWith("HTTP/1.1 200"));assertTrue(state.contains("\"revision\":\"one\""));
            request(server.port(),"POST","/api/remote","{}","Cookie: "+cookie+"\r\n");assertEquals(1,backend.remote);
            api.clear();assertTrue(request(server.port(),"GET","/api/state","","Cookie: "+cookie+"\r\n").startsWith("HTTP/1.1 401"));
        }
    }
    @Test public void crossOriginAndDuplicateHostRequestsAreRejected()throws Exception{
        Backend backend=new Backend();AdminApi api=new AdminApi(backend,"");
        try(LocalHttpServer server=new LocalHttpServer(InetAddress.getLoopbackAddress(),0,api)){
            String cookie=pair(server,api);
            assertTrue(request(server.port(),"POST","/api/config","{}","Cookie: "+cookie+"\r\nOrigin: https://evil.example\r\n").startsWith("HTTP/1.1 403"));
            assertTrue(request(server.port(),"POST","/api/config","{}","Cookie: "+cookie+"\r\nHost: evil.example\r\n").startsWith("HTTP/1.1 400"));assertEquals(0,backend.writes);
        }
    }
    @Test public void wrongPinIsRateLimitedAndDoesNotRevealState()throws Exception{
        AdminApi api=new AdminApi(new Backend(),"");
        try(LocalHttpServer server=new LocalHttpServer(InetAddress.getLoopbackAddress(),0,api)){
            for(int i=0;i<10;i++)assertTrue(request(server.port(),"POST","/api/pair","{\"code\":\"bad\"}","").startsWith("HTTP/1.1 401"));
            assertTrue(request(server.port(),"POST","/api/pair",new JSONObject().put("code",api.pin()).toString(),"").startsWith("HTTP/1.1 429"));
        }
    }
    @Test public void closeReleasesPortAndAnIncompleteClient()throws Exception{
        LocalHttpServer server=new LocalHttpServer(InetAddress.getLoopbackAddress(),0,r->LocalHttpServer.Response.text(200,"text/plain","ok"));int port=server.port();
        try(Socket client=new Socket("127.0.0.1",port)){
            client.setSoTimeout(1500);client.getOutputStream().write("POST / HTTP/1.1\r\n".getBytes(StandardCharsets.US_ASCII));Thread.sleep(100);server.close();
            try{assertEquals(-1,client.getInputStream().read());}catch(java.net.SocketException expected){}
            assertTrue(server.closed());
        }finally{server.close();}
        try(java.net.ServerSocket rebound=new java.net.ServerSocket()){rebound.setReuseAddress(true);rebound.bind(new java.net.InetSocketAddress("127.0.0.1",port));}
    }
    @Test public void rootUsesNonceAndDoesNotLeakPairingCode()throws Exception{
        AdminApi api=new AdminApi(new Backend(),"<script nonce=\"__NONCE__\">test</script>");
        try(LocalHttpServer server=new LocalHttpServer(InetAddress.getLoopbackAddress(),0,api)){
            String reply=request(server.port(),"GET","/","","");assertTrue(reply.contains("Content-Security-Policy:"));assertFalse(reply.contains("__NONCE__"));assertFalse(reply.contains(api.pin()));
        }
    }
    @Test public void chunkedOrOversizedBodiesNeverReachBackend()throws Exception{
        Backend backend=new Backend();AdminApi api=new AdminApi(backend,"");
        try(LocalHttpServer server=new LocalHttpServer(InetAddress.getLoopbackAddress(),0,api)){
            assertTrue(request(server.port(),"POST","/api/config","{}","Transfer-Encoding: chunked\r\n").startsWith("HTTP/1.1 400"));
            try(Socket client=new Socket("127.0.0.1",server.port())){client.setSoTimeout(2000);String text="POST /api/config HTTP/1.1\r\nHost: 127.0.0.1:"+server.port()+"\r\nContent-Type: application/json\r\nContent-Length: 262145\r\n\r\n";client.getOutputStream().write(text.getBytes(StandardCharsets.US_ASCII));assertTrue(new String(client.getInputStream().readAllBytes(),StandardCharsets.UTF_8).startsWith("HTTP/1.1 413"));}
            assertEquals(0,backend.writes);
        }
    }
    @Test public void backupRequiresSessionAndKeepsDownloadName()throws Exception{
        AdminApi api=new AdminApi(new Backend(),"");
        try(LocalHttpServer server=new LocalHttpServer(InetAddress.getLoopbackAddress(),0,api)){
            assertTrue(request(server.port(),"GET","/api/backup","","").startsWith("HTTP/1.1 401"));
            String reply=request(server.port(),"GET","/api/backup","","Cookie: "+pair(server,api)+"\r\n");assertTrue(reply.contains("Content-Disposition: attachment; filename=Adaptive-TV-settings.json"));
        }
    }
    @Test public void statisticsDownloadAndReplacementRequirePairedSession()throws Exception{Backend backend=new Backend(){@Override public String statistics(){return "{\"kind\":\"adaptive-tv-statistics\"}";}@Override public JSONObject restoreStatistics(String json)throws Exception{StatisticsBackup.validate(json,System.currentTimeMillis());writes++;return state();}};AdminApi api=new AdminApi(backend,"");try(LocalHttpServer server=new LocalHttpServer(InetAddress.getLoopbackAddress(),0,api)){String document=StatisticsBackup.document(new org.json.JSONArray(),System.currentTimeMillis()).toString();assertTrue(request(server.port(),"GET","/api/statistics","","").startsWith("HTTP/1.1 401"));assertTrue(request(server.port(),"POST","/api/statistics",document,"").startsWith("HTTP/1.1 401"));assertEquals(0,backend.writes);String cookie=pair(server,api);String response=request(server.port(),"GET","/api/statistics","","Cookie: "+cookie+"\r\n");assertTrue(response.contains("filename=Adaptive-TV-statistics.json"));assertTrue(request(server.port(),"POST","/api/statistics",document,"Cookie: "+cookie+"\r\n").startsWith("HTTP/1.1 200"));assertEquals(1,backend.writes);assertTrue(request(server.port(),"POST","/api/statistics","{}","Cookie: "+cookie+"\r\n").startsWith("HTTP/1.1 400"));assertEquals(1,backend.writes);}}
}
