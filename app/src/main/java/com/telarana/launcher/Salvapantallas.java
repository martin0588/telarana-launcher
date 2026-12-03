package com.telarana.launcher;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Salvapantallas de Spider-Man: pasa las imágenes de la carpeta "salvapantallas"
 * con fundido y un zoom lento (efecto Ken Burns), y la hora en una esquina.
 */
public class Salvapantallas extends DreamService {
    private static final long DURACION = 12000;   // ms por imagen
    private static final long FUNDIDO = 1800;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<File> imagenes = new ArrayList<>();
    private ImageView[] capas;
    private int actual = 0, indice = 0;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(true);

        File dir = new File(getExternalFilesDir(null), "salvapantallas");
        File[] fs = dir.listFiles((d, n) -> n.matches("(?i).+\\.(jpe?g|png|webp)"));
        if (fs != null) imagenes.addAll(Arrays.asList(fs));
        Collections.shuffle(imagenes);

        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(Color.BLACK);
        capas = new ImageView[]{new ImageView(this), new ImageView(this)};
        for (ImageView iv : capas) {
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setAlpha(0f);
            raiz.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        }

        // Sombra inferior y reloj
        View sombra = new View(this);
        sombra.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{Color.argb(170, 0, 0, 0), Color.TRANSPARENT}));
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, dpx(260), Gravity.BOTTOM);
        raiz.addView(sombra, sp);

        LinearLayout reloj = new LinearLayout(this);
        reloj.setOrientation(LinearLayout.VERTICAL);
        reloj.setGravity(Gravity.END);
        TextClock hora = new TextClock(this);
        hora.setFormat24Hour("HH:mm");
        hora.setFormat12Hour("h:mm");
        hora.setTextSize(64);
        hora.setTextColor(Color.WHITE);
        hora.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        hora.setShadowLayer(18, 0, 0, Color.parseColor("#D91E2A"));
        TextClock fecha = new TextClock(this);
        fecha.setFormat24Hour("EEEE d 'de' MMMM");
        fecha.setFormat12Hour("EEEE d 'de' MMMM");
        fecha.setTextSize(18);
        fecha.setTextColor(Color.argb(220, 255, 255, 255));
        reloj.addView(hora);
        reloj.addView(fecha);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        rp.setMargins(0, 0, dpx(56), dpx(40));
        raiz.addView(reloj, rp);

        setContentView(raiz);
    }

    private int dpx(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        siguiente();
    }

    @Override
    public void onDreamingStopped() {
        h.removeCallbacksAndMessages(null);
        super.onDreamingStopped();
    }

    private void siguiente() {
        if (imagenes.isEmpty()) return;
        File f = imagenes.get(indice % imagenes.size());
        indice++;
        Bitmap b = cargar(f);
        ImageView entra = capas[1 - actual], sale = capas[actual];
        if (b != null) {
            entra.setImageBitmap(b);
            // Zoom lento alterno: acercar o alejar, con un pequeño desplazamiento
            boolean acercar = indice % 2 == 0;
            float desde = acercar ? 1.0f : 1.15f, hasta = acercar ? 1.15f : 1.0f;
            float dx = (indice % 3 - 1) * 40f;
            entra.setScaleX(desde); entra.setScaleY(desde); entra.setTranslationX(-dx);
            entra.animate().alpha(1f).setDuration(FUNDIDO).start();
            entra.animate().scaleX(hasta).scaleY(hasta).translationX(dx)
                    .setDuration(DURACION + FUNDIDO).setInterpolator(new android.view.animation.LinearInterpolator()).start();
            sale.animate().alpha(0f).setDuration(FUNDIDO).start();
            actual = 1 - actual;
        }
        h.postDelayed(this::siguiente, DURACION);
    }

    private Bitmap cargar(File f) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int s = 1;
            while (o.outWidth / (s * 2) >= 1920) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            return BitmapFactory.decodeFile(f.getPath(), o2);
        } catch (Exception e) {
            return null;
        }
    }
}
