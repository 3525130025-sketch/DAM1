package mx.edu.uth.dam1pr;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;


public class ContadorService extends Service {
    private static final String CANAL_ID = "canal_contador";
    private static final int NOTIFICACION_ID = 1;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private NotificationManager manager;
    private int segundos = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        manager = getSystemService(NotificationManager.class);
        crearCanal();
    }
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
// Convierte el servicio en &quot;primer plano&quot; mostrando la notificación.
// Debe llamarse en los primeros segundos o Android cierra la app.
        Notification notificacion = crearNotificacion();
        if (Build.VERSION.SDK_INT  >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICACION_ID, notificacion,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICACION_ID, notificacion);
        }
        handler.removeCallbacks(tarea); // evita dos contadores si se presiona Iniciar dos
        handler.postDelayed(tarea, 1000);
        return START_STICKY; // si Android lo cierra, intenta reiniciarlo
    }
    @Override
    public void onDestroy() {
        handler.removeCallbacks(tarea); // detiene el contador
        super.onDestroy();
    }
    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }    private final Runnable tarea = new Runnable() {
        @Override
        public void run() {
            segundos++;
            manager.notify(NOTIFICACION_ID, crearNotificacion());
            Log.d("CONTADOR","Segundos:" + segundos);
            handler.postDelayed(this, 1000);
        }
    };

    private void crearCanal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel canal = new NotificationChannel(
                    CANAL_ID, "Contador", NotificationManager.IMPORTANCE_LOW);
            canal.setDescription("Muestra el contador mientras trabaja en segundo plano");
            manager.createNotificationChannel(canal);
        }
    }
    private Notification crearNotificacion() {
// Al tocar la notificación, se abre la app
        Intent abrir = new Intent(this, MainActivity.class);
        PendingIntent pendiente = PendingIntent.getActivity(
                this, 0, abrir, PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CANAL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Contador360 activo")
.setContentText("Llevo " + segundos + " segundos trabajando")
.setContentIntent(pendiente)
                .setOngoing(true) // no se puede deslizar para quitarla
                .setOnlyAlertOnce(true) // no suena cada vez que se actualiza
                .build();
    }
}

