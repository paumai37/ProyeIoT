package com.example.proyeiot;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

public class NotificacionHelper {

    private static final String CANAL = "aperturas";

    public static void avisarApertura(Context ctx, String nombreCaja, String tarjeta) {

        //Switch de ajustes de mostrar notificaciones
        SharedPreferences prefs = ctx.getSharedPreferences("AjustesApp", Context.MODE_PRIVATE);
        boolean notisActivadas = prefs.getBoolean("notificaciones", true);

        if (!notisActivadas) {
            return; // Si están desactivadas, sale sin enviar la notificación
        }


        // En Android 13+ hace falta el permiso de notificaciones
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        NotificationManager nm =
                (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel canal = new NotificationChannel(
                    CANAL, "Aperturas de caja", NotificationManager.IMPORTANCE_HIGH);
            canal.setDescription("Avisos cuando alguien abre tu caja con el NFC");
            nm.createNotificationChannel(canal);
        }

        // Al tocar la notificación se abre la lista de cajas
        Intent intent = new Intent(ctx, cajasActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(
                ctx, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification n = new NotificationCompat.Builder(ctx, CANAL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .setContentTitle("Caja abierta")
                .setContentText("Alguien ha abierto tu caja \"" + nombreCaja + "\"")
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("Alguien ha abierto tu caja \"" + nombreCaja
                                + "\" con la tarjeta " + tarjeta))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build();

        nm.notify((int) System.currentTimeMillis(), n);
    }
}