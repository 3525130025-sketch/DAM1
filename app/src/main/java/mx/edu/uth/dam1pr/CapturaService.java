package mx.edu.uth.dam1pr;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import org.jspecify.annotations.NonNull;

import mx.edu.uth.dam1pr.dto.CoordenadaResponse;
import mx.edu.uth.dam1pr.ws.WebApiAdapter;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CapturaService extends Service {

    public static final String EXTRA_USUARIO = "usuario";
    public static final String EXTRA_TRAYECTO = "trayecto";
    public static final String ACTION_PAUSAR = "mx.edu.uth.dam1pr.PAUSAR_CAPTURA";
    public static final String ACTION_REANUDAR = "mx.edu.uth.dam1pr.REANUDAR_CAPTURA";
    public static final String ACTION_ACTUALIZACION = "mx.edu.uth.dam1pr.CAPTURA_ACTUALIZADA";

    private static final String CANAL_ID = "canal_captura_gps360";
    private static final int NOTIFICACION_ID = 360;
    private static final long INTERVALO_MS = 10000L;

    // Estado compartido para que la pantalla se actualice al volver.
    public static volatile boolean capturando;
    public static volatile boolean pausado;
    public static volatile boolean ubicacionRecibida;
    public static volatile int puntosEnviados;
    public static volatile double distanciaMetros;
    public static volatile double ultimaLatitud;
    public static volatile double ultimaLongitud;
    public static volatile String usuarioActual = "";
    public static volatile String trayectoActual = "";
    public static volatile String ultimoError = "";

    private FusedLocationProviderClient clienteUbicacion;
    private LocationCallback locationCallback;
    private NotificationManager notificationManager;
    private Location ultimaUbicacion;
    private int sesionCaptura;

    @Override
    public void onCreate() {
        super.onCreate();

        clienteUbicacion = LocationServices.getFusedLocationProviderClient(this);
        notificationManager = getSystemService(NotificationManager.class);
        crearCanal();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                if (!capturando || pausado) {
                    return;
                }

                Location ubicacion = locationResult.getLastLocation();
                if (ubicacion == null) {
                    return;
                }

                if (ultimaUbicacion != null) {
                    distanciaMetros += ultimaUbicacion.distanceTo(ubicacion);
                }
                ultimaUbicacion = ubicacion;
                ultimaLatitud = ubicacion.getLatitude();
                ultimaLongitud = ubicacion.getLongitude();
                ubicacionRecibida = true;
                enviarActualizacion();

                guardarCoordenada(ubicacion.getLatitude(), ubicacion.getLongitude());
            }
        };
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String accion = intent != null ? intent.getAction() : null;

        if (ACTION_PAUSAR.equals(accion)) {
            pausarCaptura();
            return START_REDELIVER_INTENT;
        }

        if (ACTION_REANUDAR.equals(accion)) {
            reanudarCaptura();
            return START_REDELIVER_INTENT;
        }

        if (intent != null) {
            String usuarioRecibido = intent.getStringExtra(EXTRA_USUARIO);
            String trayectoRecibido = intent.getStringExtra(EXTRA_TRAYECTO);

            if (usuarioRecibido != null) {
                usuarioActual = usuarioRecibido;
            }
            if (trayectoRecibido != null && !trayectoRecibido.trim().isEmpty()) {
                trayectoActual = trayectoRecibido.trim();
            }
        }

        sesionCaptura++;
        capturando = true;
        pausado = false;
        ubicacionRecibida = false;
        puntosEnviados = 0;
        distanciaMetros = 0;
        ultimaUbicacion = null;
        ultimoError = "";

        mostrarNotificacionEnPrimerPlano();
        solicitarUbicaciones();
        enviarActualizacion();
        return START_REDELIVER_INTENT;
    }

    private void mostrarNotificacionEnPrimerPlano() {
        Notification notificacion = crearNotificacion();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                    NOTIFICACION_ID,
                    notificacion,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            );
        } else {
            startForeground(NOTIFICACION_ID, notificacion);
        }
    }

    private void pausarCaptura() {
        if (!capturando || pausado) {
            return;
        }

        clienteUbicacion.removeLocationUpdates(locationCallback);
        pausado = true;
        ultimaUbicacion = null;
        notificationManager.notify(NOTIFICACION_ID, crearNotificacion());
        enviarActualizacion();
    }

    private void reanudarCaptura() {
        if (!capturando || !pausado) {
            return;
        }

        pausado = false;
        mostrarNotificacionEnPrimerPlano();
        solicitarUbicaciones();
        enviarActualizacion();
    }

    @SuppressLint("MissingPermission")
    private void solicitarUbicaciones() {
        if (!tienePermisoUbicacion()) {
            Log.e("GPS360", "No hay permiso de ubicación. Se detiene CapturaService.");
            capturando = false;
            pausado = false;
            ultimoError = getString(R.string.permiso_ubicacion_requerido);
            enviarActualizacion();
            stopSelf();
            return;
        }

        int prioridad = ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                ? Priority.PRIORITY_HIGH_ACCURACY
                : Priority.PRIORITY_BALANCED_POWER_ACCURACY;

        LocationRequest locationRequest = new LocationRequest.Builder(prioridad, INTERVALO_MS)
                .setMinUpdateIntervalMillis(INTERVALO_MS / 2)
                .build();

        try {
            clienteUbicacion.removeLocationUpdates(locationCallback);
            clienteUbicacion.requestLocationUpdates(
                    locationRequest,
                    locationCallback,
                    Looper.getMainLooper()
            );
        } catch (SecurityException e) {
            Log.e("GPS360", "Permiso de ubicación no concedido", e);
            capturando = false;
            pausado = false;
            ultimoError = getString(R.string.permiso_ubicacion_requerido);
            enviarActualizacion();
            stopSelf();
        }
    }

    private boolean tienePermisoUbicacion() {
        return ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void guardarCoordenada(double latitud, double longitud) {
        final int sesion = sesionCaptura;

        WebApiAdapter.getApiService()
                .guardarCoordenada(
                        usuarioActual,
                        trayectoActual,
                        String.valueOf(latitud),
                        String.valueOf(longitud)
                )
                .enqueue(new Callback<CoordenadaResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<CoordenadaResponse> call,
                                           @NonNull Response<CoordenadaResponse> response) {
                        if (sesion != sesionCaptura || !capturando) {
                            return;
                        }

                        CoordenadaResponse body = response.body();
                        if (response.isSuccessful() && body != null && body.isGuardado()) {
                            puntosEnviados++;
                            ultimoError = "";
                            notificationManager.notify(
                                    NOTIFICACION_ID, crearNotificacion());
                        } else {
                            String mensaje = body != null ? body.getMensaje() : null;
                            if (mensaje == null || mensaje.trim().isEmpty()) {
                                mensaje = getString(R.string.error_servidor, response.code());
                            }
                            ultimoError = mensaje;
                        }
                        enviarActualizacion();
                    }

                    @Override
                    public void onFailure(@NonNull Call<CoordenadaResponse> call,
                                          @NonNull Throwable throwable) {
                        if (sesion != sesionCaptura || !capturando) {
                            return;
                        }

                        ultimoError = getString(R.string.error_conexion_coordenada);
                        enviarActualizacion();
                    }
                });
    }

    private void enviarActualizacion() {
        Intent intent = new Intent(ACTION_ACTUALIZACION);
        intent.setPackage(getPackageName());
        sendBroadcast(intent);
    }

    @Override
    public void onDestroy() {
        sesionCaptura++;
        capturando = false;
        pausado = false;

        if (clienteUbicacion != null && locationCallback != null) {
            clienteUbicacion.removeLocationUpdates(locationCallback);
        }

        stopForeground(STOP_FOREGROUND_REMOVE);
        enviarActualizacion();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void crearCanal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel canal = new NotificationChannel(
                    CANAL_ID,
                    "Captura GPS 360",
                    NotificationManager.IMPORTANCE_LOW
            );
            canal.setDescription("Muestra el trayecto y los puntos enviados");
            notificationManager.createNotificationChannel(canal);
        }
    }

    private Notification crearNotificacion() {
        Intent abrir = new Intent(this, TrayectoActivity.class);
        abrir.putExtra(TrayectoActivity.EXTRA_USUARIO, usuarioActual);
        PendingIntent pendiente = PendingIntent.getActivity(
                this,
                0,
                abrir,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String texto = trayectoActual + " · " + puntosEnviados + " puntos enviados";
        if (pausado) {
            texto += " · En pausa";
        }

        return new NotificationCompat.Builder(this, CANAL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("GPS 360 capturando")
                .setContentText(texto)
                .setContentIntent(pendiente)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build();
    }
}