package com.example.proyeiot;

import android.Manifest;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.widget.ImageView;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.io.ByteArrayOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public class CajaActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private String cajaId;

    private SwitchCompat switchBloquear;

    // Cuántas filas se ven antes de pulsar "Ver más"
    private static final int MAX_VISIBLES = 5;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        SharedPreferences prefs = getSharedPreferences("AjustesApp", MODE_PRIVATE);
        ConfigActivity.aplicarEscalaTexto(this, prefs.getInt("paso_fuente", 1));

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_caja);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return insets;
        });

        db = FirebaseFirestore.getInstance();

        // Permiso de notificaciones (Android 13+)
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100);
        }

        // Datos que vienen de la lista de cajas
        cajaId = getIntent().getStringExtra("cajaId");
        String nombre = getIntent().getStringExtra("cajaNombre");
        ((TextView) findViewById(R.id.tvNombreCaja)).setText(nombre != null ? nombre : "Caja");

        if (cajaId == null) {
            Toast.makeText(this, "Caja no encontrada", Toast.LENGTH_SHORT).show();
        } else {
            cargarCaja();
            cargarRegistro();
        }

        // --- Edición (solo ADMIN llega a esta pantalla) ---
        findViewById(R.id.btnEditarNombre).setOnClickListener(v -> editarNombre());
        findViewById(R.id.tvNombreCaja).setOnClickListener(v -> editarNombre());
        findViewById(R.id.btnEditarDescripcion).setOnClickListener(v -> editarDescripcion());
        findViewById(R.id.tvDescripcion).setOnClickListener(v -> editarDescripcion());
        findViewById(R.id.btnAnadirUsuario).setOnClickListener(v -> anadirUsuario());

        switchBloquear = findViewById(R.id.switchBloquear);

        // Botón atrás del móvil -> lista de cajas, con animación
        getOnBackPressedDispatcher().addCallback(this,
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        cerrar();
                    }
                });

        // Barra inferior
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setSelectedItemId(R.id.nav_cajas);   // antes del listener, para no dispararlo

        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.nav_mapa) {
                startActivity(new Intent(CajaActivity.this, MapActivity.class));
                overridePendingTransition(0, 0);
                finish();
            } else if (id == R.id.nav_ajustes) {
                startActivity(new Intent(CajaActivity.this, AjustesActivity.class));
                overridePendingTransition(0, 0);
                finish();
            } else if (id == R.id.nav_cajas) {
                cerrar();   // vuelve a la lista de cajas
            }
            return true;
        });


        // Interruptor de Notificaciones de esta caja
        // Interruptor de Notificaciones de esta caja
        SwitchCompat swNotis = findViewById(R.id.switchNotisCaja);

        // Quita el 'SharedPreferences' del principio porque la variable 'prefs' ya existe
        boolean notisActivas = prefs.getBoolean("notif_caja_" + cajaId, true);

        // Establecer valor inicial y texto ON/OFF
        swNotis.setOnCheckedChangeListener(null);
        swNotis.setChecked(notisActivas);
        swNotis.setText(notisActivas ? "ON" : "OFF");

        // Escuchar cambios
        swNotis.setOnCheckedChangeListener((b, nuevo) -> {
            swNotis.setText(nuevo ? "ON" : "OFF");
            prefs.edit().putBoolean("notif_caja_" + cajaId, nuevo).apply();
        });


    }


    private void verFoto(String fotoId) {
        db.collection("cajas").document(cajaId).collection("fotos").document(fotoId).get()
                .addOnSuccessListener(this, d -> {
                    String texto = d.getString("foto");
                    if (texto == null) {
                        Toast.makeText(this, "La foto no tiene datos", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    byte[] bytes = Base64.decode(texto, Base64.NO_WRAP);
                    Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (bmp == null) {
                        Toast.makeText(this, "La foto está corrupta", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    ImageView iv = new ImageView(this);
                    iv.setImageBitmap(bmp);
                    new AlertDialog.Builder(this)
                            .setTitle("Foto")
                            .setView(iv)
                            .setPositiveButton("Cerrar", null)
                            .show();
                })
                .addOnFailureListener(this, e ->
                        Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void iniciarEscucha() {
        VigilanciaService.iniciar(this, cajaId,
                ((TextView) findViewById(R.id.tvNombreCaja)).getText().toString());
    }

    private void detenerEscucha() {
        VigilanciaService.detener(this, cajaId);
    }

    @Override
    protected void onStart() {
        super.onStart();
        VigilanciaService.oyente = new VigilanciaService.Oyente() {
            @Override
            public void alMensaje(String mensaje) {
                if (mensaje.startsWith("uid:")) {
                    Toast.makeText(CajaActivity.this, "Tarjeta: " + mensaje.substring(4),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void alFoto(Bitmap bmp) {
                if (isFinishing() || !cajaId.equals(VigilanciaService.cajaActiva)) return;
                ImageView iv = new ImageView(CajaActivity.this);
                iv.setImageBitmap(bmp);
                new AlertDialog.Builder(CajaActivity.this)
                        .setTitle("Foto")
                        .setView(iv)
                        .setPositiveButton("Cerrar", null)
                        .show();
            }

            @Override
            public void alError(String error) {
                Toast.makeText(CajaActivity.this, error, Toast.LENGTH_LONG).show();
            }
        };
    }

    @Override
    protected void onStop() {
        super.onStop();
        VigilanciaService.oyente = null;   // el servicio sigue escuchando
    }

    // Descripción, interruptor, objetos y usuarios
    private void cargarCaja() {
        db.collection("cajas").document(cajaId).get()
                .addOnSuccessListener(this, d -> {
                    if (!d.exists()) {
                        Toast.makeText(this, "La caja ya no existe", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // Nombre (por si cambió en la base de datos)
                    String nombre = d.getString("nombre");
                    if (nombre != null) ((TextView) findViewById(R.id.tvNombreCaja)).setText(nombre);

                    // Descripción
                    String desc = d.getString("descripcion");
                    ((TextView) findViewById(R.id.tvDescripcion)).setText(desc != null ? desc : "");

                    // Interruptor de bloqueo + escucha UDP (un único listener)
                    SwitchCompat sw = findViewById(R.id.switchBloquear);
                    Boolean bloqueada = d.getBoolean("bloqueada");
                    boolean activo = bloqueada != null && bloqueada;

                    // Primero el valor, después el listener
                    // (así cargar los datos no provoca una escritura)
                    sw.setOnCheckedChangeListener(null);
                    sw.setChecked(activo);
                    sw.setText(activo ? "ON" : "OFF");

                    // Estado inicial de la escucha según el valor guardado
                    if (activo) iniciarEscucha(); else detenerEscucha();

                    sw.setOnCheckedChangeListener((b, nuevo) -> {
                        sw.setText(nuevo ? "ON" : "OFF");

                        // 1) Escucha UDP
                        if (nuevo) iniciarEscucha(); else detenerEscucha();

                        // 2) Guardar en Firestore
                        db.collection("cajas").document(cajaId)
                                .update("bloqueada", nuevo)
                                .addOnFailureListener(e -> {
                                    Toast.makeText(this, "No se pudo guardar: " + e.getMessage(),
                                            Toast.LENGTH_LONG).show();
                                    // Deshacer el cambio visual
                                    sw.setOnCheckedChangeListener(null);
                                    sw.setChecked(!nuevo);
                                    sw.setText(!nuevo ? "ON" : "OFF");
                                    detenerEscucha();
                                    // Recarga para dejar el listener bien puesto
                                    cargarCaja();
                                });
                    });

                    // Objetos detectados
                    List<String> objetos = (List<String>) d.get("objetos");
                    ((TextView) findViewById(R.id.tvObjetos)).setText(
                            objetos != null && !objetos.isEmpty()
                                    ? String.join("\n", objetos)
                                    : "Sin objetos");

                    // Usuarios
                    List<String> miembros = (List<String>) d.get("miembros");
                    Map<String, String> roles = (Map<String, String>) d.get("roles");
                    mostrarUsuarios(miembros, roles);
                })
                .addOnFailureListener(this, e ->
                        Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }


    // Una fila por miembro. La fila se crea ya (para mantener el orden)
    // y el nombre se rellena cuando llega de Firestore.
    private void mostrarUsuarios(List<String> miembros, Map<String, String> roles) {
        LinearLayout contUsuarios = findViewById(R.id.rvUsuarios);
        contUsuarios.removeAllViews();
        if (miembros == null) return;

        for (String uid : miembros) {
            View fila = getLayoutInflater().inflate(R.layout.item_usuario, contUsuarios, false);
            TextView tvNombre = fila.findViewById(R.id.tvNombre);
            tvNombre.setText("...");

            // Círculo según el rol: ADMIN = azul con "A", USUARIO = verde con "U"
            String rol = (roles != null && roles.get(uid) != null) ? roles.get(uid) : "USUARIO";
            TextView circulo = fila.findViewById(R.id.tvRolCirculo);
            if ("ADMIN".equals(rol)) {
                circulo.setText("A");
                circulo.setBackgroundResource(R.drawable.circulo_rol_admin);
            } else {
                circulo.setText("U");
                circulo.setBackgroundResource(R.drawable.circulo_rol_usuario);
            }

            contUsuarios.addView(fila);

            // Flecha arriba -> ADMIN, flecha abajo -> USUARIO
            fila.findViewById(R.id.btnSubirRol).setOnClickListener(v -> cambiarRol(uid, "ADMIN", roles));
            fila.findViewById(R.id.btnBajarRol).setOnClickListener(v -> cambiarRol(uid, "USUARIO", roles));

            // Papelera -> quitar al usuario de la caja (pide confirmación)
            fila.findViewById(R.id.btnEliminarUsuario).setOnClickListener(v ->
                    confirmarEliminar(uid, tvNombre.getText().toString(), roles));

            db.collection("usuarios").document(uid).get()
                    .addOnSuccessListener(this, u -> {
                        String n = u.getString("nombre");
                        tvNombre.setText(n != null && !n.isEmpty() ? n : "Sin nombre");
                    })
                    .addOnFailureListener(this, e -> tvNombre.setText("Sin nombre"));
        }

        // Si hay muchos usuarios, solo se ven los primeros y sale "Ver más"
        VerMasHelper.aplicar(this, contUsuarios, MAX_VISIBLES);
    }

    // ------------------------------------------------------------------
    // Edición
    // ------------------------------------------------------------------

    // Diálogo genérico con un campo de texto
    private void dialogoTexto(String titulo, String valorActual, boolean multilinea,
                              Consumer<String> alAceptar) {
        EditText et = new EditText(this);
        et.setText(valorActual);
        et.setSelection(et.getText().length());
        if (multilinea) {
            et.setMinLines(3);
            et.setGravity(android.view.Gravity.TOP);
        } else {
            et.setSingleLine(true);
        }

        FrameLayout marco = new FrameLayout(this);
        int p = (int) (20 * getResources().getDisplayMetrics().density);
        marco.setPadding(p, p / 2, p, 0);
        marco.addView(et);

        new AlertDialog.Builder(this)
                .setTitle(titulo)
                .setView(marco)
                .setPositiveButton("Guardar", (d, w) -> alAceptar.accept(et.getText().toString().trim()))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void editarNombre() {
        if (cajaId == null) return;
        TextView tv = findViewById(R.id.tvNombreCaja);
        dialogoTexto("Nombre de la caja", tv.getText().toString(), false, nuevo -> {
            if (nuevo.isEmpty()) {
                Toast.makeText(this, "El nombre no puede estar vacío", Toast.LENGTH_SHORT).show();
                return;
            }
            db.collection("cajas").document(cajaId).update("nombre", nuevo)
                    .addOnSuccessListener(x -> tv.setText(nuevo))
                    .addOnFailureListener(e -> Toast.makeText(this,
                            "No se pudo guardar: " + e.getMessage(), Toast.LENGTH_LONG).show());
        });
    }

    private void editarDescripcion() {
        if (cajaId == null) return;
        TextView tv = findViewById(R.id.tvDescripcion);
        dialogoTexto("Descripción", tv.getText().toString(), true, nuevo ->
                db.collection("cajas").document(cajaId).update("descripcion", nuevo)
                        .addOnSuccessListener(x -> tv.setText(nuevo))
                        .addOnFailureListener(e -> Toast.makeText(this,
                                "No se pudo guardar: " + e.getMessage(), Toast.LENGTH_LONG).show()));
    }

    // Busca al usuario por email en usuarios/ y lo añade a miembros con rol USUARIO
    private void anadirUsuario() {
        if (cajaId == null) return;
        dialogoTexto("Añadir usuario (email)", "", false, email -> {
            if (email.isEmpty()) return;

            db.collection("usuarios").whereEqualTo("email", email).limit(1).get()
                    .addOnSuccessListener(snap -> {
                        if (!snap.isEmpty()) {
                            agregarMiembro(snap.getDocuments().get(0).getId());
                            return;
                        }
                        // Segundo intento en minúsculas
                        db.collection("usuarios")
                                .whereEqualTo("email", email.toLowerCase(Locale.ROOT))
                                .limit(1).get()
                                .addOnSuccessListener(snap2 -> {
                                    if (snap2.isEmpty()) {
                                        Toast.makeText(this, "No existe ningún usuario con ese email",
                                                Toast.LENGTH_LONG).show();
                                    } else {
                                        agregarMiembro(snap2.getDocuments().get(0).getId());
                                    }
                                })
                                .addOnFailureListener(e -> Toast.makeText(this,
                                        "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    })
                    .addOnFailureListener(e -> Toast.makeText(this,
                            "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
        });
    }

    private void agregarMiembro(String uidNuevo) {
        db.collection("cajas").document(cajaId).get().addOnSuccessListener(d -> {
            List<String> miembros = (List<String>) d.get("miembros");
            if (miembros != null && miembros.contains(uidNuevo)) {
                Toast.makeText(this, "Ese usuario ya está en la caja", Toast.LENGTH_SHORT).show();
                return;
            }
            db.collection("cajas").document(cajaId).update(
                            "miembros", FieldValue.arrayUnion(uidNuevo),
                            "roles." + uidNuevo, "USUARIO")
                    .addOnSuccessListener(x -> {
                        Toast.makeText(this, "Usuario añadido", Toast.LENGTH_SHORT).show();
                        cargarCaja();   // refresca la lista de usuarios
                    })
                    .addOnFailureListener(e -> Toast.makeText(this,
                            "No se pudo añadir: " + e.getMessage(), Toast.LENGTH_LONG).show());
        }).addOnFailureListener(e -> Toast.makeText(this,
                "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    // Cambia el rol de un miembro y lo guarda en cajas/{id}.roles.{uid}
    private void cambiarRol(String uid, String nuevoRol, Map<String, String> roles) {
        String actual = (roles != null && roles.get(uid) != null) ? roles.get(uid) : "USUARIO";
        if (actual.equals(nuevoRol)) {
            Toast.makeText(this, "Ya es " + nuevoRol, Toast.LENGTH_SHORT).show();
            return;
        }

        // Nunca dejar la caja sin ningún admin
        if ("USUARIO".equals(nuevoRol) && roles != null) {
            int admins = 0;
            for (String r : roles.values()) if ("ADMIN".equals(r)) admins++;
            if (admins <= 1) {
                Toast.makeText(this, "La caja tiene que tener al menos un admin",
                        Toast.LENGTH_LONG).show();
                return;
            }
        }

        db.collection("cajas").document(cajaId).update("roles." + uid, nuevoRol)
                .addOnSuccessListener(x -> cargarCaja())   // refresca los círculos A/U
                .addOnFailureListener(e -> Toast.makeText(this,
                        "No se pudo cambiar el rol: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    // Pregunta antes de quitar a un usuario de la caja
    private void confirmarEliminar(String uid, String nombre, Map<String, String> roles) {
        String rol = (roles != null && roles.get(uid) != null) ? roles.get(uid) : "USUARIO";

        // Nunca dejar la caja sin ningún admin
        if ("ADMIN".equals(rol) && roles != null) {
            int admins = 0;
            for (String r : roles.values()) if ("ADMIN".equals(r)) admins++;
            if (admins <= 1) {
                Toast.makeText(this, "No puedes eliminar al único admin de la caja",
                        Toast.LENGTH_LONG).show();
                return;
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("Eliminar usuario")
                .setMessage("¿Quitar a " + nombre + " de esta caja?")
                .setPositiveButton("Eliminar", (d, w) -> eliminarMiembro(uid))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // Quita el UID de miembros y borra su rol en cajas/{id}
    private void eliminarMiembro(String uid) {
        db.collection("cajas").document(cajaId).update(
                        "miembros", FieldValue.arrayRemove(uid),
                        "roles." + uid, FieldValue.delete())
                .addOnSuccessListener(x -> {
                    Toast.makeText(this, "Usuario eliminado", Toast.LENGTH_SHORT).show();
                    // Si el admin se quitó a sí mismo, ya no tiene acceso a esta pantalla
                    if (uid.equals(FirebaseAuth.getInstance().getUid())) {
                        finish();
                    } else {
                        cargarCaja();   // refresca la lista
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "No se pudo eliminar: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    // Últimos 20 accesos, el más reciente primero
    // Últimos 20 accesos en tiempo real, el más reciente primero
    private void cargarRegistro() {
        if (cajaId == null) return;

        db.collection("cajas").document(cajaId).collection("registros")
                .orderBy("fecha", Query.Direction.DESCENDING)
                .limit(20)
                .addSnapshotListener(this, (snap, error) -> {
                    if (error != null || snap == null) {
                        Toast.makeText(this, "Error en el registro: " + (error != null ? error.getMessage() : ""), Toast.LENGTH_LONG).show();
                        return;
                    }

                    LinearLayout contRegistro = findViewById(R.id.rvRegistro);
                    contRegistro.removeAllViews();

                    SimpleDateFormat fmt = new SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault());

                    for (DocumentSnapshot r : snap.getDocuments()) {
                        String uidTarjeta = r.getString("usuario");
                        Timestamp ts = r.getTimestamp("fecha");
                        String fecha = ts != null ? fmt.format(new Date(ts.toDate().getTime())) : "-";

                        View fila = getLayoutInflater().inflate(R.layout.item_registro, contRegistro, false);
                        TextView tvUsuario = fila.findViewById(R.id.tvUsuario);
                        ((TextView) fila.findViewById(R.id.tvFecha)).setText(fecha);

                        if (uidTarjeta != null) {
                            db.collection("cajas").document(cajaId)
                                    .collection("tarjetas").document(uidTarjeta).get()
                                    .addOnSuccessListener(t -> {
                                        String nombreTarjeta = t.getString("nombre");
                                        tvUsuario.setText(nombreTarjeta != null ? nombreTarjeta : uidTarjeta);
                                    })
                                    .addOnFailureListener(e -> tvUsuario.setText(uidTarjeta));
                        } else {
                            tvUsuario.setText("-");
                        }

                        contRegistro.addView(fila);

                        String fotoId = r.getString("fotoId");
                        View btnFoto = fila.findViewById(R.id.btnVerFoto);
                        if (fotoId == null) {
                            btnFoto.setVisibility(View.GONE);
                        } else {
                            btnFoto.setOnClickListener(v -> verFoto(fotoId));
                        }
                    }

                    // Si hay muchos registros, solo se ven los primeros y sale "Ver más"
                    VerMasHelper.aplicar(this, contRegistro, MAX_VISIBLES);
                });
    }
    private void cerrar() {
        finish();
        overridePendingTransition(R.anim.entrar_izquierda, R.anim.salir_derecha);
    }
}