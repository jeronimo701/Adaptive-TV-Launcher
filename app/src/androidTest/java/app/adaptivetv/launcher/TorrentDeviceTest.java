package app.adaptivetv.launcher;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TorrentDeviceTest {
    @Test public void parsesBothFormatsAndRejectsUnsupportedLinks() throws Exception {
        List<TorrentClient.Hit> hits = TorrentClient.parse("{\"Results\":[{\"Title\":\"Low\",\"MagnetUri\":\"magnet:?xt=one\",\"Seeders\":2},{\"Title\":\"High\",\"Link\":\"https://example.com/a.torrent\",\"Seeders\":9},{\"Title\":\"Bad\",\"Link\":\"javascript:bad\"}]}");
        assertEquals(2, hits.size()); assertEquals("High", hits.get(0).title);
        assertEquals(1, TorrentClient.parse("[{\"title\":\"Film\",\"magnet\":\"magnet:?xt=one\",\"size\":1024,\"seeders\":3}]").size());
    }
    @Test public void sendsEncodedQueryAndApiKeyToConfiguredSource() throws Exception {
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            server.setSoTimeout(10000);
            Future<String> request = worker.submit(() -> {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(10000); BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                    StringBuilder headers = new StringBuilder(); String line;
                    while ((line = reader.readLine()) != null && !line.isEmpty()) headers.append(line).append('\n');
                    byte[] body = "[{\"title\":\"Result\",\"magnet\":\"magnet:?xt=one\",\"seeders\":4}]".getBytes(StandardCharsets.UTF_8);
                    socket.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: " + body.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                    socket.getOutputStream().write(body); socket.getOutputStream().flush(); return headers.toString();
                }
            });
            List<TorrentClient.Hit> hits = new TorrentClient().search("http://127.0.0.1:" + server.getLocalPort(), "qa-key", "Фильм", false);
            assertEquals(1, hits.size()); String headers = request.get();
            assertTrue(headers.contains("/api/v1.0/torrents?search=%D0%A4")); assertTrue(headers.toLowerCase().contains("x-api-key: qa-key"));
        } finally { worker.shutdownNow(); }
    }
    @Test public void cancellationBeforeConnectDoesNotStartARequest() throws Exception {
        TorrentClient client = new TorrentClient(); client.cancel();
        try { client.search("http://127.0.0.1:1", "", "film", false); fail("Expected cancellation"); }
        catch (java.io.IOException expected) { assertEquals("Поиск отменён", expected.getMessage()); }
    }
}
