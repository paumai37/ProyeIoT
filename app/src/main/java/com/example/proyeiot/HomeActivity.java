package com.example.proyeiot;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.UserInfo;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;

public class HomeActivity extends AppCompatActivity {

    private ImageView ivFoto;

    private final ActivityResultLauncher<PickVisualMediaRequest> selectorFoto =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) subirFoto(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {


        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_home);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.btnClose).setOnClickListener(this::CloseSesion);
        findViewById(R.id.btnVolver).setOnClickListener(this::volver);

        texto();

        ivFoto = findViewById(R.id.ivFotoPerfil);
        findViewById(R.id.ivAvatar).setOnClickListener(v ->
                selectorFoto.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        cargarFoto();

        // Botón atrás del móvil -> Ajustes
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                startActivity(new Intent(HomeActivity.this, AjustesActivity.class));
                overridePendingTransition(R.anim.entrar_izquierda, R.anim.salir_derecha);
                finish();
            }
        });
    }

    void CloseSesion(View v) {
        VigilanciaService.detenerTodo(this);
        FirebaseAuth.getInstance().signOut();
        startActivity(new Intent(HomeActivity.this, MainActivity.class));
        overridePendingTransition(0, 0);
        finish();
    }

    void volver(View v) {
        startActivity(new Intent(HomeActivity.this, AjustesActivity.class));
        overridePendingTransition(R.anim.entrar_izquierda, R.anim.salir_derecha);
        finish();
    }

    void texto() {
        TextView emailTextView = findViewById(R.id.emailtextview);
        TextView sesiontextView = findViewById(R.id.sesion);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user != null) {
            emailTextView.setText(user.getEmail());

            String nombre = user.getDisplayName();

            // Si no tiene nombre, buscarlo en los datos del proveedor (Google)
            if (nombre == null || nombre.isEmpty()) {
                for (UserInfo info : user.getProviderData()) {
                    if (info.getDisplayName() != null && !info.getDisplayName().isEmpty()) {
                        nombre = info.getDisplayName();
                        break;
                    }
                }
            }

            sesiontextView.setText(nombre != null && !nombre.isEmpty() ? nombre : "Sin nombre");
        } else {
            emailTextView.setText("Sin sesión iniciada");
            sesiontextView.setText("-");
        }
    }

    // ---------- FOTO DE PERFIL (guardada en Firestore) ----------

    void cargarFoto() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        FirebaseFirestore.getInstance().collection("usuarios")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    if (isFinishing() || isDestroyed()) return;

                    String base64 = doc.getString("fotoBase64");
                    if (base64 != null && !base64.isEmpty()) {
                        byte[] bytes = Base64.decode(base64, Base64.NO_WRAP);
                        Glide.with(this).load(bytes).centerCrop().into(ivFoto);
                    } else if (user.getPhotoUrl() != null) {
                        // Si no ha elegido foto, usa la de Google (si tiene)
                        Glide.with(this).load(user.getPhotoUrl()).centerCrop().into(ivFoto);
                    }
                });
    }

    void subirFoto(Uri uri) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        Toast.makeText(this, "Guardando foto...", Toast.LENGTH_SHORT).show();

        // Reducir y comprimir la foto en un hilo aparte (256x256, JPEG)
        new Thread(() -> {
            try {
                Bitmap bmp = Glide.with(getApplicationContext())
                        .asBitmap().load(uri)
                        .centerCrop().override(256, 256)
                        .submit().get();

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.JPEG, 80, baos);
                byte[] bytes = baos.toByteArray();
                String base64 = Base64.encodeToString(bytes, Base64.NO_WRAP);

                Map<String, Object> datos = new HashMap<>();
                datos.put("fotoBase64", base64);

                FirebaseFirestore.getInstance().collection("usuarios")
                        .document(user.getUid())
                        .set(datos, SetOptions.merge())
                        .addOnSuccessListener(unused -> {
                            if (isFinishing() || isDestroyed()) return;
                            SharedPreferences prefs = getSharedPreferences("AjustesApp", MODE_PRIVATE);
                            prefs.edit().putString("fotoBase64_local", base64).apply();

                            Glide.with(this).load(bytes).centerCrop().into(ivFoto);
                            Toast.makeText(this, "Foto actualizada", Toast.LENGTH_SHORT).show();
                        })
                        .addOnFailureListener(e -> Toast.makeText(this,
                                "Error al guardar: " + e.getMessage(), Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                        "No se pudo leer la imagen", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }
}