package mx.edu.uth.dam1pr;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.Chronometer;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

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

public class TrayectoActivity extends AppCompatActivity {

    static final String EXTRA_USUARIO = "usuario";
    private static final long INTERVALO_MS = 10000L;

    private EditText etTrayecto;
    private Button btnCaptura;
    private Button btnPausar;
    private Chronometer cronometro;
    private TextView tvEstado;
    private TextView tvUltimaCoordenada;
    private TextView tvDistancia;
    private TextView tvPuntos;
    private FusedLocationProviderClient clienteUbicacion;
    private LocationCallback locationCallback;
    private Location ultimaUbicacion;
    private boolean capturando;
    private boolean pausado;
    private boolean ubicacionRecibida;
    private int puntosEnviados;
    private int sesionCaptura;
    private double distanciaMetros;
    private long tiempoAcumuladoMs;
    private String usuario;
    private String trayecto;

    private final ActivityResultLauncher<String[]> permisosLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), resultado -> {
                Boolean fineAccess = resultado.get(Manifest.permission.ACCESS_FINE_LOCATION);
                Boolean coarseAccess = resultado.get(Manifest.permission.ACCESS_COARSE_LOCATION);
                if (Boolean.TRUE.equals(fineAccess) || Boolean.TRUE.equals(coarseAccess)) {
                    iniciarCaptura();
                } else {
                    Toast.makeText(this, R.string.permiso_ubicacion_requerido, Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_trayecto);

        usuario = getIntent().getStringExtra(EXTRA_USUARIO);
        if (usuario == null || usuario.trim().isEmpty()) {
            usuario = getString(R.string.usuario_invitado);
        }

        etTrayecto = findViewById(R.id.etTrayecto);
        btnCaptura = findViewById(R.id.btnCaptura);
        btnPausar = findViewById(R.id.btnPausar);
        cronometro = findViewById(R.id.cronometro);
        tvEstado = findViewById(R.id.tvEstado);
        tvUltimaCoordenada = findViewById(R.id.tvUltimaCoordenada);
        tvDistancia = findViewById(R.id.tvDistancia);
        tvPuntos = findViewById(R.id.tvPuntos);
        clienteUbicacion = LocationServices.getFusedLocationProviderClient(this);
        actualizarMetricas();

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
                ubicacionRecibida = true;
                actualizarMetricas();
                actualizarEstado();

                enviarCoordenada(ubicacion.getLatitude(), ubicacion.getLongitude());
            }
        };

        btnCaptura.setOnClickListener(view -> {
            if (capturando) {
                detenerCaptura();
            } else {
                validarYComenzar();
            }
        });

        btnPausar.setOnClickListener(view -> {
            if (pausado) {
                reanudarCaptura();
            } else {
                pausarCaptura();
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (capturando) {
                    Toast.makeText(TrayectoActivity.this,
                            R.string.detener_antes_salir, Toast.LENGTH_LONG).show();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    private void validarYComenzar() {
        trayecto = etTrayecto.getText().toString().trim();
        if (trayecto.isEmpty()) {
            etTrayecto.setError(getString(R.string.trayecto_requerido));
            return;
        }

        if (tienePermisoUbicacion()) {
            iniciarCaptura();
        } else {
            permisosLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private boolean tienePermisoUbicacion() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void iniciarCaptura() {
        sesionCaptura++;
        capturando = true;
        pausado = false;
        ubicacionRecibida = false;
        puntosEnviados = 0;
        distanciaMetros = 0;
        ultimaUbicacion = null;
        tiempoAcumuladoMs = 0;
        etTrayecto.setEnabled(false);
        btnCaptura.setText(R.string.detener_captura);
        btnPausar.setEnabled(true);
        btnPausar.setText(R.string.pausar_captura);
        tvUltimaCoordenada.setText(R.string.sin_coordenadas);
        actualizarMetricas();
        actualizarEstado();
        cronometro.setBase(SystemClock.elapsedRealtime());
        cronometro.start();
        solicitarUbicaciones();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void pausarCaptura() {
        if (!capturando || pausado) {
            return;
        }

        clienteUbicacion.removeLocationUpdates(locationCallback);
        tiempoAcumuladoMs = SystemClock.elapsedRealtime() - cronometro.getBase();
        cronometro.stop();
        pausado = true;
        ultimaUbicacion = null;
        btnPausar.setText(R.string.reanudar_captura);
        actualizarEstado();
    }

    private void reanudarCaptura() {
        if (!capturando || !pausado) {
            return;
        }

        if (!tienePermisoUbicacion()) {
            Toast.makeText(this, R.string.permiso_ubicacion_requerido, Toast.LENGTH_LONG).show();
            return;
        }

        pausado = false;
        btnPausar.setText(R.string.pausar_captura);
        solicitarUbicaciones();
        cronometro.setBase(SystemClock.elapsedRealtime() - tiempoAcumuladoMs);
        cronometro.start();
        actualizarEstado();
    }

    private void detenerCaptura() {
        clienteUbicacion.removeLocationUpdates(locationCallback);
        cronometro.stop();
        capturando = false;
        pausado = false;
        tiempoAcumuladoMs = 0;
        ultimaUbicacion = null;
        etTrayecto.setEnabled(true);
        btnCaptura.setText(R.string.iniciar_captura);
        btnPausar.setEnabled(false);
        btnPausar.setText(R.string.pausar_captura);
        actualizarEstado();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @SuppressLint("MissingPermission")
    private void solicitarUbicaciones() {
        int prioridad = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                ? Priority.PRIORITY_HIGH_ACCURACY
                : Priority.PRIORITY_BALANCED_POWER_ACCURACY;
        LocationRequest locationRequest = new LocationRequest.Builder(prioridad, INTERVALO_MS)
                .setMinUpdateIntervalMillis(INTERVALO_MS / 2)
                .build();
        clienteUbicacion.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
    }

    private void actualizarEstado() {
        if (!capturando) {
            tvEstado.setText(getString(R.string.captura_detenida, puntosEnviados, formatearDistancia()));
        } else if (pausado) {
            tvEstado.setText(R.string.captura_en_pausa);
        } else if (!ubicacionRecibida) {
            tvEstado.setText(R.string.esperando_coordenada);
        } else {
            tvEstado.setText(R.string.capturando);
        }
    }

    private void enviarCoordenada(double latitud, double longitud) {
        tvUltimaCoordenada.setText(getString(R.string.ultima_coordenada, latitud, longitud));

        final int sesion = sesionCaptura;
        WebApiAdapter.getApiService()
                .guardarCoordenada(usuario, trayecto, String.valueOf(latitud), String.valueOf(longitud))
                .enqueue(new Callback<CoordenadaResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<CoordenadaResponse> call,
                                           @NonNull Response<CoordenadaResponse> response) {
                        if (sesion != sesionCaptura || isFinishing() || isDestroyed()) {
                            return;
                        }

                        CoordenadaResponse body = response.body();
                        if (response.isSuccessful() && body != null && body.isGuardado()) {
                            puntosEnviados++;
                            actualizarMetricas();
                            actualizarEstado();
                        } else if (capturando && !pausado) {
                            String mensaje = body != null ? body.getMensaje() : null;
                            if (mensaje == null || mensaje.trim().isEmpty()) {
                                mensaje = getString(R.string.error_servidor, response.code());
                            }
                            tvEstado.setText(mensaje);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<CoordenadaResponse> call,
                                          @NonNull Throwable throwable) {
                        if (sesion != sesionCaptura || isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (capturando && !pausado) {
                            tvEstado.setText(R.string.error_conexion_coordenada);
                        }
                    }
                });
    }

    private void actualizarMetricas() {
        tvPuntos.setText(getString(R.string.puntos_enviados, puntosEnviados));
        tvDistancia.setText(getString(R.string.distancia_recorrida, formatearDistancia()));
    }

    private String formatearDistancia() {
        if (distanciaMetros < 1000) {
            return getString(R.string.distancia_metros, distanciaMetros);
        }
        return getString(R.string.distancia_kilometros, distanciaMetros / 1000);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (capturando) {
            detenerCaptura();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (capturando) {
            clienteUbicacion.removeLocationUpdates(locationCallback);
            cronometro.stop();
        }
    }
}
