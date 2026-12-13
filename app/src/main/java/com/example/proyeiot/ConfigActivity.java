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

import com.google.firebase.auth.FirebaseAuth;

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

        // Aplicar Insets (usando systemBars.bottom para empujar el botón hacia arriba)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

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

        Switch switchTema = findViewById(R.id.switch2);
        boolean modoOscuroGuardado = prefs.getBoolean("modo_oscuro", false);

        // Establecer el estado inicial del switch
        switchTema.setChecked(modoOscuroGuardado);

        // Escuchar los cambios del switch
        switchTema.setOnCheckedChangeListener((buttonView, isChecked) -> {
            // Guardar la preferencia
            prefs.edit().putBoolean("modo_oscuro", isChecked).apply();

            // Aplicar el tema inmediatamente
            aplicarTema(isChecked);
        });

        Switch switchNotis = findViewById(R.id.switch1);
        boolean notisGuardadas = prefs.getBoolean("notificaciones", true); // true por defecto

        // Establecer el estado inicial del switch
        switchNotis.setChecked(notisGuardadas);

        // Guardar el estado cuando cambia el switch
        switchNotis.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("notificaciones", isChecked).apply();
        });

        findViewById(R.id.button).setOnClickListener(v -> {
            // Cerrar la sesión de Firebase
            FirebaseAuth.getInstance().signOut();

            // Redirigir a MainActivity (pantalla de Login)
            Intent intent = new Intent(ConfigActivity.this, MainActivity.class);
            // Limpiar el historial para que no pueda volver atrás sin iniciar sesión
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

            startActivity(intent);
            overridePendingTransition(0, 0);
            finish();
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

    public static void aplicarTema(boolean modoOscuro) {
        if (modoOscuro) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }
    }
}