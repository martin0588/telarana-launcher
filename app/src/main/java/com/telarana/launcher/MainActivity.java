package com.telarana.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Telaraña: launcher propio para Android TV.
 * Toda la personalización vive en config.json (carpeta de archivos externa de la app),
 * y se vuelve a leer cada vez que se muestra la pantalla de inicio.
 */
public class MainActivity extends Activity {

    static class App {
        String pkg, nombre;
        Intent lanzar;
        Drawable banner, icono;
    }

    private JSONObject config;
    private int acento;
    private long configModificado = -1;

    // ---------------------------------------------------------------- ciclo de vida

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
    }

    @Override
    protected void onResume() {
        super.onResume();
        File f = archivoConfig();
        long mod = f.exists() ? f.lastModified() : 0;
        String firma = firmaApps();
        if (config == null || mod != configModificado || necesitaRefrescar || !firma.equals(firmaAnterior)) {
            configModificado = mod;
            firmaAnterior = firma;
            necesitaRefrescar = false;
            cargarConfig();
            construir();
        }
        iniciarRotacion();
        reloj.removeCallbacks(tic);
        reloj.post(tic);
    }

    private boolean necesitaRefrescar = false;
    private String firmaAnterior = "";

    /** Lista ordenada de apps instaladas: si cambia (instalar/desinstalar), se reconstruye la pantalla. */
    private String firmaApps() {
        List<String> pkgs = new ArrayList<>();
        PackageManager pm = getPackageManager();
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER})
            for (ResolveInfo ri : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0))
                pkgs.add(ri.activityInfo.packageName);
        Collections.sort(pkgs);
        return String.join(",", pkgs);
    }

    // ---------------------------------------------------------------- fondo rotativo

    private final android.os.Handler reloj = new android.os.Handler(android.os.Looper.getMainLooper());
    private ImageView[] capasFondo;
    private int capaActual = 0;
    private final List<File> fondos = new ArrayList<>();
    private int indiceFondo = 0;

    private final Runnable cambiarFondo = new Runnable() {
        @Override public void run() {
            if (capasFondo != null && !fondos.isEmpty()) {
                File f = fondos.get(indiceFondo++ % fondos.size());
                Bitmap b = decodificar(f);
                if (b != null) {
                    ImageView entra = capasFondo[1 - capaActual], sale = capasFondo[capaActual];
                    entra.setImageBitmap(b);
                    entra.animate().alpha(1f).setDuration(1500).start();
                    sale.animate().alpha(0f).setDuration(1500).start();
                    capaActual = 1 - capaActual;
                }
            }
            reloj.postDelayed(this, Math.max(5, config.optInt("segundosFondo", 30)) * 1000L);
        }
    };

    private void iniciarRotacion() {
        reloj.removeCallbacks(cambiarFondo);
        fondos.clear();
        if (!config.optBoolean("fondoRotativo", true)) return;
        File dir = new File(archivoConfig().getParentFile(), "salvapantallas");
        File[] fs = dir.listFiles((d, n) -> n.matches("(?i).+\\.(jpe?g|png|webp)"));
        if (fs == null || fs.length == 0) return;
        fondos.addAll(java.util.Arrays.asList(fs));
        Collections.shuffle(fondos);
        reloj.postDelayed(cambiarFondo, Math.max(5, config.optInt("segundosFondo", 30)) * 1000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        reloj.removeCallbacks(cambiarFondo);
        reloj.removeCallbacks(tic);
    }

    private Bitmap decodificar(File f) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int e = 1;
            while (o.outWidth / (e * 2) >= 1920) e *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = e;
            return BitmapFactory.decodeFile(f.getPath(), o2);
        } catch (Exception ex) { return null; }
    }

    @Override
    public void onBackPressed() { /* en el inicio, Atrás no hace nada */ }

    // ---------------------------------------------------------------- configuración

    private File archivoConfig() {
        File dir = getExternalFilesDir(null);
        if (dir == null) dir = getFilesDir();
        return new File(dir, "config.json");
    }

    private void cargarConfig() {
        try {
            File f = archivoConfig();
            if (f.exists()) {
                byte[] datos = new byte[(int) f.length()];
                try (FileInputStream in = new FileInputStream(f)) { in.read(datos); }
                config = new JSONObject(new String(datos, StandardCharsets.UTF_8));
            } else {
                config = new JSONObject();
            }
        } catch (Exception e) {
            Toast.makeText(this, "config.json con errores: " + e.getMessage(), Toast.LENGTH_LONG).show();
            config = new JSONObject();
        }
        try {
            if (!config.has("titulo")) config.put("titulo", "Telaraña");
            if (!config.has("acento")) config.put("acento", "#D91E2A");
            if (!config.has("fondo")) config.put("fondo", "fondo.jpg");
            if (!config.has("fondoRotativo")) config.put("fondoRotativo", true);
            if (!config.has("segundosFondo")) config.put("segundosFondo", 30);
            if (!config.has("oscurecer")) config.put("oscurecer", 0.45);
            if (!config.has("favoritas")) config.put("favoritas", new JSONArray());
            if (!config.has("ocultas")) config.put("ocultas", new JSONArray());
            if (!config.has("columnas")) config.put("columnas", 6);
            acento = Color.parseColor(config.getString("acento"));
        } catch (Exception e) {
            acento = Color.parseColor("#D91E2A");
        }
        if (!archivoConfig().exists()) guardarConfig();
    }

    private void guardarConfig() {
        try (FileOutputStream out = new FileOutputStream(archivoConfig())) {
            out.write(config.toString(2).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
        configModificado = archivoConfig().lastModified();
    }

    private List<String> lista(String clave) {
        List<String> r = new ArrayList<>();
        JSONArray a = config.optJSONArray(clave);
        if (a != null) for (int i = 0; i < a.length(); i++) r.add(a.optString(i));
        return r;
    }

    private void ponerLista(String clave, List<String> valores) {
        try { config.put(clave, new JSONArray(valores)); } catch (Exception ignored) { }
        guardarConfig();
    }

    // ---------------------------------------------------------------- apps

    private Map<String, App> cargarApps() {
        PackageManager pm = getPackageManager();
        Map<String, App> apps = new LinkedHashMap<>();
        String[] categorias = {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER};
        for (String cat : categorias) {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat);
            for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || apps.containsKey(pkg)) continue;
                App a = new App();
                a.pkg = pkg;
                a.nombre = String.valueOf(ri.loadLabel(pm));
                a.lanzar = new Intent(Intent.ACTION_MAIN).addCategory(cat)
                        .setClassName(pkg, ri.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                try {
                    a.banner = ri.activityInfo.loadBanner(pm);
                    if (a.banner == null) {
                        ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                        a.banner = ai.loadBanner(pm);
                    }
                } catch (Exception ignored) { }
                a.icono = ri.loadIcon(pm);
                apps.put(pkg, a);
            }
        }
        return apps;
    }

    // ---------------------------------------------------------------- interfaz

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private void construir() {
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(Color.parseColor("#0B1440"));

        // Fondo
        ImageView fondo = new ImageView(this);
        fondo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap bmp = cargarFondo();
        if (bmp != null) fondo.setImageBitmap(bmp);
        raiz.addView(fondo, new FrameLayout.LayoutParams(-1, -1));
        ImageView fondo2 = new ImageView(this);
        fondo2.setScaleType(ImageView.ScaleType.CENTER_CROP);
        fondo2.setAlpha(0f);
        raiz.addView(fondo2, new FrameLayout.LayoutParams(-1, -1));
        capasFondo = new ImageView[]{fondo, fondo2};
        capaActual = 0;

        // Telaraña decorativa
        raiz.addView(new Telarana(this, acento), new FrameLayout.LayoutParams(-1, -1));

        // Degradado para que se lea el texto
        View sombra = new View(this);
        int alfa = (int) (255 * Math.max(0, Math.min(1, config.optDouble("oscurecer", 0.45))));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(alfa / 2, 0, 0, 0), Color.argb(alfa, 5, 8, 30), Color.argb(Math.min(255, alfa + 60), 5, 8, 30)});
        sombra.setBackground(g);
        raiz.addView(sombra, new FrameLayout.LayoutParams(-1, -1));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(48), dp(28), dp(48), dp(40));
        scroll.addView(col);
        raiz.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        col.addView(cabecera());

        Map<String, App> apps = cargarApps();
        List<String> ocultas = lista("ocultas");
        List<String> favs = lista("favoritas");

        List<App> favoritas = new ArrayList<>();
        for (String p : favs) if (apps.containsKey(p)) favoritas.add(apps.get(p));
        if (!favoritas.isEmpty()) {
            col.addView(titulo("★  Favoritas"));
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setClipToPadding(false);
            LinearLayout fila = new LinearLayout(this);
            fila.setClipChildren(false);
            fila.setPadding(dp(12), dp(14), dp(12), dp(14));
            for (App a : favoritas) fila.addView(tarjeta(a, true));
            hs.addView(fila);
            col.addView(hs);
        }

        List<App> resto = new ArrayList<>();
        for (App a : apps.values()) if (!ocultas.contains(a.pkg) && !favs.contains(a.pkg)) resto.add(a);
        Collections.sort(resto, (x, y) -> x.nombre.compareToIgnoreCase(y.nombre));

        col.addView(titulo("🕸  Aplicaciones"));
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(Math.max(1, config.optInt("columnas", 6)));
        grid.setClipChildren(false);
        grid.setPadding(dp(12), dp(14), dp(12), dp(14));
        for (App a : resto) grid.addView(tarjeta(a, false));
        col.addView(grid);

        TextView ayuda = new TextView(this);
        ayuda.setText("Mantén pulsado OK sobre una app para añadirla o quitarla de Favoritas");
        ayuda.setTextColor(Color.argb(140, 255, 255, 255));
        ayuda.setTextSize(12);
        ayuda.setPadding(dp(12), dp(16), 0, 0);
        col.addView(ayuda);

        setContentView(raiz);
    }

    private View cabecera() {
        LinearLayout fila = new LinearLayout(this);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setPadding(dp(12), 0, dp(12), dp(10));

        TextView t = new TextView(this);
        t.setText("🕷  " + config.optString("titulo", "Telaraña"));
        t.setTextColor(Color.WHITE);
        t.setTextSize(30);
        t.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        t.setShadowLayer(12, 0, 0, acento);
        fila.addView(t, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout reloj = new LinearLayout(this);
        reloj.setOrientation(LinearLayout.VERTICAL);
        reloj.setGravity(Gravity.END);
        TextClock hora = new TextClock(this);
        hora.setFormat24Hour("HH:mm");
        hora.setFormat12Hour("h:mm a");
        hora.setTextColor(Color.WHITE);
        hora.setTextSize(34);
        hora.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        TextClock fecha = new TextClock(this);
        fecha.setFormat24Hour("EEEE d 'de' MMMM");
        fecha.setFormat12Hour("EEEE d 'de' MMMM");
        fecha.setTextColor(Color.argb(200, 255, 255, 255));
        fecha.setTextSize(14);
        reloj.addView(hora);
        reloj.addView(fecha);
        fila.addView(reloj);

        TextView ajustes = new TextView(this);
        ajustes.setText("⚙");
        ajustes.setTextSize(26);
        ajustes.setTextColor(Color.WHITE);
        ajustes.setGravity(Gravity.CENTER);
        ajustes.setFocusable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(Color.argb(60, 255, 255, 255));
        ajustes.setBackground(bg);
        ajustes.setOnFocusChangeListener((v, foco) -> {
            bg.setColor(foco ? acento : Color.argb(60, 255, 255, 255));
            v.animate().scaleX(foco ? 1.15f : 1f).scaleY(foco ? 1.15f : 1f).setDuration(150).start();
        });
        ajustes.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (Exception ignored) { }
        });
        // Botón 😴 temporizador para dormir
        botonDormir = new TextView(this);
        botonDormir.setTextSize(20);
        botonDormir.setTextColor(Color.WHITE);
        botonDormir.setGravity(Gravity.CENTER);
        botonDormir.setFocusable(true);
        botonDormir.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable bgd = new GradientDrawable();
        bgd.setCornerRadius(dp(26));
        bgd.setColor(Color.argb(60, 255, 255, 255));
        botonDormir.setBackground(bgd);
        botonDormir.setOnFocusChangeListener((v, foco) -> {
            bgd.setColor(foco ? acento : Color.argb(60, 255, 255, 255));
            v.animate().scaleX(foco ? 1.1f : 1f).scaleY(foco ? 1.1f : 1f).setDuration(150).start();
        });
        botonDormir.setOnClickListener(v -> elegirTemporizador());
        actualizarDormir();
        LinearLayout.LayoutParams lpd = new LinearLayout.LayoutParams(-2, dp(52));
        lpd.leftMargin = dp(24);
        fila.addView(botonDormir, lpd);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(52), dp(52));
        lp.leftMargin = dp(16);
        fila.addView(ajustes, lp);
        return fila;
    }

    // ---------------------------------------------------------------- temporizador para dormir

    private TextView botonDormir;
    private final Runnable tic = new Runnable() {
        @Override public void run() { actualizarDormir(); reloj.postDelayed(this, 30_000); }
    };

    private void actualizarDormir() {
        if (botonDormir == null) return;
        long fin = BotonInicio.finApagado;
        long resta = fin - System.currentTimeMillis();
        if (fin > 0 && resta > 0) botonDormir.setText("😴 " + Math.max(1, (resta + 59_999) / 60_000) + " min");
        else botonDormir.setText("😴");
    }

    private void elegirTemporizador() {
        final String[] textos = {"Desactivar", "15 minutos", "30 minutos", "45 minutos", "1 hora", "1 hora y media", "2 horas"};
        final int[] minutos = {0, 15, 30, 45, 60, 90, 120};
        new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("😴  Apagar la tele en…")
                .setItems(textos, (d, i) -> ponerTemporizador(minutos[i]))
                .show();
    }

    private void ponerTemporizador(int min) {
        if (!BotonInicio.programar(min)) {
            Toast.makeText(this, "Activa \"Telaraña: botón de inicio\" en Accesibilidad", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, min == 0 ? "Temporizador desactivado" : "😴 La tele se apagará en " + min + " min", Toast.LENGTH_SHORT).show();
        actualizarDormir();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i != null && i.hasExtra("dormirEn")) ponerTemporizador(i.getIntExtra("dormirEn", 0));
    }

    private TextView titulo(String texto) {
        TextView t = new TextView(this);
        t.setText(texto);
        t.setTextColor(Color.WHITE);
        t.setTextSize(18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(12), dp(14), 0, 0);
        return t;
    }

    private View tarjeta(App a, boolean grande) {
        // Tamaño calculado según el ancho real de la pantalla
        int util = getResources().getDisplayMetrics().widthPixels - dp(48) * 2 - dp(12) * 2;
        int cols = Math.max(1, config.optInt("columnas", 6));
        int ancho = grande ? (int) (util / 4.6f) - dp(20) : util / cols - dp(20);
        int alto = ancho * 9 / 16;

        LinearLayout cont = new LinearLayout(this);
        cont.setOrientation(LinearLayout.VERTICAL);
        cont.setClipChildren(false);

        FrameLayout carta = new FrameLayout(this);
        carta.setFocusable(true);
        carta.setClipToOutline(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(Color.argb(170, 22, 36, 95));
        bg.setStroke(dp(2), Color.argb(50, 255, 255, 255));
        carta.setBackground(bg);

        if (a.banner != null) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(a.banner);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            carta.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        } else {
            LinearLayout in = new LinearLayout(this);
            in.setOrientation(LinearLayout.VERTICAL);
            in.setGravity(Gravity.CENTER);
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(a.icono);
            in.addView(iv, new LinearLayout.LayoutParams(dp(grande ? 56 : 46), dp(grande ? 56 : 46)));
            TextView n = new TextView(this);
            n.setText(a.nombre);
            n.setTextColor(Color.WHITE);
            n.setTextSize(12);
            n.setSingleLine(true);
            n.setPadding(dp(6), dp(6), dp(6), 0);
            in.addView(n);
            carta.addView(in, new FrameLayout.LayoutParams(-1, -1));
        }

        TextView etiqueta = new TextView(this);
        etiqueta.setText(a.nombre);
        etiqueta.setTextColor(Color.WHITE);
        etiqueta.setTextSize(13);
        etiqueta.setSingleLine(true);
        etiqueta.setGravity(Gravity.CENTER);
        etiqueta.setAlpha(0f);
        etiqueta.setPadding(0, dp(10), 0, 0);

        carta.setOnFocusChangeListener((v, foco) -> {
            bg.setStroke(dp(foco ? 4 : 2), foco ? acento : Color.argb(50, 255, 255, 255));
            v.animate().scaleX(foco ? 1.12f : 1f).scaleY(foco ? 1.12f : 1f).translationZ(foco ? dp(12) : 0).setDuration(170).start();
            etiqueta.animate().alpha(foco ? 1f : 0f).setDuration(170).start();
        });
        carta.setOnClickListener(v -> {
            try { startActivity(a.lanzar); }
            catch (Exception e) { Toast.makeText(this, "No se pudo abrir " + a.nombre, Toast.LENGTH_SHORT).show(); }
        });
        carta.setOnLongClickListener(v -> { alternarFavorita(a); return true; });

        cont.addView(carta, new LinearLayout.LayoutParams(ancho, alto));
        cont.addView(etiqueta, new LinearLayout.LayoutParams(ancho, -2));

        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        ViewGroup.MarginLayoutParams m = grande ? new LinearLayout.LayoutParams(-2, -2) : glp;
        m.setMargins(dp(10), dp(6), dp(10), dp(6));
        cont.setLayoutParams(m);
        return cont;
    }

    private void alternarFavorita(App a) {
        List<String> favs = lista("favoritas");
        if (favs.contains(a.pkg)) {
            favs.remove(a.pkg);
            Toast.makeText(this, a.nombre + " quitada de Favoritas", Toast.LENGTH_SHORT).show();
        } else {
            favs.add(a.pkg);
            Toast.makeText(this, a.nombre + " añadida a Favoritas", Toast.LENGTH_SHORT).show();
        }
        ponerLista("favoritas", favs);
        construir();
    }

    private Bitmap cargarFondo() {
        String ruta = config.optString("fondo", "");
        if (ruta.isEmpty()) return null;
        File f = ruta.startsWith("/") ? new File(ruta) : new File(archivoConfig().getParentFile(), ruta);
        if (!f.exists()) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int escala = 1;
            while (o.outWidth / (escala * 2) >= 1920) escala *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = escala;
            return BitmapFactory.decodeFile(f.getPath(), o2);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_MENU) {
            necesitaRefrescar = true;
            onResume();
            return true;
        }
        return super.onKeyDown(code, e);
    }
}
