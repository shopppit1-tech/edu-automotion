package id.my.eduautomotion;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.InputType;
import android.view.Gravity;
import android.view.Surface;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    static final int PUTIH = Color.WHITE;

    // Pilihan tema: nama, gelap, utama, aksen, aksenMuda, pucat, panel, tombolKedua
    static class Tema {
        final String nama; final int gelap, utama, aksen, aksenMuda, pucat, panel, kedua1, kedua2;
        Tema(String n,int g,int u,int a,int am,int pc,int pn,int k1,int k2){
            nama=n;gelap=g;utama=u;aksen=a;aksenMuda=am;pucat=pc;panel=pn;kedua1=k1;kedua2=k2;
        }
    }
    static final Tema[] DAFTAR_TEMA = {
        new Tema("Unggu Merah Muda", Color.rgb(42,10,62), Color.rgb(123,31,162), Color.rgb(233,30,99),
                Color.rgb(255,143,199), Color.rgb(255,209,232), Color.rgb(58,16,88), Color.rgb(90,30,120), Color.rgb(150,40,110)),
        new Tema("Biru Laut", Color.rgb(4,32,64), Color.rgb(2,96,168), Color.rgb(0,176,216),
                Color.rgb(110,220,255), Color.rgb(200,240,255), Color.rgb(6,48,92), Color.rgb(8,80,140), Color.rgb(0,140,190)),
        new Tema("Hijau Zamrud", Color.rgb(4,44,34), Color.rgb(0,128,88), Color.rgb(0,200,140),
                Color.rgb(120,255,200), Color.rgb(205,255,232), Color.rgb(6,64,48), Color.rgb(0,100,72), Color.rgb(0,160,110)),
        new Tema("Oranye Senja", Color.rgb(62,22,4), Color.rgb(200,80,10), Color.rgb(255,140,0),
                Color.rgb(255,190,110), Color.rgb(255,230,200), Color.rgb(88,36,8), Color.rgb(160,64,10), Color.rgb(220,110,10)),
        new Tema("Merah Berani", Color.rgb(64,6,12), Color.rgb(180,16,32), Color.rgb(255,60,60),
                Color.rgb(255,150,150), Color.rgb(255,215,215), Color.rgb(92,10,18), Color.rgb(140,20,36), Color.rgb(210,40,50)),
        new Tema("Hitam Emas", Color.rgb(12,12,14), Color.rgb(60,52,30), Color.rgb(212,175,55),
                Color.rgb(255,220,120), Color.rgb(255,244,205), Color.rgb(28,26,22), Color.rgb(70,60,34), Color.rgb(150,120,40)),
    };
    Tema tema = DAFTAR_TEMA[0];

    EditText kolomKey, kolomJudul;
    TextView status, naskahView;
    Button tombolBuat, tombolPutar, tombolBagikan;
    SharedPreferences prefs;
    TextToSpeech tts;
    volatile boolean ttsSiap = false;
    Uri videoUri = null;
    String judulVideo = "";

    static class Adegan {
        String heading = "", big = "", text = "";
        float durasi = 6f;
        short[] pcm = null; // mono 44100
    }
    final List<Adegan> adeganList = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("edu_automotion", MODE_PRIVATE);
        tema = DAFTAR_TEMA[Math.max(0, Math.min(DAFTAR_TEMA.length - 1, prefs.getInt("tema", 0)))];
        tts = new TextToSpeech(this, s -> {
            if (s == TextToSpeech.SUCCESS) {
                int r = tts.setLanguage(new Locale("id", "ID"));
                ttsSiap = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
                if (!ttsSiap) tts.setLanguage(Locale.getDefault());
                ttsSiap = true;
            }
        });

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);
        root.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{tema.gelap, tema.utama, tema.aksen}));
        scroll.addView(root);

        TextView judul = teks("Edu Automotion", 30, PUTIH, true);
        root.addView(judul);
        root.addView(teks("Tempel API key Gemini, ketik judul, jadi video edukasi vertikal.", 15, tema.pucat, false));

        root.addView(label("Pilihan tema"));
        for (int i = 0; i < DAFTAR_TEMA.length; i += 3) {
            LinearLayout barisTema = new LinearLayout(this);
            barisTema.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 3, DAFTAR_TEMA.length); j++) {
                final int idxTema = j;
                Tema t = DAFTAR_TEMA[j];
                Button btnTema = new Button(this);
                btnTema.setText((t == tema ? "\u2713 " : "") + t.nama);
                btnTema.setTextSize(12);
                btnTema.setTextColor(PUTIH);
                btnTema.setTypeface(Typeface.DEFAULT_BOLD);
                android.graphics.drawable.GradientDrawable bgTema = new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{t.utama, t.aksen});
                bgTema.setCornerRadius(dp(14));
                if (t == tema) bgTema.setStroke(dp(3), PUTIH);
                btnTema.setBackground(bgTema);
                btnTema.setPadding(dp(4), dp(10), dp(4), dp(10));
                btnTema.setOnClickListener(v -> {
                    prefs.edit().putInt("tema", idxTema).apply();
                    recreate();
                });
                barisTema.addView(btnTema, bobot());
            }
            root.addView(barisTema);
        }
        root.addView(teks("Tema terpilih: " + tema.nama + " (tampilan aplikasi dan video hasil).", 12, tema.pucat, false));

        root.addView(label("API key Gemini"));
        kolomKey = new EditText(this);
        kolomKey.setHint("Tempel API key Gemini di sini");
        kolomKey.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        kolomKey.setText(prefs.getString("gemini_key", ""));
        gayaKolom(kolomKey);
        root.addView(kolomKey);
        root.addView(teks("Key hanya tersimpan di HP ini dan hanya dikirim ke Google Gemini API.", 12, tema.pucat, false));

        LinearLayout barisKey = new LinearLayout(this);
        barisKey.setOrientation(LinearLayout.HORIZONTAL);
        Button simpan = tombol("Simpan Key", false);
        simpan.setOnClickListener(v -> {
            prefs.edit().putString("gemini_key", kolomKey.getText().toString().trim()).apply();
            toast("API key tersimpan di HP ini");
        });
        Button hapus = tombol("Hapus Key", false);
        hapus.setOnClickListener(v -> {
            kolomKey.setText("");
            prefs.edit().remove("gemini_key").apply();
            toast("API key dihapus dari HP ini");
        });
        barisKey.addView(simpan, bobot());
        barisKey.addView(hapus, bobot());
        root.addView(barisKey);

        root.addView(label("Judul / topik video"));
        kolomJudul = new EditText(this);
        kolomJudul.setHint("Contoh: kenapa bumi berputar");
        gayaKolom(kolomJudul);
        root.addView(kolomJudul);

        tombolBuat = tombol("Buat Video", true);
        tombolBuat.setOnClickListener(v -> buatVideo());
        root.addView(tombolBuat);

        status = teks("", 14, tema.pucat, false);
        root.addView(status);

        LinearLayout barisHasil = new LinearLayout(this);
        barisHasil.setOrientation(LinearLayout.HORIZONTAL);
        tombolPutar = tombol("Putar", false);
        tombolPutar.setEnabled(false);
        tombolPutar.setOnClickListener(v -> {
            if (videoUri == null) return;
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(videoUri, "video/mp4");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        });
        tombolBagikan = tombol("Bagikan", false);
        tombolBagikan.setEnabled(false);
        tombolBagikan.setOnClickListener(v -> {
            if (videoUri == null) return;
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("video/mp4");
            i.putExtra(Intent.EXTRA_STREAM, videoUri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Bagikan video"));
        });
        barisHasil.addView(tombolPutar, bobot());
        barisHasil.addView(tombolBagikan, bobot());
        root.addView(barisHasil);

        root.addView(label("Naskah dari Gemini"));
        naskahView = teks("Belum ada naskah. Tempel API key, ketik judul, tekan Buat Video.", 15, PUTIH, false);
        root.addView(naskahView);

        setContentView(scroll);
    }

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    LinearLayout.LayoutParams bobot() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(dp(4), dp(6), dp(4), dp(6));
        return p;
    }
    TextView teks(String s, int sp, int warna, boolean tebal) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(warna);
        if (tebal) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }
    TextView label(String s) {
        TextView t = teks(s, 16, tema.aksenMuda, true);
        t.setPadding(0, dp(16), 0, dp(2));
        return t;
    }
    void gayaKolom(EditText e) {
        e.setTextColor(PUTIH);
        e.setHintTextColor(tema.pucat);
        e.setTextSize(16);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(Color.argb(90, 255, 255, 255));
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(2), tema.aksen);
        e.setBackground(bg);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, dp(4), 0, dp(4));
        e.setLayoutParams(p);
    }
    Button tombol(String s, boolean utama) {
        Button btn = new Button(this);
        btn.setText(s); btn.setTextSize(16); btn.setTextColor(PUTIH);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                utama ? new int[]{tema.utama, tema.aksen} : new int[]{tema.kedua1, tema.kedua2});
        bg.setCornerRadius(dp(16));
        btn.setBackground(bg);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, dp(8), 0, dp(8));
        btn.setLayoutParams(p);
        btn.setPadding(dp(10), dp(12), dp(10), dp(12));
        return btn;
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    void setStatus(String s) { runOnUiThread(() -> status.setText(s)); }

    void buatVideo() {
        String key = kolomKey.getText().toString().trim();
        String judul = kolomJudul.getText().toString().trim();
        if (key.isEmpty()) { toast("Tempel API key Gemini dulu"); return; }
        if (judul.isEmpty()) { toast("Ketik judul/topik dulu"); return; }
        prefs.edit().putString("gemini_key", key).apply();
        judulVideo = judul;
        tombolBuat.setEnabled(false);
        tombolPutar.setEnabled(false);
        tombolBagikan.setEnabled(false);
        new Thread(() -> {
            try {
                setStatus("Gemini menulis naskah...");
                List<Adegan> hasil = mintaNaskahGemini(key, judul);
                synchronized (adeganList) { adeganList.clear(); adeganList.addAll(hasil); }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < hasil.size(); i++) {
                    Adegan a = hasil.get(i);
                    sb.append(String.format(Locale.US, "%02d. %s", i + 1, a.heading));
                    if (!a.big.isEmpty()) sb.append("  [").append(a.big).append("]");
                    sb.append("\n").append(a.text).append("\n\n");
                }
                runOnUiThread(() -> naskahView.setText(sb.toString().trim()));
                setStatus("Naskah jadi " + hasil.size() + " adegan. Membuat suara...");
                buatSuara(hasil);
                setStatus("Me-render video vertikal 1080x1920...");
                File mp4 = renderVideo(hasil, judul);
                Uri uri = simpanKeGaleri(mp4, judul);
                videoUri = uri;
                setStatus("Selesai. Video tersimpan di galeri (Movies/EduAutomotion).");
                runOnUiThread(() -> {
                    tombolBuat.setEnabled(true);
                    tombolPutar.setEnabled(true);
                    tombolBagikan.setEnabled(true);
                    toast("Video selesai, tersimpan di galeri");
                });
            } catch (Exception e) {
                setStatus("Gagal: " + e.getMessage());
                runOnUiThread(() -> tombolBuat.setEnabled(true));
            }
        }).start();
    }

    List<Adegan> mintaNaskahGemini(String key, String judul) throws Exception {
        String prompt = "Buat naskah video edukasi vertikal Bahasa Indonesia dari judul/topik: \"" + judul + "\". "
                + "Balas HANYA JSON valid tanpa markdown, bentuk: {\"title\":\"...\",\"scenes\":[{\"heading\":\"judul panel singkat\",\"big\":\"angka/kata kunci besar atau kosong\",\"text\":\"1-2 kalimat narasi\"}]}. "
                + "5-7 adegan, total 130-170 kata, struktur: hook pertanyaan, sebab, cara kerja, akibat, fakta mengejutkan, penutup menyambung hook. "
                + "Fakta harus benar, jangan mengarang. Bahasa sederhana untuk penonton umum.";
        JSONObject isi = new JSONObject();
        JSONArray parts = new JSONArray();
        parts.put(new JSONObject().put("text", prompt));
        isi.put("parts", parts);
        JSONObject body = new JSONObject();
        body.put("contents", new JSONArray().put(isi));
        body.put("generationConfig", new JSONObject()
                .put("temperature", 0.7)
                .put("responseMimeType", "application/json"));

        URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent");
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(30000);
        c.setReadTimeout(90000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("x-goog-api-key", key);
        try (OutputStream os = c.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int kode = c.getResponseCode();
        InputStream in = kode >= 200 && kode < 300 ? c.getInputStream() : c.getErrorStream();
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line; while ((line = r.readLine()) != null) sb.append(line);
        }
        if (kode < 200 || kode >= 300) {
            String pesan = sb.toString();
            try { pesan = new JSONObject(pesan).getJSONObject("error").getString("message"); } catch (Exception ignored) {}
            throw new Exception("Gemini menolak (" + kode + "): " + pesan);
        }
        JSONObject resp = new JSONObject(sb.toString());
        String teksJson = resp.getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text");
        teksJson = teksJson.trim();
        if (teksJson.startsWith("```")) {
            teksJson = teksJson.replaceAll("^```[a-zA-Z]*", "").replaceAll("```$", "").trim();
        }
        JSONObject naskah = new JSONObject(teksJson);
        JSONArray scenes = naskah.getJSONArray("scenes");
        List<Adegan> out = new ArrayList<>();
        for (int i = 0; i < scenes.length(); i++) {
            JSONObject s = scenes.getJSONObject(i);
            Adegan a = new Adegan();
            a.heading = s.optString("heading", "Adegan " + (i + 1));
            a.big = s.optString("big", "");
            a.text = s.optString("text", "");
            if (!a.text.isEmpty()) out.add(a);
        }
        if (out.isEmpty()) throw new Exception("Gemini tidak memberi adegan");
        return out;
    }

    // Suara TTS bawaan HP per adegan -> PCM mono 44100
    void buatSuara(List<Adegan> list) throws Exception {
        for (int i = 0; i < list.size(); i++) {
            Adegan a = list.get(i);
            a.durasi = Math.max(4f, a.text.split("\\s+").length / 2.3f);
            a.pcm = null;
            if (!ttsSiap) continue;
            File wav = new File(getCacheDir(), "adegan-" + i + ".wav");
            CountDownLatch latch = new CountDownLatch(1);
            final boolean[] ok = {false};
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { ok[0] = true; latch.countDown(); }
                @Override public void onError(String id) { latch.countDown(); }
            });
            Bundle params = new Bundle();
            int r = tts.synthesizeToFile(a.text, params, wav, "adegan-" + i);
            if (r == TextToSpeech.SUCCESS && latch.await(30, TimeUnit.SECONDS) && ok[0] && wav.exists()) {
                try {
                    a.pcm = bacaWavKe44100(wav);
                    if (a.pcm != null && a.pcm.length > 0) a.durasi = a.pcm.length / 44100f + 0.35f;
                } catch (Exception ignored) { a.pcm = null; }
            }
        }
    }

    short[] bacaWavKe44100(File wav) throws Exception {
        byte[] data;
        try (FileInputStream fis = new FileInputStream(wav)) {
            data = new byte[(int) wav.length()];
            int off = 0, n;
            while ((n = fis.read(data, off, data.length - off)) > 0) off += n;
        }
        // cari chunk fmt dan data
        int sampleRate = 22050, channels = 1, bits = 16, dataOff = -1, dataLen = 0;
        for (int i = 12; i + 8 <= data.length; ) {
            String id = new String(data, i, 4, StandardCharsets.US_ASCII);
            int len = le32(data, i + 4);
            if (id.equals("fmt ")) {
                channels = le16(data, i + 10);
                sampleRate = le32(data, i + 12);
                bits = le16(data, i + 22);
            } else if (id.equals("data")) {
                dataOff = i + 8; dataLen = Math.min(len, data.length - dataOff);
                break;
            }
            i += 8 + len + (len % 2);
        }
        if (dataOff < 0 || bits != 16) return null;
        int frames = dataLen / (2 * channels);
        short[] mono = new short[frames];
        for (int f = 0; f < frames; f++) {
            int sum = 0;
            for (int ch = 0; ch < channels; ch++) {
                int p = dataOff + (f * channels + ch) * 2;
                sum += (short) ((data[p] & 0xff) | (data[p + 1] << 8));
            }
            mono[f] = (short) (sum / channels);
        }
        if (sampleRate == 44100) return mono;
        int outLen = (int) ((long) frames * 44100 / sampleRate);
        short[] out = new short[outLen];
        for (int i = 0; i < outLen; i++) {
            double src = (double) i * sampleRate / 44100.0;
            int i0 = (int) src, i1 = Math.min(i0 + 1, frames - 1);
            double frac = src - i0;
            out[i] = (short) (mono[i0] * (1 - frac) + mono[i1] * frac);
        }
        return out;
    }
    static int le16(byte[] d, int o) { return (d[o] & 0xff) | ((d[o + 1] & 0xff) << 8); }
    static int le32(byte[] d, int o) {
        return (d[o] & 0xff) | ((d[o + 1] & 0xff) << 8) | ((d[o + 2] & 0xff) << 16) | ((d[o + 3] & 0xff) << 24);
    }

    // ---------- Render MP4 1080x1920: animasi ungu-pink + karaoke + AAC ----------
    static class Sampel {
        ByteBuffer data; MediaCodec.BufferInfo info; boolean video;
        Sampel(ByteBuffer d, MediaCodec.BufferInfo i, boolean v) {
            data = ByteBuffer.allocate(i.size);
            d.position(i.offset); d.limit(i.offset + i.size);
            data.put(d); data.flip();
            info = new MediaCodec.BufferInfo();
            info.set(0, i.size, i.presentationTimeUs, i.flags);
            video = v;
        }
    }

    File renderVideo(List<Adegan> list, String judul) throws Exception {
        final int W = 1080, H = 1920, FPS = 24;
        float total = 0; for (Adegan a : list) total += a.durasi;
        File out = new File(getCacheDir(), "edu-automotion-" + System.currentTimeMillis() + ".mp4");

        MediaFormat vf = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, W, H);
        vf.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        vf.setInteger(MediaFormat.KEY_BIT_RATE, 6_000_000);
        vf.setInteger(MediaFormat.KEY_FRAME_RATE, FPS);
        vf.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2);
        MediaCodec vEnc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
        vEnc.configure(vf, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        Surface inputSurface = vEnc.createInputSurface();
        vEnc.start();

        MediaFormat af = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, 44100, 1);
        af.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        af.setInteger(MediaFormat.KEY_BIT_RATE, 128_000);
        af.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
        MediaCodec aEnc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
        aEnc.configure(af, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        aEnc.start();

        MediaMuxer muxer = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        int[] track = {-1, -1};
        boolean[] muxerJalan = {false};
        List<Sampel> antre = new ArrayList<>();

        GlSurface gl = new GlSurface(inputSurface, W, H);
        Bitmap bmp = Bitmap.createBitmap(720, 1280, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        // PCM gabungan semua adegan
        int totalSampel = (int) (total * 44100);
        short[] pcmAll = new short[totalSampel];
        float t0 = 0;
        for (Adegan a : list) {
            if (a.pcm != null) {
                int off = (int) (t0 * 44100);
                System.arraycopy(a.pcm, 0, pcmAll, off, Math.min(a.pcm.length, totalSampel - off));
            }
            t0 += a.durasi;
        }

        int totalFrame = (int) (total * FPS);
        int audioPos = 0;
        boolean audioSelesai = false;
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        try {
            for (int frame = 0; frame <= totalFrame; frame++) {
                float t = frame / (float) FPS;
                gambarFrame(canvas, bmp.getWidth(), bmp.getHeight(), judul, list, t, total);
                gl.gambarBitmap(bmp, (long) (t * 1_000_000_000L));
                // masukkan audio seiring waktu video
                int targetSampel = Math.min(totalSampel, (int) ((t + 1f / FPS) * 44100));
                while (audioPos < targetSampel) {
                    int idx = aEnc.dequeueInputBuffer(5000);
                    if (idx < 0) break;
                    ByteBuffer in = aEnc.getInputBuffer(idx);
                    in.clear();
                    int maks = Math.min(in.capacity() / 2, targetSampel - audioPos);
                    for (int i = 0; i < maks; i++) in.putShort(pcmAll[audioPos + i]);
                    long pts = (long) audioPos * 1_000_000L / 44100;
                    aEnc.queueInputBuffer(idx, 0, maks * 2, pts, 0);
                    audioPos += maks;
                }
                kuras(vEnc, true, muxer, track, muxerJalan, antre, info);
                kuras(aEnc, false, muxer, track, muxerJalan, antre, info);
                if (frame % 48 == 0) setStatus("Me-render video... " + (int) (100f * frame / totalFrame) + "%");
            }
            // akhir stream
            vEnc.signalEndOfInputStream();
            while (audioPos < totalSampel) {
                int idx = aEnc.dequeueInputBuffer(10000);
                if (idx < 0) break;
                ByteBuffer in = aEnc.getInputBuffer(idx);
                in.clear();
                int maks = Math.min(in.capacity() / 2, totalSampel - audioPos);
                for (int i = 0; i < maks; i++) in.putShort(pcmAll[audioPos + i]);
                aEnc.queueInputBuffer(idx, 0, maks * 2, (long) audioPos * 1_000_000L / 44100, 0);
                audioPos += maks;
                kuras(aEnc, false, muxer, track, muxerJalan, antre, info);
            }
            int idx = aEnc.dequeueInputBuffer(10000);
            if (idx >= 0) aEnc.queueInputBuffer(idx, 0, 0, (long) total * 1_000_000L,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            audioSelesai = true;
            boolean vSelesai = false, aSelesai = false;
            long batas = System.currentTimeMillis() + 60000;
            while ((!vSelesai || !aSelesai) && System.currentTimeMillis() < batas) {
                if (!vSelesai) vSelesai = kuras(vEnc, true, muxer, track, muxerJalan, antre, info);
                if (!aSelesai) aSelesai = kuras(aEnc, false, muxer, track, muxerJalan, antre, info);
            }
        } finally {
            try { gl.tutup(); } catch (Exception ignored) {}
            try { vEnc.stop(); vEnc.release(); } catch (Exception ignored) {}
            try { aEnc.stop(); aEnc.release(); } catch (Exception ignored) {}
            if (muxerJalan[0]) { try { muxer.stop(); } catch (Exception ignored) {} }
            muxer.release();
            inputSurface.release();
        }
        if (!muxerJalan[0] || !out.exists() || out.length() < 10000) {
            throw new Exception("Render MP4 gagal di HP ini (encoder tidak menghasilkan file). Naskah tetap tampil di atas.");
        }
        return out;
    }

    // kembalikan true bila EOS tercapai
    boolean kuras(MediaCodec enc, boolean video, MediaMuxer muxer, int[] track,
                  boolean[] muxerJalan, List<Sampel> antre, MediaCodec.BufferInfo info) {
        boolean eos = false;
        while (true) {
            int idx = enc.dequeueOutputBuffer(info, 5000);
            if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) break;
            if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track[video ? 0 : 1] = muxer.addTrack(enc.getOutputFormat());
                if (track[0] >= 0 && track[1] >= 0 && !muxerJalan[0]) {
                    muxer.start();
                    muxerJalan[0] = true;
                    for (Sampel s : antre) muxer.writeSampleData(track[s.video ? 0 : 1], s.data, s.info);
                    antre.clear();
                }
                continue;
            }
            if (idx < 0) continue;
            ByteBuffer buf = enc.getOutputBuffer(idx);
            if (info.size > 0 && buf != null) {
                if (muxerJalan[0]) {
                    buf.position(info.offset); buf.limit(info.offset + info.size);
                    muxer.writeSampleData(track[video ? 0 : 1], buf, info);
                } else {
                    antre.add(new Sampel(buf, info, video));
                }
            }
            if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) eos = true;
            enc.releaseOutputBuffer(idx, false);
            if (eos) break;
        }
        return eos;
    }

    void gambarFrame(Canvas cv, int w, int h, String judul, List<Adegan> list, float t, float total) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // latar gradasi ungu -> pink
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[]{tema.gelap, tema.utama, tema.aksen}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h, p);
        p.setShader(null);
        // lingkaran/partikel bergerak
        for (int i = 0; i < 40; i++) {
            float x = (i * 173 % w) + (float) Math.sin(t * 0.7 + i) * 18;
            float y = ((i * 269) % h + t * (14 + i % 5 * 6)) % h;
            p.setColor(Color.argb(70 + (i % 4) * 35, Color.red(tema.aksenMuda), Color.green(tema.aksenMuda), Color.blue(tema.aksenMuda)));
            cv.drawCircle(x, y, 3 + i % 4 * 2, p);
        }
        // adegan aktif
        float acc = 0; int idx = list.size() - 1; float lokal = 0;
        for (int i = 0; i < list.size(); i++) {
            if (t < acc + list.get(i).durasi) { idx = i; lokal = t - acc; break; }
            acc += list.get(i).durasi;
        }
        Adegan a = list.get(idx);
        float prog = Math.min(1f, lokal / a.durasi);

        // judul
        p.setColor(PUTIH); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(44);
        gambarTeksBungkus(cv, judul.toUpperCase(Locale.US), w / 2f, 110, w - 90, 50, p, 3);

        // panel adegan memantul masuk
        float masuk = Math.min(1f, lokal / 0.45f);
        float skala = 0.92f + 0.08f * (1f - (1f - masuk) * (1f - masuk));
        float pw = (w - 90) * skala, ph = 430 * skala;
        float px = (w - pw) / 2f, py = 330 + (1 - masuk) * 60;
        p.setColor(Color.argb(215, Color.red(tema.panel), Color.green(tema.panel), Color.blue(tema.panel)));
        cv.drawRoundRect(new RectF(px, py, px + pw, py + ph), 36, 36, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5); p.setColor(tema.aksenMuda);
        cv.drawRoundRect(new RectF(px, py, px + pw, py + ph), 36, 36, p);
        p.setStyle(Paint.Style.FILL);

        p.setColor(tema.aksenMuda); p.setTextSize(34); p.setTypeface(Typeface.DEFAULT_BOLD);
        cv.drawText(String.format(Locale.US, "%02d / %02d", idx + 1, list.size()), w / 2f, py + 62, p);
        p.setColor(PUTIH); p.setTextSize(46);
        gambarTeksBungkus(cv, a.heading, w / 2f, py + 128, pw - 60, 54, p, 3);
        if (!a.big.isEmpty()) {
            p.setColor(tema.pucat); p.setTextSize(86);
            float denyut = 1f + 0.03f * (float) Math.sin(t * 4);
            p.setTextSize(86 * denyut);
            gambarTeksBungkus(cv, a.big, w / 2f, py + ph - 70, pw - 60, 96, p, 2);
        }

        // karaoke per kata
        String[] kata = a.text.split("\\s+");
        int aktif = (int) (prog * kata.length);
        p.setTextSize(40); p.setTypeface(Typeface.DEFAULT_BOLD);
        gambarKaraoke(cv, kata, aktif, w, 900, p);

        // progress bar pink
        float bw = w - 90;
        p.setColor(Color.argb(120, 255, 255, 255));
        cv.drawRoundRect(new RectF(45, h - 90, 45 + bw, h - 72), 9, 9, p);
        p.setColor(tema.aksenMuda);
        cv.drawRoundRect(new RectF(45, h - 90, 45 + bw * Math.min(1f, t / total), h - 72), 9, 9, p);
        p.setColor(tema.pucat); p.setTextSize(28); p.setTypeface(Typeface.DEFAULT);
        cv.drawText("Edu Automotion", w / 2f, h - 34, p);
    }

    void gambarTeksBungkus(Canvas cv, String teks, float cx, float y, float maksLebar,
                           float tinggiBaris, Paint p, int maksBaris) {
        List<String> baris = bungkus(teks, maksLebar, p);
        for (int i = 0; i < Math.min(baris.size(), maksBaris); i++) {
            cv.drawText(baris.get(i), cx, y + i * tinggiBaris, p);
        }
    }
    List<String> bungkus(String teks, float maksLebar, Paint p) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String kata : teks.split("\\s+")) {
            String coba = cur.length() == 0 ? kata : cur + " " + kata;
            if (p.measureText(coba) > maksLebar && cur.length() > 0) {
                out.add(cur.toString()); cur = new StringBuilder(kata);
            } else cur = new StringBuilder(coba);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }
    void gambarKaraoke(Canvas cv, String[] kata, int aktif, int w, float yAwal, Paint p) {
        float maks = w - 100;
        List<List<Integer>> baris = new ArrayList<>();
        List<Integer> cur = new ArrayList<>();
        float lebar = 0;
        for (int i = 0; i < kata.length; i++) {
            float kw = p.measureText(kata[i] + " ");
            if (lebar + kw > maks && !cur.isEmpty()) { baris.add(cur); cur = new ArrayList<>(); lebar = 0; }
            cur.add(i); lebar += kw;
        }
        if (!cur.isEmpty()) baris.add(cur);
        float y = yAwal;
        for (List<Integer> b : baris) {
            float total = 0;
            for (int i : b) total += p.measureText(kata[i] + " ");
            float x = (w - total) / 2f;
            p.setTextAlign(Paint.Align.LEFT);
            for (int i : b) {
                p.setColor(i <= aktif ? tema.aksenMuda : PUTIH);
                cv.drawText(kata[i], x, y, p);
                x += p.measureText(kata[i] + " ");
            }
            y += 54;
            if (y > 1180) break;
        }
        p.setTextAlign(Paint.Align.CENTER);
    }

    Uri simpanKeGaleri(File mp4, String judul) throws Exception {
        String nama = "EduAutomotion-" + judul.replaceAll("[^A-Za-z0-9]+", "-") + ".mp4";
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.Video.Media.DISPLAY_NAME, nama);
        cv.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        cv.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/EduAutomotion");
        cv.put(MediaStore.Video.Media.IS_PENDING, 1);
        Uri uri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new Exception("Gagal membuat file di galeri");
        try (InputStream in = new FileInputStream(mp4);
             OutputStream os = getContentResolver().openOutputStream(uri)) {
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
        }
        cv.clear();
        cv.put(MediaStore.Video.Media.IS_PENDING, 0);
        getContentResolver().update(uri, cv, null, null);
        return uri;
    }

    @Override protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }

    // ---------- EGL/GLES: bitmap -> permukaan encoder ----------
    static class GlSurface {
        EGLDisplay display; EGLContext context; EGLSurface surface;
        int program, texture;
        GlSurface(Surface target, int w, int h) {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            int[] ver = new int[2];
            EGL14.eglInitialize(display, ver, 0, ver, 1);
            int[] cfgAttr = {
                    EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    0x3142 /*EGL_RECORDABLE_ANDROID*/, 1, EGL14.EGL_NONE};
            EGLConfig[] configs = new EGLConfig[1];
            int[] num = new int[1];
            EGL14.eglChooseConfig(display, cfgAttr, 0, configs, 0, 1, num, 0);
            int[] ctxAttr = {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE};
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttr, 0);
            int[] surfAttr = {EGL14.EGL_NONE};
            surface = EGL14.eglCreateWindowSurface(display, configs[0], target, surfAttr, 0);
            EGL14.eglMakeCurrent(display, surface, surface, context);
            GLES20.glViewport(0, 0, w, h);
            String vs = "attribute vec4 aPos; attribute vec2 aTex; varying vec2 vTex;"
                    + "void main(){gl_Position=aPos; vTex=aTex;}";
            String fs = "precision mediump float; varying vec2 vTex; uniform sampler2D uTex;"
                    + "void main(){gl_FragColor=texture2D(uTex,vTex);}";
            program = buatProgram(vs, fs);
            int[] tex = new int[1];
            GLES20.glGenTextures(1, tex, 0);
            texture = tex[0];
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        }
        int buatShader(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            return s;
        }
        int buatProgram(String vs, String fs) {
            int prog = GLES20.glCreateProgram();
            GLES20.glAttachShader(prog, buatShader(GLES20.GL_VERTEX_SHADER, vs));
            GLES20.glAttachShader(prog, buatShader(GLES20.GL_FRAGMENT_SHADER, fs));
            GLES20.glLinkProgram(prog);
            return prog;
        }
        void gambarBitmap(Bitmap bmp, long ptsNs) {
            GLES20.glUseProgram(program);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
            float[] pos = {-1, -1, 1, -1, -1, 1, 1, 1};
            float[] tex = {0, 1, 1, 1, 0, 0, 1, 0};
            int aPos = GLES20.glGetAttribLocation(program, "aPos");
            int aTex = GLES20.glGetAttribLocation(program, "aTex");
            ByteBuffer pb = ByteBuffer.allocateDirect(pos.length * 4).order(java.nio.ByteOrder.nativeOrder());
            pb.asFloatBuffer().put(pos); pb.position(0);
            ByteBuffer tb = ByteBuffer.allocateDirect(tex.length * 4).order(java.nio.ByteOrder.nativeOrder());
            tb.asFloatBuffer().put(tex); tb.position(0);
            GLES20.glEnableVertexAttribArray(aPos);
            GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, pb);
            GLES20.glEnableVertexAttribArray(aTex);
            GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 0, tb);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
            EGLExt.eglPresentationTimeANDROID(display, surface, ptsNs);
            EGL14.eglSwapBuffers(display, surface);
        }
        void tutup() {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            EGL14.eglDestroySurface(display, surface);
            EGL14.eglDestroyContext(display, context);
            EGL14.eglTerminate(display);
        }
    }
}
