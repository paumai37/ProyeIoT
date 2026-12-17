package com.example.proyeiot;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.ImageView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class AjustesActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        SharedPreferences prefs = getSharedPreferences("AjustesApp", MODE_PRIVATE);
        ConfigActivity.aplicarEscalaTexto(this, prefs.getInt("paso_fuente", 1));

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ajustes);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return insets;
        });

        cargarFoto();

        findViewById(R.id.btnAjustesPerfil).setOnClickListener(this::gohome);
        findViewById(R.id.btnAcercade).setOnClickListener(this::goacercade);
        findViewById(R.id.btnAjustesApp).setOnClickListener(this::goconfig);


        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setSelectedItemId(R.id.nav_ajustes);

        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.nav_mapa) {
                startActivity(new Intent(AjustesActivity.this, MapActivity.class));
                overridePendingTransition(0, 0);
                finish();
            } else if (id == R.id.nav_cajas) {
                startActivity(new Intent(AjustesActivity.this, cajasActivity.class));
                overridePendingTransition(0, 0);
                finish();
            }
            return true;
        });

        // Botón atrás del móvil -> Mapa
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                startActivity(new Intent(AjustesActivity.this, MapActivity.class));
                overridePendingTransition(0, 0);
                finish();
            }
        });
    }

    void cargarFoto() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        ImageView ivFoto = findViewById(R.id.ivFotoAjustes);
        SharedPreferences prefs = getSharedPreferences("AjustesApp", MODE_PRIVATE);

        // 1. CARGA INSTANTÁNEA DESDE LA MEMORIA DEL TELÉFONO (0 ms, sin poppeo)
        String fotoLocal = prefs.getString("fotoBase64_local", null);
        if (fotoLocal != null && !fotoLocal.isEmpty()) {
            byte[] bytes = Base64.decode(fotoLocal, Base64.NO_WRAP);
            Glide.with(this).load(bytes).centerCrop().into(ivFoto);
        }

        // 2. Consulta a Firestore en segundo plano por si el usuario cambió su foto
        FirebaseFirestore.getInstance().collection("usuarios")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    if (isFinishing() || isDestroyed()) return;

                    String base64 = doc.getString("fotoBase64");
                    if (base64 != null && !base64.isEmpty()) {
                        // Guardar la foto en memoria local para la próxima vez que entre
                        prefs.edit().putString("fotoBase64_local", base64).apply();

                        byte[] bytes = Base64.decode(base64, Base64.NO_WRAP);
                        Glide.with(this).load(bytes).centerCrop().into(ivFoto);
                    } else if (user.getPhotoUrl() != null) {
                        Glide.with(this).load(user.getPhotoUrl()).centerCrop().into(ivFoto);
                    }
                });
    }
    void gohome(View v) {
        startActivity(new Intent(AjustesActivity.this, HomeActivity.class));
        overridePendingTransition(R.anim.entrar_derecha, R.anim.salir_izquierda);
        finish();
    }

    void goacercade(View v) {
        startActivity(new Intent(AjustesActivity.this, AcercadeActivity.class));
        overridePendingTransition(R.anim.entrar_derecha, R.anim.salir_izquierda);
        finish();
    }

    void goconfig(View v) {
        startActivity(new Intent(AjustesActivity.this, ConfigActivity.class));
        overridePendingTransition(R.anim.entrar_derecha, R.anim.salir_izquierda);
        finish();
    }
}