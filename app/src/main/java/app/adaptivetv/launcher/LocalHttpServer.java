package app.adaptivetv.launcher;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Small bounded HTTP/1.1 endpoint. No filesystem serving and no background activity while stopped. */
final class LocalHttpServer implements AutoCloseable {
    interface Handler { Response handle(Request request) throws Exception; }
    static final class Request {
        final String method, target, localHost, peer;
        final Map<String, String> headers;
        final byte[] body;
        Request(String method, String target, String localHost, String peer, Map<String,String> headers, byte[] body) { this.method=method; this.target=target; this.localHost=localHost; this.peer=peer; this.headers=headers; this.body=body; }
        String text() { return new String(body, StandardCharsets.UTF_8); }
    }
    static final class Response {
        final int status; final String type; final byte[] body; final Map<String,String> headers = new LinkedHashMap<>();
        Response(int status, String type, byte[] body) { this.status=status; this.type=type; this.body=body; }
        static Response text(int status, String type, String text) { return new Response(status, type, text.getBytes(StandardCharsets.UTF_8)); }
    }
    private final Handler handler;
    private final Set<Socket> clients = ConcurrentHashMap.newKeySet();
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(2, 2, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(8), task -> { Thread t = new Thread(task, "AdaptiveTV-http-client"); t.setDaemon(true); return t; });
    private final ServerSocket server;
    private final Thread acceptor;
    private volatile boolean closed;
    LocalHttpServer(InetAddress address, int port, Handler handler) throws IOException {
        this.handler=handler; server=new ServerSocket();
        try { server.setReuseAddress(true); server.bind(new java.net.InetSocketAddress(address, port), 8); }
        catch (IOException error) { server.close(); workers.shutdownNow(); throw error; }
        acceptor=new Thread(this::accept, "AdaptiveTV-http-accept"); acceptor.setDaemon(true); acceptor.start();
    }
    int port() { return server.getLocalPort(); }
    boolean closed() { return closed; }
    private void accept() {
        while (!closed) {
            Socket socket = null;
            try {
                socket=server.accept(); socket.setSoTimeout(4000); Socket client=socket; clients.add(client);
                workers.execute(() -> serve(client));
            } catch (IOException | java.util.concurrent.RejectedExecutionException error) { if (socket!=null) { clients.remove(socket); try { socket.close(); } catch (IOException ignored) { } } }
        }
    }
    private void serve(Socket socket) {
        try (Socket client=socket) {
            Response response;
            try {
                if (!(client.getInetAddress().isSiteLocalAddress() || client.getInetAddress().isLoopbackAddress() || client.getInetAddress().isLinkLocalAddress())) throw new HttpError(403);
                Request request=read(client);
                String host=request.headers.get("host");
                if (!request.localHost.equals(host)) throw new HttpError(403);
                String origin=request.headers.get("origin");
                if (origin!=null && !origin.equals("http://"+host)) throw new HttpError(403);
                response=handler.handle(request);
            } catch (HttpError error) { response=Response.text(error.code,"application/json; charset=utf-8","{\"error\":\"HTTP "+error.code+"\"}"); }
            catch (Exception error) { response=Response.text(500,"application/json; charset=utf-8","{\"error\":\"Внутренняя ошибка запроса\"}"); }
            write(client.getOutputStream(),response);
        } catch (IOException ignored) { } finally { clients.remove(socket); }
    }
    private static Request read(Socket socket) throws IOException {
        InputStream raw=socket.getInputStream(); long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(4);
        InputStream input=new java.io.FilterInputStream(raw) {
            private void timeout() throws IOException { long left=deadline-System.nanoTime(); if(left<=0) throw new java.net.SocketTimeoutException(); socket.setSoTimeout((int)Math.max(1,TimeUnit.NANOSECONDS.toMillis(left))); }
            @Override public int read() throws IOException { timeout(); return super.read(); }
            @Override public int read(byte[] bytes,int offset,int length) throws IOException { timeout(); return in.read(bytes,offset,length); }
        };
        String[] start=line(input,2048).split(" ");
        if (start.length!=3 || !(start[2].equals("HTTP/1.1") || start[2].equals("HTTP/1.0")) || !start[1].startsWith("/") || start[1].startsWith("//")) throw new HttpError(400);
        if (!(start[0].equals("GET") || start[0].equals("POST"))) throw new HttpError(405);
        Map<String,String> headers=new LinkedHashMap<>(); int bytes=0;
        while (true) {
            String row=line(input,4096); if (row.isEmpty()) break; bytes+=row.length();
            if (bytes>8192 || headers.size()>=32) throw new HttpError(431);
            int colon=row.indexOf(':'); if (colon<=0) throw new HttpError(400);
            String key=row.substring(0,colon).trim().toLowerCase(Locale.ROOT);
            if (!key.matches("[a-z0-9-]+") || headers.put(key,row.substring(colon+1).trim())!=null) throw new HttpError(400);
        }
        if (headers.containsKey("transfer-encoding")) throw new HttpError(400);
        int length=0;
        try { if (headers.containsKey("content-length")) length=Integer.parseInt(headers.get("content-length")); }
        catch (NumberFormatException error) { throw new HttpError(400); }
        if (length<0 || length>SettingsBackup.LIMIT) throw new HttpError(413);
        if (start[0].equals("POST") && !headers.getOrDefault("content-type","").toLowerCase(Locale.ROOT).startsWith("application/json")) throw new HttpError(415);
        byte[] body=new byte[length]; int offset=0, count;
        while (offset<length) { count=input.read(body,offset,length-offset); if (count<0) throw new HttpError(400); offset+=count; }
        return new Request(start[0],start[1],socket.getLocalAddress().getHostAddress()+":"+socket.getLocalPort(),socket.getInetAddress().getHostAddress(),headers,body);
    }
    private static String line(InputStream input,int limit) throws IOException {
        ByteArrayOutputStream output=new ByteArrayOutputStream(); int ch;
        while ((ch=input.read())!=-1) { if (ch=='\n') return output.toString("US-ASCII").replaceFirst("\r$",""); if (ch<32 && ch!='\r') throw new HttpError(400); if (output.size()>=limit) throw new HttpError(431); output.write(ch); }
        throw new HttpError(400);
    }
    private static void write(OutputStream output, Response response) throws IOException {
        StringBuilder head=new StringBuilder("HTTP/1.1 ").append(response.status).append(" Response\r\nContent-Type: ").append(response.type)
                .append("\r\nContent-Length: ").append(response.body.length).append("\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\n");
        for (Map.Entry<String,String> header:response.headers.entrySet()) head.append(header.getKey()).append(": ").append(header.getValue()).append("\r\n");
        head.append("\r\n"); output.write(head.toString().getBytes(StandardCharsets.US_ASCII)); output.write(response.body); output.flush();
    }
    @Override public void close() {
        closed=true; try { server.close(); } catch (IOException ignored) { }
        for (Socket socket:clients) try { socket.close(); } catch (IOException ignored) { }
        clients.clear(); workers.shutdownNow();
    }
    private static final class HttpError extends IOException { final int code; HttpError(int code) { this.code=code; } }
}
