package mx.edu.uth.dam1pr;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import mx.edu.uth.dam1pr.dto.CoordenadaResponse;
import mx.edu.uth.dam1pr.ws.WebApiAdapter;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CapturaService extends Service {

    public static final String EXTRA_USUARIO = "usuario";
    public static final String EXTRA_TRAYECTO = "trayecto";

    private static final String CANAL_ID = "canal_captura_gps";
    private static final int NOTIFICACION_ID = 100;
    private static final long INTERVALO_MS = 10000L;

    private NotificationManager manager;
    private FusedLocationProviderClient clienteUbicacion;
    private LocationCallback locationCallback;

    private String usuario = "Invitado";
    private String trayecto = "Trayecto";
    private int puntosEnviados = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        manager = getSystemService(NotificationManager.class);
        clienteUbicacion = LocationServices.getFusedLocationProviderClient(this);
        crearCanal();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                Location ubicacion = locationResult.getLastLocation();
                if (ubicacion != null) {
                    enviarCoordenada(ubicacion.getLatitude(), ubicacion.getLongitude());
                }
            }
        };
    }

    @SuppressLint("MissingPermission")
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            if (intent.hasExtra(EXTRA_USUARIO)) {
                usuario = intent.getStringExtra(EXTRA_USUARIO);
            }
            if (intent.hasExtra(EXTRA_TRAYECTO)) {
                trayecto = intent.getStringExtra(EXTRA_TRAYECTO);
            }
        }

        Notification notificacion = crearNotificacion();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICACION_ID, notificacion, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(NOTIFICACION_ID, notificacion);
        }

        solicitarUbicaciones();

        return START_STICKY;
    }

    @SuppressLint("MissingPermission")
    private void solicitarUbicaciones() {
        LocationRequest locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVALO_MS)
                .setMinUpdateIntervalMillis(INTERVALO_MS / 2)
                .build();
        clienteUbicacion.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
    }

    private void enviarCoordenada(double latitud, double longitud) {
        WebApiAdapter.getApiService()
                .guardarCoordenada(usuario, trayecto, String.valueOf(latitud), String.valueOf(longitud))
                .enqueue(new Callback<CoordenadaResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<CoordenadaResponse> call, @NonNull Response<CoordenadaResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isGuardado()) {
                            puntosEnviados++;
                            actualizarNotificacion();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<CoordenadaResponse> call, @NonNull Throwable t) {
                        // Error de conexión
                    }
                });
    }

    private void actualizarNotificacion() {
        if (manager != null) {
            manager.notify(NOTIFICACION_ID, crearNotificacion());
        }
    }

    private Notification crearNotificacion() {
        Intent abrir = new Intent(this, TrayectoActivity.class);
        abrir.putExtra(EXTRA_USUARIO, usuario);

        PendingIntent pendiente = PendingIntent.getActivity(
                this,
                0,
                abrir,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        String contenido = trayecto + " · " + puntosEnviados + " puntos enviados";

        return new NotificationCompat.Builder(this, CANAL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setContentTitle("GPS 360 · Capturando")
                .setContentText(contenido)
                .setContentIntent(pendiente)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build();
    }

    private void crearCanal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel canal = new NotificationChannel(
                    CANAL_ID,
                    "Captura de GPS",
                    NotificationManager.IMPORTANCE_LOW
            );
            canal.setDescription("Muestra las coordenadas capturadas en segundo plano");
            if (manager != null) {
                manager.createNotificationChannel(canal);
            }
        }
    }

    @Override
    public void onDestroy() {
        if (clienteUbicacion != null && locationCallback != null) {
            clienteUbicacion.removeLocationUpdates(locationCallback);
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
