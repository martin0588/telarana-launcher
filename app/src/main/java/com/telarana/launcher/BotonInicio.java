package com.telarana.launcher;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/** Captura el botón de inicio del mando y abre Telaraña en lugar del inicio de Google TV. */
public class BotonInicio extends AccessibilityService {

    // ------------------------------------------------ temporizador para dormir
    static BotonInicio instancia;
    static long finApagado = 0;   // hora (ms) en que se apaga; 0 = desactivado
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable aviso = () ->
            Toast.makeText(this, "😴 La tele se apagará en 1 minuto", Toast.LENGTH_LONG).show();
    private final Runnable apagar = () -> {
        finApagado = 0;
        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    };

    /** Programa el apagado dentro de 'minutos' (0 = cancelar). Devuelve false si el servicio no está activo. */
    static boolean programar(int minutos) {
        BotonInicio s = instancia;
        if (s == null) return false;
        s.h.removeCallbacks(s.apagar);
        s.h.removeCallbacks(s.aviso);
        if (minutos <= 0) { finApagado = 0; return true; }
        long ms = minutos * 60_000L;
        finApagado = System.currentTimeMillis() + ms;
        s.h.postDelayed(s.apagar, ms);
        if (ms > 60_000L) s.h.postDelayed(s.aviso, ms - 60_000L);
        return true;
    }

    @Override protected void onServiceConnected() { instancia = this; }
    @Override public void onDestroy() { if (instancia == this) instancia = null; super.onDestroy(); }

    @Override
    protected boolean onKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_HOME) return false;
        if (e.getAction() == KeyEvent.ACTION_UP) {
            Intent i = new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
        }
        return true;
    }
    /** Si aparece el inicio de Google TV, se pone Telaraña encima. */
    @Override
    public void onAccessibilityEvent(AccessibilityEvent ev) {
        if (ev.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence pkg = ev.getPackageName();
        if (pkg != null && "com.google.android.apps.tv.launcherx".contentEquals(pkg)) {
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }
    }
    @Override public void onInterrupt() { }
}
