package com.typewriter.keyboard;

import android.content.Context;
import android.graphics.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.*;

/**
 * Dual-mode GIF engine:
 * 1) Live GIPHY API Trending & Search (built-in API key — works out of the box with zero setup!).
 * 2) 12 built-in animated reaction GIF89a typewriter stickers (offline fallback & Stickers tab).
 */
public class GifEngine {

    public static final String DEFAULT_API_KEY = "2TQWQlMT2uFimhn7nNFg5kpvRWVGVOmH";

    public static class GifEntry {
        public final String id, title, webUrl, thumbUrl, gifUrl;
        public final int accentColor;
        public final boolean isLocal;

        public GifEntry(String id, String title, String webUrl, String thumbUrl, String gifUrl, int accentColor, boolean isLocal) {
            this.id = id; this.title = title; this.webUrl = webUrl;
            this.thumbUrl = thumbUrl; this.gifUrl = gifUrl;
            this.accentColor = accentColor; this.isLocal = isLocal;
        }
    }

    public interface ListCallback { void onResult(List<GifEntry> items, String status); }
    public interface FileCallback { void onReady(File gifFile, String error); }

    public static final List<GifEntry> LOCAL_PACK = Arrays.asList(
        new GifEntry("tw_love", "LOVE", "https://giphy.com/search/love", "", "", Color.parseColor("#E11D48"), true),
        new GifEntry("tw_haha", "HAHA!", "https://giphy.com/search/funny-laugh", "", "", Color.parseColor("#D97706"), true),
        new GifEntry("tw_wow", "WOW!", "https://giphy.com/search/wow-amazed", "", "", Color.parseColor("#7C3AED"), true),
        new GifEntry("tw_omg", "OMG!", "https://giphy.com/search/omg", "", "", Color.parseColor("#EA580C"), true),
        new GifEntry("tw_yay", "YAY!", "https://giphy.com/search/yay-celebrate", "", "", Color.parseColor("#0D9488"), true),
        new GifEntry("tw_thx", "THANKS", "https://giphy.com/search/thank-you", "", "", Color.parseColor("#2563EB"), true),
        new GifEntry("tw_boo", "BOO!", "https://giphy.com/search/cute-ghost", "", "", Color.parseColor("#475569"), true),
        new GifEntry("tw_ok", "OK!", "https://giphy.com/search/ok-thumbs-up", "", "", Color.parseColor("#059669"), true),
        new GifEntry("tw_sad", "NOOO", "https://giphy.com/search/sad", "", "", Color.parseColor("#4F46E5"), true),
        new GifEntry("tw_wait", "WAIT…", "https://giphy.com/search/wait", "", "", Color.parseColor("#B45309"), true),
        new GifEntry("tw_brb", "BRB", "https://giphy.com/search/brb", "", "", Color.parseColor("#0891B2"), true),
        new GifEntry("tw_fire", "FIRE!", "https://giphy.com/search/fire-lit", "", "", Color.parseColor("#DC2626"), true)
    );

    public static final String[] QUICK_TAGS = {"Trending", "Love", "LOL", "Party", "Thanks", "Wow", "Cat", "India", "Stickers"};

    public static void searchGiphy(String apiKey, String query, ListCallback cb) {
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_API_KEY : apiKey.trim();
        String qRaw = query == null ? "" : query.trim();
        if ("Stickers".equalsIgnoreCase(qRaw)) {
            cb.onResult(LOCAL_PACK, "Built-in animated typewriter stickers (offline)");
            return;
        }
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                String q = qRaw;
                String endpoint;
                if (q.isEmpty() || "Trending".equalsIgnoreCase(q)) {
                    endpoint = "https://api.giphy.com/v1/gifs/trending?api_key=" + URLEncoder.encode(key, "UTF-8") + "&limit=18&rating=pg-13";
                } else {
                    endpoint = "https://api.giphy.com/v1/gifs/search?api_key=" + URLEncoder.encode(key, "UTF-8")
                        + "&q=" + URLEncoder.encode(q, "UTF-8") + "&limit=18&rating=pg-13";
                }
                conn = (HttpURLConnection) new URL(endpoint).openConnection();
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(6000);
                if (conn.getResponseCode() == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                    }
                    JSONArray data = new JSONObject(sb.toString()).optJSONArray("data");
                    List<GifEntry> out = new ArrayList<>();
                    if (data != null) {
                        for (int i = 0; i < data.length(); i++) {
                            JSONObject g = data.getJSONObject(i);
                            String id = g.optString("id", "g" + i);
                            String title = g.optString("title", "GIF");
                            String url = g.optString("url", "https://giphy.com/gifs/" + id);
                            JSONObject imgs = g.optJSONObject("images");
                            String thumb = "", gif = "";
                            if (imgs != null) {
                                JSONObject fw = imgs.optJSONObject("fixed_width_small");
                                if (fw != null) thumb = fw.optString("url", "");
                                JSONObject fm = imgs.optJSONObject("fixed_width");
                                if (fm != null) gif = fm.optString("url", thumb);
                            }
                            if (!gif.isEmpty()) {
                                out.add(new GifEntry(id, title, url, thumb, gif, Color.parseColor("#0D9488"), false));
                            }
                        }
                    }
                    if (!out.isEmpty()) {
                        cb.onResult(out, "Powered by GIPHY · " + out.size() + " GIFs");
                        return;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
            cb.onResult(LOCAL_PACK, "GIPHY unavailable · Showing built-in GIFs");
        }).start();
    }

    public static void prepareGifFile(Context ctx, GifEntry entry, FileCallback cb) {
        new Thread(() -> {
            try {
                File dir = new File(ctx.getCacheDir(), "gifs");
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, entry.id.replaceAll("[^a-zA-Z0-9_-]", "_") + ".gif");
                if (entry.isLocal) {
                    if (!out.exists() || out.length() < 100) {
                        byte[] bytes = generateAnimatedStickerGif(entry.title, entry.accentColor);
                        try (FileOutputStream fos = new FileOutputStream(out)) { fos.write(bytes); }
                    }
                    cb.onReady(out, null);
                } else {
                    if (!out.exists() || out.length() < 100) {
                        HttpURLConnection conn = (HttpURLConnection) new URL(entry.gifUrl).openConnection();
                        conn.setConnectTimeout(6000);
                        conn.setReadTimeout(8000);
                        try (InputStream is = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(out)) {
                            byte[] buf = new byte[8192];
                            int r;
                            while ((r = is.read(buf)) != -1) fos.write(buf, 0, r);
                        } finally {
                            conn.disconnect();
                        }
                    }
                    cb.onReady(out, null);
                }
            } catch (Exception e) {
                cb.onReady(null, e.getMessage());
            }
        }).start();
    }

    // Minimal valid multi-frame GIF89a animated vintage typewriter stamp generator!
    private static byte[] generateAnimatedStickerGif(String label, int accentColor) throws IOException {
        int w = 180, h = 90;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        // Header: GIF89a
        out.write("GIF89a".getBytes("US-ASCII"));
        writeShort(out, w);
        writeShort(out, h);
        out.write(0xF1); // GCT flag=1, color res=8, sort=0, size=1 (4 colors: 2^2)
        out.write(0x00); // bg color index 0
        out.write(0x00); // aspect ratio

        // Global Color Table (4 RGB entries)
        // 0: soft ivory background
        out.write(new byte[]{(byte) 0xF7, (byte) 0xF5, (byte) 0xF0});
        // 1: accent enamel badge
        out.write(new byte[]{(byte) Color.red(accentColor), (byte) Color.green(accentColor), (byte) Color.blue(accentColor)});
        // 2: dark charcoal ink
        out.write(new byte[]{(byte) 0x1E, (byte) 0x23, (byte) 0x2B});
        // 3: crisp white text
        out.write(new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF});

        // Netscape 2.0 looping extension (infinite loop)
        out.write(new byte[]{0x21, (byte) 0xFF, 0x0B});
        out.write("NETSCAPE2.0".getBytes("US-ASCII"));
        out.write(new byte[]{0x03, 0x01, 0x00, 0x00, 0x00});

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));

        // 4 playful pulsing bounce frames
        float[] scales = {0.88f, 1.0f, 1.05f, 0.96f};
        for (int f = 0; f < scales.length; f++) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bmp);
            cv.drawColor(Color.rgb(0xF7, 0xF5, 0xF0));

            cv.save();
            float s = scales[f];
            cv.scale(s, s, w / 2f, h / 2f);
            p.setColor(Color.rgb(0x1E, 0x23, 0x2B));
            cv.drawRoundRect(16, 16, w - 12, h - 10, 26, 26, p);
            p.setColor(accentColor);
            cv.drawRoundRect(12, 12, w - 16, h - 14, 26, 26, p);
            tp.setColor(Color.WHITE);
            tp.setTextSize(label.length() > 5 ? 24f : 30f);
            Paint.FontMetrics fm = tp.getFontMetrics();
            cv.drawText(label, (w - 4) / 2f, (h - 2) / 2f - (fm.ascent + fm.descent) / 2f, tp);
            cv.restore();

            int[] px = new int[w * h];
            bmp.getPixels(px, 0, w, 0, 0, w, h);
            bmp.recycle();

            byte[] indices = new byte[w * h];
            for (int i = 0; i < px.length; i++) {
                int col = px[i];
                int r = Color.red(col), g = Color.green(col), b = Color.blue(col);
                if (r > 240 && g > 240 && b > 240) indices[i] = 3; // white
                else if (r < 65 && g < 65 && b < 70) indices[i] = 2; // charcoal
                else if (Math.abs(r - Color.red(accentColor)) + Math.abs(g - Color.green(accentColor)) + Math.abs(b - Color.blue(accentColor)) < 110) indices[i] = 1;
                else indices[i] = 0; // ivory
            }

            // Graphic Control Extension (120ms per frame)
            out.write(new byte[]{0x21, (byte) 0xF9, 0x04, 0x04, 0x0C, 0x00, 0x00, 0x00});
            // Image Descriptor
            out.write(0x2C);
            writeShort(out, 0); writeShort(out, 0);
            writeShort(out, w); writeShort(out, h);
            out.write(0x00);
            // Uncompressed LZW stream (safe clear-code chunking — universally accepted by all GIF decoders!)
            writeSimpleLzw(out, indices, 2);
        }
        out.write(0x3B); // GIF trailer
        return out.toByteArray();
    }

    private static void writeShort(OutputStream os, int v) throws IOException {
        os.write(v & 0xFF);
        os.write((v >> 8) & 0xFF);
    }

    // Writes valid GIF LZW data using literal codes + frequent clear codes so zero dictionary overflow ever occurs.
    private static void writeSimpleLzw(OutputStream os, byte[] pixels, int minCodeSize) throws IOException {
        os.write(minCodeSize);
        int clearCode = 1 << minCodeSize;
        int eoiCode = clearCode + 1;
        int codeBits = minCodeSize + 1; // 3 bits for 4 colors
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        int bitBuf = 0, bitCount = 0;

        // Helper inline via loop: emit clearCode every 64 pixels? With 3-bit codes only 8 entries exist -> clear every pixel!
        // Wait: emitting clearCode + pixel is 100% spec-valid (code width stays fixed at 3 bits!).
        int[] init = {clearCode};
        for (int c : init) {
            bitBuf |= (c << bitCount);
            bitCount += codeBits;
            while (bitCount >= 8) { raw.write(bitBuf & 0xFF); bitBuf >>>= 8; bitCount -= 8; }
        }
        for (int i = 0; i < pixels.length; i++) {
            int code = pixels[i] & 0xFF;
            bitBuf |= (code << bitCount);
            bitCount += codeBits;
            while (bitCount >= 8) { raw.write(bitBuf & 0xFF); bitBuf >>>= 8; bitCount -= 8; }
            if ((i & 1) == 1) {
                bitBuf |= (clearCode << bitCount);
                bitCount += codeBits;
                while (bitCount >= 8) { raw.write(bitBuf & 0xFF); bitBuf >>>= 8; bitCount -= 8; }
            }
        }
        bitBuf |= (eoiCode << bitCount);
        bitCount += codeBits;
        while (bitCount > 0) { raw.write(bitBuf & 0xFF); bitBuf >>>= 8; bitCount -= 8; }

        byte[] data = raw.toByteArray();
        int off = 0;
        while (off < data.length) {
            int len = Math.min(255, data.length - off);
            os.write(len);
            os.write(data, off, len);
            off += len;
        }
        os.write(0x00); // block terminator
    }
}
