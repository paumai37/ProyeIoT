package com.example.proyeiot;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class AcercadeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        SharedPreferences prefs = getSharedPreferences("AjustesApp", MODE_PRIVATE);
        ConfigActivity.aplicarEscalaTexto(this, prefs.getInt("paso_fuente", 1));

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_acercade);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        View.OnClickListener volverAjustes = v -> {
            startActivity(new Intent(AcercadeActivity.this, AjustesActivity.class));
            overridePendingTransition(R.anim.entrar_izquierda, R.anim.salir_derecha);
            finish();
        };

        findViewById(R.id.btnVolverFlecha).setOnClickListener(volverAjustes);

        // Botón atrás del móvil -> Ajustes
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                startActivity(new Intent(AcercadeActivity.this, AjustesActivity.class));
                overridePendingTransition(R.anim.entrar_izquierda, R.anim.salir_derecha);
                finish();
            }
        });



    }
}