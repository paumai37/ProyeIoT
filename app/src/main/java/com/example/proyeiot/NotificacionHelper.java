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

    public static void avisarApertura(Context ctx, String cajaId, String nombreCaja, String tarjeta) {
        SharedPreferences prefs = ctx.getSharedPreferences("AjustesApp", Context.MODE_PRIVATE);

        // 1. FILTRO GLOBAL (Switch de Configuración App)
        if (!prefs.getBoolean("notificaciones", true)) {
            return; // Si el switch global está en OFF, cancela todas las notificaciones
        }

        // 2. FILTRO LOCAL (Switch de esta caja concreta)
        if (!prefs.getBoolean("notif_caja_" + cajaId, true)) {
            return; // Si el switch de esta caja está en OFF, no envía la notificación
        }

        // Permiso de Android 13+
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel canal = new NotificationChannel(CANAL, "Aperturas de caja", NotificationManager.IMPORTANCE_HIGH);
            canal.setDescription("Avisos cuando alguien abre o cierra la caja");
            nm.createNotificationChannel(canal);
        }

        Intent intent = new Intent(ctx, cajasActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification n = new NotificationCompat.Builder(ctx, CANAL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .setContentTitle("Caja abierta")
                .setContentText("Alguien ha abierto tu caja \"" + nombreCaja + "\"")
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("Alguien ha abierto tu caja \"" + nombreCaja + "\" con la tarjeta " + tarjeta))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build();

        nm.notify((int) System.currentTimeMillis(), n);
    }


    public static void avisarCierre(Context ctx, String cajaId, String nombreCaja) {
        SharedPreferences prefs = ctx.getSharedPreferences("AjustesApp", Context.MODE_PRIVATE);

        // 1. FILTRO GLOBAL
        if (!prefs.getBoolean("notificaciones", true)) return;

        // 2. FILTRO LOCAL DE ESTA CAJA
        if (!prefs.getBoolean("notif_caja_" + cajaId, true)) return;

        // Permiso de Android 13+
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel canal = new NotificationChannel(CANAL, "Aperturas de caja", NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(canal);
        }

        Intent intent = new Intent(ctx, cajasActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification n = new NotificationCompat.Builder(ctx, CANAL)
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle("Caja cerrada")
                .setContentText("La caja \"" + nombreCaja + "\" se ha cerrado correctamente")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build();

        nm.notify((int) System.currentTimeMillis(), n);
    }

    public static void avisarFoto(Context ctx, String cajaId, String nombreCaja) {
        SharedPreferences prefs = ctx.getSharedPreferences("AjustesApp", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("notificaciones", true)) return;
        if (!prefs.getBoolean("notif_caja_" + cajaId, true)) return;
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;

        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    CANAL, "Aperturas de caja", NotificationManager.IMPORTANCE_HIGH));
        }

        nm.notify((int) System.currentTimeMillis(), new NotificationCompat.Builder(ctx, CANAL)
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle("Nueva foto")
                .setContentText("Ha llegado una foto de la caja \"" + nombreCaja + "\"")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build());
    }
}