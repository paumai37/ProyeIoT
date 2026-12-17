package com.example.proyeiot;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Base64;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.io.ByteArrayOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// Escucha el sensor y la cámara aunque la pantalla de la caja esté cerrada
public class VigilanciaService extends Service {

    public interface Oyente {
        void alMensaje(String mensaje);
        void alFoto(Bitmap foto);
        void alError(String error);
    }

    static Oyente oyente;          // la pantalla abierta, si la hay
    static String cajaActiva;      // caja que se está vigilando

    private String cajaId, nombreCaja;
    private String ultimoUid = "sin_uid";
    private boolean abierta = false;
    private ListenerRegistration escuchaCajas;
    private final Map<String, ListenerRegistration> escuchas = new HashMap<>();
    private volatile boolean recibiendo = false;
    private UdpReceiver receptor;
    private FotoUdpReceiver receptorFoto;
    private PowerManager.WakeLock wakeLock;
    private WifiManager.WifiLock wifiLock;

    // Al entrar en la app: vigila el registro de todas las cajas
    public static void iniciarApp(Context ctx) {
        ContextCompat.startForegroundService(ctx, new Intent(ctx, VigilanciaService.class));
    }

    // Al cerrar sesión
    public static void detenerTodo(Context ctx) {
        cajaActiva = null;
        ctx.stopService(new Intent(ctx, VigilanciaService.class));
    }

    public static void iniciar(Context ctx, String cajaId, String nombre) {
        cajaActiva = cajaId;
        ContextCompat.startForegroundService(ctx, new Intent(ctx, VigilanciaService.class)
                .putExtra("cajaId", cajaId)
                .putExtra("cajaNombre", nombre));
    }

    public static void detener(Context ctx, String cajaId) {
        // Apagar otra caja no debe parar la vigilancia de la actual
        if (cajaId == null || !cajaId.equals(cajaActiva)) return;
        cajaActiva = null;
        // Solo deja de escuchar el sensor; el registro se sigue vigilando
        ctx.startService(new Intent(ctx, VigilanciaService.class).putExtra("pararSensor", true));
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        // Mantener CPU y wifi despiertos con la pantalla apagada
        wakeLock = ((PowerManager) getSystemService(POWER_SERVICE))
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "proyeiot:vigilancia");
        wakeLock.acquire();
        wifiLock = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE))
                .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "proyeiot:wifi");
        wifiLock.acquire();
    }

    private void pararSensor() {
        if (receptor != null) receptor.detener();
        if (receptorFoto != null) receptorFoto.detener();
        receptor = null;
        receptorFoto = null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel("vigilancia", "Vigilancia activa",
                            NotificationManager.IMPORTANCE_LOW));
        }
        Notification n = new NotificationCompat.Builder(this, "vigilancia")
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .setContentTitle("Vigilando tus cajas")
                .setOngoing(true)
                .build();
        ServiceCompat.startForeground(this, 1, n,
                Build.VERSION.SDK_INT >= 29 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE : 0);

        vigilarRegistro();

        if (intent != null && intent.getBooleanExtra("pararSensor", false)) {
            pararSensor();
        } else if (intent != null && intent.getStringExtra("cajaId") != null) {
            cajaId = intent.getStringExtra("cajaId");
            nombreCaja = intent.getStringExtra("cajaNombre");
            cajaActiva = cajaId;
            if (receptor == null) escuchar();
        }
        return START_REDELIVER_INTENT;
    }

    // Vigila el registro de todas las cajas de las que el usuario es miembro
    private void vigilarRegistro() {
        if (escuchaCajas != null) return;
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        escuchaCajas = FirebaseFirestore.getInstance().collection("cajas")
                .whereArrayContains("miembros", uid)
                .addSnapshotListener((snap, error) -> {
                    if (error != null || snap == null) {
                        Log.e("REGISTRO", "No se pueden leer las cajas", error);
                        return;
                    }
                    Set<String> actuales = new HashSet<>();
                    for (DocumentSnapshot caja : snap.getDocuments()) {
                        String id = caja.getId();
                        String nombre = caja.getString("nombre");
                        actuales.add(id);
                        if (!escuchas.containsKey(id)) {
                            escuchas.put(id, vigilarCaja(id, nombre != null ? nombre : "Caja"));
                        }
                    }
                    // Dejar de vigilar las cajas que ya no son tuyas
                    for (String id : new HashSet<>(escuchas.keySet())) {
                        if (!actuales.contains(id)) escuchas.remove(id).remove();
                    }
                });
    }

    private ListenerRegistration vigilarCaja(String id, String nombre) {
        Set<String> vistos = new HashSet<>();
        boolean[] listo = {false};

        return FirebaseFirestore.getInstance()
                .collection("cajas").document(id).collection("registros")
                .orderBy("fecha", Query.Direction.DESCENDING)
                .limit(20)
                .addSnapshotListener(MetadataChanges.INCLUDE, (snap, error) -> {
                    if (error != null || snap == null) {
                        Log.e("REGISTRO", "No se puede escuchar " + nombre, error);
                        return;
                    }
                    // Los registros que ya existían no generan aviso
                    if (!listo[0]) {
                        if (snap.getMetadata().isFromCache()) return;
                        for (DocumentSnapshot d : snap.getDocuments()) vistos.add(d.getId());
                        listo[0] = true;
                        return;
                    }
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        if (vistos.add(d.getId())) {
                            Log.d("REGISTRO", "Nuevo registro en " + nombre);
                            NotificacionHelper.avisarFoto(this, id, nombre);
                        }
                    }
                });
    }

    private void escuchar() {
        receptor = new UdpReceiver(5005, new UdpReceiver.Listener() {
            @Override
            public void alRecibir(String mensaje, String ip) {
                recibiendo = true;
                procesar(mensaje);
                if (oyente != null) oyente.alMensaje(mensaje);
            }

            @Override
            public void alFallar(Exception e) {
                if (oyente != null) oyente.alError("Error UDP: " + e.getMessage());
            }
        });
        receptorFoto = new FotoUdpReceiver(5009, new FotoUdpReceiver.Listener() {
            @Override
            public void alRecibirFoto(byte[] jpeg, int evento, int frameId) {
                Bitmap bmp = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
                if (bmp == null) return;
                guardarFoto(ajustarTamano(jpeg, bmp));
                if (oyente != null) oyente.alFoto(bmp);
            }

            @Override
            public void alFallar(Exception e) {
                if (oyente != null) oyente.alError("Error foto UDP: " + e.getMessage());
            }
        });
        receptor.iniciar();
        receptorFoto.iniciar();
        buscarSensor();
    }

    private void procesar(String mensaje) {
        if (mensaje.startsWith("uid:")) {
            ultimoUid = mensaje.substring(4);
            abierta = true;
            NotificacionHelper.avisarApertura(this, cajaId, nombreCaja, ultimoUid);
        } else if (mensaje.startsWith("dist:")) {
            try {
                // Solo avisa una vez al pasar de abierta a cerrada
                if (Float.parseFloat(mensaje.substring(5)) < 6 && abierta) {
                    abierta = false;
                    NotificacionHelper.avisarCierre(this, cajaId, nombreCaja);
                }
            } catch (NumberFormatException e) {
                Log.e("UDP", "Distancia no válida: " + mensaje);
            }
        }
    }

    private void buscarSensor() {
        new Thread(() -> {
            try (DatagramSocket s = new DatagramSocket()) {
                s.setBroadcast(true);
                byte[] hola = "HOLA".getBytes(StandardCharsets.UTF_8);
                DatagramPacket p = new DatagramPacket(hola, hola.length,
                        InetAddress.getByName("255.255.255.255"), 4210);
                for (int i = 0; i < 15 && !recibiendo; i++) {
                    s.send(p);
                    Thread.sleep(2000);
                }
            } catch (Exception e) {
                Log.e("UDP", "Error buscando sensor", e);
            }
        }).start();
    }

    private void guardarFoto(byte[] jpeg) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference caja = db.collection("cajas").document(cajaId);
        DocumentReference foto = caja.collection("fotos").document();

        Map<String, Object> datosFoto = new HashMap<>();
        datosFoto.put("foto", Base64.encodeToString(jpeg, Base64.NO_WRAP));

        Map<String, Object> registro = new HashMap<>();
        registro.put("usuario", ultimoUid);
        registro.put("fecha", FieldValue.serverTimestamp());
        registro.put("fotoId", foto.getId());

        WriteBatch batch = db.batch();
        batch.set(foto, datosFoto);
        batch.set(caja.collection("registros").document(), registro);
        batch.commit().addOnFailureListener(e -> Log.e("FOTO", "No se pudo guardar", e));
    }

    // Firestore limita cada documento a 1 MiB
    private byte[] ajustarTamano(byte[] jpeg, Bitmap b) {
        byte[] resultado = jpeg;
        while (resultado.length > 700_000 && b.getWidth() > 320) {
            b = Bitmap.createScaledBitmap(b, b.getWidth() * 3 / 4, b.getHeight() * 3 / 4, true);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, 70, out);
            resultado = out.toByteArray();
        }
        return resultado;
    }

    @Override
    public void onDestroy() {
        if (escuchaCajas != null) escuchaCajas.remove();
        for (ListenerRegistration e : escuchas.values()) e.remove();
        pararSensor();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
        super.onDestroy();
    }
}