package com.fatkey.proxyshare.proxy;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Proxy HTTP/HTTPS, sans dépendance Android. */
public class ProxyServer {
    private final int port;
    private final String expectedAuth; // null = pas d'authentification
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final Semaphore slots = new Semaphore(128);
    private final Set<Socket> sockets = Collections.newSetFromMap(new ConcurrentHashMap<Socket, Boolean>());
    private final Map<String, Integer> clients = new HashMap<>();
    private ServerSocket server;
    private volatile boolean running;

    public ProxyServer(int port, String expectedAuth) {
        this.port = port;
        this.expectedAuth = expectedAuth;
    }

    public void start() throws IOException {
        server = new ServerSocket();
        server.setReuseAddress(true);
        server.bind(new InetSocketAddress(port));
        running = true;
        pool.execute(() -> {
            while (running) {
                try {
                    Socket c = server.accept();
                    InetAddress a = c.getInetAddress();
                    boolean local = a.isSiteLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress();
                    if (!local || !slots.tryAcquire()) { close(c); continue; }
                    pool.execute(() -> handle(c));
                } catch (IOException | RejectedExecutionException e) {
                    if (!running) break;
                }
            }
        });
    }

    public void stop() {
        running = false;
        close(server);
        for (Socket s : sockets) close(s);
        pool.shutdownNow();
    }

    public boolean isRunning() { return running; }

    /** Nombre d'appareils distincts ayant une connexion ouverte. */
    public synchronized int deviceCount() { return clients.size(); }

    private synchronized void track(String ip, int delta) {
        Integer old = clients.get(ip);
        int n = (old == null ? 0 : old) + delta;
        if (n > 0) clients.put(ip, n); else clients.remove(ip);
    }

    private void handle(Socket client) {
        String ip = client.getInetAddress().getHostAddress();
        boolean counted = false;
        Socket target = null;
        sockets.add(client);
        try {
            client.setSoTimeout(30000);
            InputStream in = client.getInputStream();
            OutputStream out = client.getOutputStream();
            String[] first = readLine(in).split(" ");
            if (first.length < 3) return;
            List<String> headers = new ArrayList<>();
            String auth = null, line;
            while (!(line = readLine(in)).isEmpty()) {
                String low = line.toLowerCase(Locale.ROOT);
                if (low.startsWith("proxy-authorization:")) auth = line.substring(20).trim();
                else if (!low.startsWith("proxy-connection:") && !low.startsWith("connection:")) headers.add(line);
                if (headers.size() > 100) return;
            }
            if (expectedAuth != null && !expectedAuth.equals(auth)) {
                send(out, "HTTP/1.1 407 Proxy Authentication Required\r\n"
                        + "Proxy-Authenticate: Basic realm=\"ProxyShare\"\r\n"
                        + "Content-Length: 0\r\nConnection: close\r\n\r\n");
                return;
            }
            track(ip, 1);
            counted = true;
            boolean tunnel = first[0].equals("CONNECT");
            URI uri = new URI(tunnel ? "https://" + first[1] : first[1]);
            if (uri.getHost() == null) return;
            int p = uri.getPort() != -1 ? uri.getPort() : (tunnel ? 443 : 80);
            target = new Socket();
            sockets.add(target);
            target.connect(new InetSocketAddress(uri.getHost(), p), 10000);
            if (tunnel) {
                send(out, "HTTP/1.1 200 Connection Established\r\n\r\n");
            } else {
                String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
                if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
                StringBuilder req = new StringBuilder(first[0] + " " + path + " " + first[2] + "\r\n");
                for (String h : headers) req.append(h).append("\r\n");
                send(target.getOutputStream(), req.append("Connection: close\r\n\r\n").toString());
            }
            client.setSoTimeout(300000);
            target.setSoTimeout(300000);
            Socket t = target;
            pool.execute(() -> pipe(client, t));
            pipe(t, client);
        } catch (IOException | URISyntaxException | RuntimeException e) {
            // connexion abandonnée ou requête invalide
        } finally {
            close(client);
            close(target);
            sockets.remove(client);
            if (target != null) sockets.remove(target);
            if (counted) track(ip, -1);
            slots.release();
        }
    }

    private static void pipe(Socket from, Socket to) {
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) { out.write(buf, 0, n); out.flush(); }
        } catch (IOException ignored) {
        } finally {
            close(from);
            close(to);
        }
    }

    private static void send(OutputStream out, String s) throws IOException {
        out.write(s.getBytes("ISO-8859-1"));
        out.flush();
    }

    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1 && c != '\n') {
            if (c != '\r') sb.append((char) c);
            if (sb.length() > 8192) throw new IOException("ligne trop longue");
        }
        return sb.toString();
    }

    private static void close(Closeable c) {
        try { if (c != null) c.close(); } catch (IOException ignored) { }
    }
}
