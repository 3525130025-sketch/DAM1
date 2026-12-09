package mx.edu.uth.dam1pr;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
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

public class TrayectoActivity extends AppCompatActivity {

    static final String EXTRA_USUARIO = "usuario";

    private EditText etTrayecto;
    private Button btnCaptura;
    private Button btnPausar;
    private Chronometer cronometro;
    private TextView tvEstado;
    private boolean capturando = false;

    private String usuario;
    private String trayecto;

    private final ActivityResultLauncher<String[]> permisosLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), resultado -> {
                Boolean fineAccess = resultado.get(Manifest.permission.ACCESS_FINE_LOCATION);
                Boolean coarseAccess = resultado.get(Manifest.permission.ACCESS_COARSE_LOCATION);
                if (Boolean.TRUE.equals(fineAccess) || Boolean.TRUE.equals(coarseAccess)) {
                    pedirPermisoEIniciar();
                } else {
                    Toast.makeText(this, R.string.permiso_ubicacion_requerido, Toast.LENGTH_LONG).show();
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
    }

    private void validarYComenzar() {
        trayecto = etTrayecto.getText().toString().trim();
        if (trayecto.isEmpty()) {
            etTrayecto.setError(getString(R.string.trayecto_requerido));
            return;
        }

        if (tienePermisoUbicacion()) {
            pedirPermisoEIniciar();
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
        cronometro.setBase(SystemClock.elapsedRealtime());
        cronometro.start();

        Intent intent = new Intent(this, CapturaService.class);
        intent.putExtra(CapturaService.EXTRA_USUARIO, usuario);
        intent.putExtra(CapturaService.EXTRA_TRAYECTO, trayecto);
        ContextCompat.startForegroundService(this, intent);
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
