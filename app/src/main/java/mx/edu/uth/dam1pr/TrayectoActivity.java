package mx.edu.uth.dam1pr;

import android.Manifest;
<<<<<<< HEAD
import android.content.Intent;
=======
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
>>>>>>> 00cbe86353153d9a8dfd195bb8531da7903e0e17
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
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

public class TrayectoActivity extends AppCompatActivity {

    static final String EXTRA_USUARIO = "usuario";

    private EditText etTrayecto;
    private Button btnCaptura;
    private Button btnPausar;
    private Chronometer cronometro;
    private TextView tvEstado;
<<<<<<< HEAD
    private boolean capturando = false;

=======
    private TextView tvUltimaCoordenada;
    private TextView tvDistancia;
    private TextView tvPuntos;

    private boolean capturando;
    private boolean pausado;
    private boolean receptorRegistrado;
    private long tiempoAcumuladoMs;
>>>>>>> 00cbe86353153d9a8dfd195bb8531da7903e0e17
    private String usuario;
    private String trayecto;

    private final BroadcastReceiver receptorCaptura = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            sincronizarConServicio();
        }
    };

    private final ActivityResultLauncher<String[]> permisosLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), resultado -> {
                Boolean fineAccess = resultado.get(Manifest.permission.ACCESS_FINE_LOCATION);
                Boolean coarseAccess = resultado.get(Manifest.permission.ACCESS_COARSE_LOCATION);

                if (Boolean.TRUE.equals(fineAccess) || Boolean.TRUE.equals(coarseAccess)) {
                    pedirPermisoEIniciar();
                } else {
                    Toast.makeText(this, R.string.permiso_ubicacion_requerido,
                            Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<String> permisoNotificaciones =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), concedido -> {
                if (!concedido) {
                    Toast.makeText(this, "Sin permiso de notificaciones, el servicio funcionará pero no verás la notificación", Toast.LENGTH_LONG).show();
                }
                iniciarServicio();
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
<<<<<<< HEAD
=======
        tvUltimaCoordenada = findViewById(R.id.tvUltimaCoordenada);
        tvDistancia = findViewById(R.id.tvDistancia);
        tvPuntos = findViewById(R.id.tvPuntos);
>>>>>>> 00cbe86353153d9a8dfd195bb8531da7903e0e17

        btnCaptura.setOnClickListener(view -> {
            if (capturando) {
                detenerCaptura();
            } else {
                validarYComenzar();
            }
        });

        btnPausar.setOnClickListener(view -> {
            Toast.makeText(this, "Pausado no disponible en servicio", Toast.LENGTH_SHORT).show();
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

        sincronizarConServicio();
    }

    @Override
    protected void onStart() {
        super.onStart();

        IntentFilter filtro = new IntentFilter(CapturaService.ACTION_ACTUALIZACION);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receptorCaptura, filtro, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receptorCaptura, filtro);
        }
        receptorRegistrado = true;
        sincronizarConServicio();
    }

    @Override
    protected void onStop() {
        // No se detiene la captura: CapturaService sigue trabajando
        // con la app minimizada o la pantalla bloqueada.
        if (receptorRegistrado) {
            unregisterReceiver(receptorCaptura);
            receptorRegistrado = false;
        }
        super.onStop();
    }

    private void validarYComenzar() {
        trayecto = etTrayecto.getText().toString().trim();
        if (trayecto.isEmpty()) {
            etTrayecto.setError(getString(R.string.trayecto_requerido));
            return;
        }

<<<<<<< HEAD
        if (tienePermisoUbicacion()) {
            pedirPermisoEIniciar();
=======
        if (tienePermisoUbicacion() && tienePermisoNotificaciones()) {
            iniciarCaptura();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permisosLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.POST_NOTIFICATIONS
            });
>>>>>>> 00cbe86353153d9a8dfd195bb8531da7903e0e17
        } else {
            permisosLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private boolean tienePermisoUbicacion() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

<<<<<<< HEAD
    private void pedirPermisoEIniciar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            iniciarServicio();
        }
    }

    private void iniciarServicio() {
        capturando = true;
        etTrayecto.setEnabled(false);
        btnCaptura.setText(R.string.detener_captura);
        tvEstado.setText("Capturando en segundo plano...");
=======
    private boolean tienePermisoNotificaciones() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void iniciarCaptura() {
        if (!tienePermisoUbicacion()) {
            Toast.makeText(this, R.string.permiso_ubicacion_requerido,
                    Toast.LENGTH_LONG).show();
            return;
        }

        capturando = true;
        pausado = false;
        tiempoAcumuladoMs = 0;
        etTrayecto.setEnabled(false);
        btnCaptura.setText(R.string.detener_captura);
        btnPausar.setEnabled(true);
        btnPausar.setText(R.string.pausar_captura);
        tvUltimaCoordenada.setText(R.string.sin_coordenadas);
        tvPuntos.setText(getString(R.string.puntos_enviados, 0));
        tvDistancia.setText(getString(R.string.distancia_recorrida, formatearDistancia(0)));
        tvEstado.setText(R.string.esperando_coordenada);
>>>>>>> 00cbe86353153d9a8dfd195bb8531da7903e0e17
        cronometro.setBase(SystemClock.elapsedRealtime());
        cronometro.start();

        Intent intent = new Intent(this, CapturaService.class);
        intent.putExtra(CapturaService.EXTRA_USUARIO, usuario);
        intent.putExtra(CapturaService.EXTRA_TRAYECTO, trayecto);
        ContextCompat.startForegroundService(this, intent);
<<<<<<< HEAD
        Toast.makeText(this, "Captura en segundo plano iniciada", Toast.LENGTH_SHORT).show();

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void detenerCaptura() {
        cronometro.stop();
        capturando = false;
        etTrayecto.setEnabled(true);
        btnCaptura.setText(R.string.iniciar_captura);
        tvEstado.setText(R.string.captura_detenida);

        Intent intent = new Intent(this, CapturaService.class);
        stopService(intent);
        Toast.makeText(this, "Captura detenida", Toast.LENGTH_SHORT).show();

        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
}
=======
    }

    private void pausarCaptura() {
        if (!capturando || pausado) {
            return;
        }

        Intent intent = new Intent(this, CapturaService.class);
        intent.setAction(CapturaService.ACTION_PAUSAR);
        startService(intent);

        tiempoAcumuladoMs = SystemClock.elapsedRealtime() - cronometro.getBase();
        cronometro.stop();
        pausado = true;
        btnPausar.setText(R.string.reanudar_captura);
        tvEstado.setText(R.string.captura_en_pausa);
    }

    private void reanudarCaptura() {
        if (!capturando || !pausado) {
            return;
        }

        if (!tienePermisoUbicacion()) {
            Toast.makeText(this, R.string.permiso_ubicacion_requerido,
                    Toast.LENGTH_LONG).show();
            return;
        }

        Intent intent = new Intent(this, CapturaService.class);
        intent.setAction(CapturaService.ACTION_REANUDAR);
        ContextCompat.startForegroundService(this, intent);

        pausado = false;
        btnPausar.setText(R.string.pausar_captura);
        cronometro.setBase(SystemClock.elapsedRealtime() - tiempoAcumuladoMs);
        cronometro.start();
        tvEstado.setText(R.string.capturando);
    }

    private void detenerCaptura() {
        stopService(new Intent(this, CapturaService.class));

        cronometro.stop();
        capturando = false;
        pausado = false;
        tiempoAcumuladoMs = 0;
        etTrayecto.setEnabled(true);
        btnCaptura.setText(R.string.iniciar_captura);
        btnPausar.setEnabled(false);
        btnPausar.setText(R.string.pausar_captura);
        tvEstado.setText(getString(
                R.string.captura_detenida,
                CapturaService.puntosEnviados,
                formatearDistancia(CapturaService.distanciaMetros)
        ));
    }

    private void sincronizarConServicio() {
        capturando = CapturaService.capturando;
        pausado = CapturaService.pausado;

        if (capturando) {
            trayecto = CapturaService.trayectoActual;
            if (etTrayecto.getText().toString().trim().isEmpty()) {
                etTrayecto.setText(trayecto);
            }
            etTrayecto.setEnabled(false);
            btnCaptura.setText(R.string.detener_captura);
            btnPausar.setEnabled(true);
            btnPausar.setText(pausado
                    ? R.string.reanudar_captura
                    : R.string.pausar_captura);
        } else {
            etTrayecto.setEnabled(true);
            btnCaptura.setText(R.string.iniciar_captura);
            btnPausar.setEnabled(false);
            btnPausar.setText(R.string.pausar_captura);
        }

        tvPuntos.setText(getString(
                R.string.puntos_enviados, CapturaService.puntosEnviados));
        tvDistancia.setText(getString(
                R.string.distancia_recorrida,
                formatearDistancia(CapturaService.distanciaMetros)));

        if (CapturaService.ubicacionRecibida) {
            tvUltimaCoordenada.setText(getString(
                    R.string.ultima_coordenada,
                    CapturaService.ultimaLatitud,
                    CapturaService.ultimaLongitud
            ));
        }

        if (!CapturaService.ultimoError.isEmpty() && capturando && !pausado) {
            tvEstado.setText(CapturaService.ultimoError);
        } else if (!capturando) {
            tvEstado.setText(getString(
                    R.string.captura_detenida,
                    CapturaService.puntosEnviados,
                    formatearDistancia(CapturaService.distanciaMetros)
            ));
        } else if (pausado) {
            tvEstado.setText(R.string.captura_en_pausa);
        } else if (!CapturaService.ubicacionRecibida) {
            tvEstado.setText(R.string.esperando_coordenada);
        } else {
            tvEstado.setText(R.string.capturando);
        }
    }

    private String formatearDistancia(double distanciaMetros) {
        if (distanciaMetros < 1000) {
            return getString(R.string.distancia_metros, distanciaMetros);
        }
        return getString(R.string.distancia_kilometros, distanciaMetros / 1000);
    }
}
>>>>>>> 00cbe86353153d9a8dfd195bb8531da7903e0e17
