package com.example.proyeiot;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.widget.SeekBar;
import android.widget.Switch;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.materialswitch.MaterialSwitch;

public class ConfigActivity extends AppCompatActivity {

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = getSharedPreferences("AjustesApp", MODE_PRIVATE);

        // Aplicar escala antes de cargar el layout
        aplicarEscalaTexto(this, prefs.getInt("paso_fuente", 1));

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_config);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Barra del tamaño de fuente
        SeekBar seekBar = findViewById(R.id.seekBar);
        seekBar.setProgress(prefs.getInt("paso_fuente", 1)); // 1 = Normal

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
                // Recarga solo al soltar el dedo
                recreate();
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                volverAAjustes();
            }
        });

        findViewById(R.id.btnVolverFlecha).setOnClickListener(v -> volverAAjustes());

        // Interruptor de modo oscuro con sol y luna
        MaterialSwitch switchTema = findViewById(R.id.switch2);
        boolean modoOscuroGuardado = prefs.getBoolean("modo_oscuro", false);

        switchTema.setChecked(modoOscuroGuardado);
        switchTema.setThumbIconResource(modoOscuroGuardado ? R.drawable.ic_luna : R.drawable.ic_sol);

        switchTema.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("modo_oscuro", isChecked).apply();
            switchTema.setThumbIconResource(isChecked ? R.drawable.ic_luna : R.drawable.ic_sol);
            aplicarTema(isChecked);
        });

        // Interruptor de notificaciones
        Switch switchNotis = findViewById(R.id.switch1);
        boolean notisActivas = prefs.getBoolean("notificaciones", true);
        switchNotis.setChecked(notisActivas);
        switchNotis.setText(notisActivas ? "ON " : "OFF ");
        switchNotis.setOnCheckedChangeListener((buttonView, isChecked) -> {
            switchNotis.setText(isChecked ? "ON " : "OFF ");
            prefs.edit().putBoolean("notificaciones", isChecked).apply();
        });
    }

    private void volverAAjustes() {
        startActivity(new Intent(ConfigActivity.this, AjustesActivity.class));
        overridePendingTransition(R.anim.entrar_izquierda, R.anim.salir_derecha);
        finish();
    }

    // Ajusta la escala del texto según el paso del SeekBar
    public static void aplicarEscalaTexto(Context context, int paso) {
        float escala;
        switch (paso) {
            case 0: escala = 0.85f; break; // Pequeño
            case 2: escala = 1.15f; break; // Grande
            case 3: escala = 1.30f; break; // Muy grande
            case 1:
            default: escala = 1.00f; break; // Normal
        }

        Configuration config = context.getResources().getConfiguration();
        config.fontScale = escala;
        context.getResources().updateConfiguration(config, context.getResources().getDisplayMetrics());
    }

    public static void aplicarTema(boolean modoOscuro) {
        AppCompatDelegate.setDefaultNightMode(modoOscuro
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }
}