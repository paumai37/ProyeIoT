package com.example.proyeiot;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.widget.SeekBar;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

public class ConfigActivity extends AppCompatActivity {

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = getSharedPreferences("AjustesApp", MODE_PRIVATE);

        // Aplicar escala antes de cargar el layout
        aplicarEscalaTexto(this, prefs.getInt("paso_fuente", 1));

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_config);

        SeekBar seekBar = findViewById(R.id.seekBar);
        int pasoGuardado = prefs.getInt("paso_fuente", 1); // 1 = Normal por defecto
        seekBar.setProgress(pasoGuardado);

        //La barra del tamaño de fuente
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    prefs.edit().putInt("paso_fuente", progress).apply();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                //Recarga soles cuan soltes el dit per a no anar de uno en uno
                recreate();
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                startActivity(new Intent(ConfigActivity.this, AjustesActivity.class));
                overridePendingTransition(0, 0);
                finish();
            }
        });
    }

    // Ajusta la escala del texto de Android según el paso del SeekBar
    public static void aplicarEscalaTexto(Context context, int paso) {
        float escala;
        switch (paso) {
            case 0: escala = 0.85f; break; // Pequeño (-2sp)
            case 2: escala = 1.15f; break; // Grande (+2sp)
            case 3: escala = 1.30f; break; // Muy grande (+4sp)
            case 1:
            default: escala = 1.00f; break; // Normal
        }

        Configuration config = context.getResources().getConfiguration();
        config.fontScale = escala;
        context.getResources().updateConfiguration(config, context.getResources().getDisplayMetrics());
    }
}