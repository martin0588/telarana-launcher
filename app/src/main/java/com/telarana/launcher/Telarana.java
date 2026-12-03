package com.telarana.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Telaraña decorativa en la esquina superior izquierda. */
public class Telarana extends View {
    private final Paint pincel = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Telarana(Context c, int color) {
        super(c);
        pincel.setStyle(Paint.Style.STROKE);
        pincel.setStrokeWidth(2f);
        pincel.setColor(Color.argb(70, Color.red(color), Color.green(color), Color.blue(color)));
    }

    @Override
    protected void onDraw(Canvas c) {
        float r = Math.min(getWidth(), getHeight()) * 0.55f;
        int rayos = 8;
        double inicio = 0, fin = Math.PI / 2;
        // rayos
        for (int i = 0; i <= rayos; i++) {
            double a = inicio + (fin - inicio) * i / rayos;
            c.drawLine(0, 0, (float) (Math.cos(a) * r), (float) (Math.sin(a) * r), pincel);
        }
        // hilos en espiral, ligeramente curvados hacia dentro
        for (int k = 1; k <= 7; k++) {
            float d = r * k / 7.5f;
            Path p = new Path();
            for (int i = 0; i <= rayos; i++) {
                double a = inicio + (fin - inicio) * i / rayos;
                float x = (float) (Math.cos(a) * d), y = (float) (Math.sin(a) * d);
                if (i == 0) p.moveTo(x, y);
                else {
                    double am = inicio + (fin - inicio) * (i - 0.5) / rayos;
                    float dm = d * 0.9f;
                    p.quadTo((float) (Math.cos(am) * dm), (float) (Math.sin(am) * dm), x, y);
                }
            }
            c.drawPath(p, pincel);
        }
    }
}
