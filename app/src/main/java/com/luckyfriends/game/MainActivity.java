package com.luckyfriends.game;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.net.wifi.WifiManager;
import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.UUID;

public class MainActivity extends Activity {
    private WebView view;
    private LanBridge lanBridge;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        view = new WebView(this);
        view.setBackgroundColor(0xFF10172B);
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.setWebViewClient(new WebViewClient());
        view.setWebChromeClient(new WebChromeClient());
        lanBridge = new LanBridge(this);
        view.addJavascriptInterface(lanBridge, "LanBridge");
        setContentView(view);
        view.loadUrl("file:///android_asset/game.html");
    }

    @Override protected void onDestroy() {
        if (lanBridge != null) lanBridge.stop();
        if (view != null) view.destroy();
        super.onDestroy();
    }

    public static class LanBridge {
        private static final int PORT = 45872;
        private final String deviceId = UUID.randomUUID().toString();
        private final Map<String, Player> players = new ConcurrentHashMap<>();
        private volatile boolean running = false;
        private volatile String activeRoom = "";
        private volatile DatagramSocket socket;
        private WifiManager.MulticastLock multicastLock;
        private final Context context;

        private static class Player {
            String id, name, color, room, game, market;
            double x, z, yaw;
            long seen;
        }

        LanBridge(Context context) { this.context = context.getApplicationContext(); }

        @JavascriptInterface public String getDeviceId() { return deviceId; }

        @JavascriptInterface public synchronized boolean startLan(String name, String color, String roomCode) {
            activeRoom = roomCode == null ? "" : roomCode.replaceAll("[^0-9]", "");
            if (activeRoom.length() != 6) return false;
            if (running) return true;
            try {
                WifiManager wifi = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
                if (wifi != null) {
                    multicastLock = wifi.createMulticastLock("LuckyFriendsLan");
                    multicastLock.setReferenceCounted(false);
                    multicastLock.acquire();
                }
                socket = new DatagramSocket(null);
                socket.setReuseAddress(true);
                socket.setBroadcast(true);
                socket.bind(new InetSocketAddress(PORT));
                running = true;
                Thread receiver = new Thread(this::receiveLoop, "LuckyFriends-LAN");
                receiver.setDaemon(true);
                receiver.start();
                return true;
            } catch (Exception e) {
                running = false;
                if (socket != null) socket.close();
                socket = null;
                if (multicastLock != null && multicastLock.isHeld()) multicastLock.release();
                return false;
            }
        }

        @JavascriptInterface public void sendState(String name, String color, double x, double z, double yaw, String room, String game, String market) {
            DatagramSocket s = socket;
            if (!running || s == null || s.isClosed()) return;
            try {
                JSONObject data = new JSONObject();
                String packetRoom = room == null ? "" : room;
                if (!activeRoom.equals(packetRoom)) return;
                data.put("app", "LuckyFriends");
                data.put("room", packetRoom);
                data.put("id", deviceId);
                data.put("name", name == null ? "Игрок" : name);
                data.put("color", color == null ? "#f2b83f" : color);
                data.put("x", x); data.put("z", z); data.put("yaw", yaw);
                data.put("game", game == null ? "" : game.substring(0, Math.min(700, game.length())));
                data.put("market", market == null ? "" : market.substring(0, Math.min(900, market.length())));
                byte[] bytes = data.toString().getBytes(StandardCharsets.UTF_8);
                DatagramPacket packet = new DatagramPacket(bytes, bytes.length,
                    InetAddress.getByName("255.255.255.255"), PORT);
                s.send(packet);
            } catch (Exception ignored) { }
        }

        private void receiveLoop() {
            byte[] buffer = new byte[2048];
            while (running) {
                try {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    socket.receive(packet);
                    JSONObject data = new JSONObject(new String(packet.getData(), packet.getOffset(),
                        packet.getLength(), StandardCharsets.UTF_8));
                    if (!"LuckyFriends".equals(data.optString("app"))) continue;
                    if (!activeRoom.equals(data.optString("room"))) continue;
                    String id = data.optString("id");
                    if (id.isEmpty() || id.equals(deviceId)) continue;
                    Player p = new Player();
                    p.id = id;
                    String safeName = data.optString("name", "Игрок").trim();
                    p.name = safeName.isEmpty() ? "Игрок" : safeName.substring(0, Math.min(14, safeName.length()));
                    String safeColor = data.optString("color", "#61a6dc");
                    p.color = safeColor.matches("^#[0-9a-fA-F]{6}$") ? safeColor : "#61a6dc";
                    p.x = Math.max(-8.8, Math.min(8.8, data.optDouble("x", 0)));
                    p.z = Math.max(-8.8, Math.min(8.8, data.optDouble("z", 0)));
                    p.yaw = data.optDouble("yaw", 0);
                    p.room = data.optString("room", "");
                    p.game = data.optString("game", "");
                    p.market = data.optString("market", "");
                    p.seen = System.currentTimeMillis();
                    players.put(id, p);
                } catch (SocketException e) {
                    if (running) continue;
                    break;
                } catch (Exception ignored) { }
            }
        }

        @JavascriptInterface public String getPlayers() {
            JSONArray result = new JSONArray();
            long now = System.currentTimeMillis();
            for (Player p : players.values()) {
                if (now - p.seen > 5000) { players.remove(p.id); continue; }
                JSONObject item = new JSONObject();
                try {
                    item.put("id", p.id); item.put("name", p.name);
                    item.put("color", p.color); item.put("x", p.x); item.put("z", p.z); item.put("yaw", p.yaw);
                    item.put("room", p.room); item.put("game", p.game); item.put("market", p.market);
                    result.put(item);
                } catch (Exception ignored) { }
            }
            return result.toString();
        }

        @JavascriptInterface public synchronized void stop() {
            running = false;
            if (socket != null) socket.close();
            socket = null;
            players.clear();
            if (multicastLock != null && multicastLock.isHeld()) multicastLock.release();
            multicastLock = null;
        }
    }
}
