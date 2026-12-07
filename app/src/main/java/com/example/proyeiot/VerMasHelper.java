package com.example.proyeiot;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

public class VerMasHelper {

    // Deja visibles solo las primeras "maxVisibles" filas del contenedor
    // y añade debajo un botón "Ver más" / "Ver menos".
    public static void aplicar(Context ctx, LinearLayout cont, int maxVisibles) {
        final int total = cont.getChildCount();
        if (total <= maxVisibles) return;   // pocas filas: no hace falta

        for (int i = maxVisibles; i < total; i++) {
            cont.getChildAt(i).setVisibility(View.GONE);
        }

        final String textoMas = "Ver más (" + (total - maxVisibles) + ")";

        TextView btn = new TextView(ctx);
        int p = (int) (14 * ctx.getResources().getDisplayMetrics().density);
        btn.setPadding(p, p, p, p);
        btn.setGravity(Gravity.CENTER);
        btn.setText(textoMas);
        btn.setTextSize(15);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setTextColor(ctx.getColor(R.color.texto_cajas));
        btn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        final boolean[] expandido = {false};
        btn.setOnClickListener(v -> {
            expandido[0] = !expandido[0];
            for (int i = maxVisibles; i < total; i++) {
                cont.getChildAt(i).setVisibility(expandido[0] ? View.VISIBLE : View.GONE);
            }
            btn.setText(expandido[0] ? "Ver menos" : textoMas);
        });

        cont.addView(btn);
    }
}