package app.forja.treino;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Canais "Descanso", "Água" e "Backup" (só vibram, sem som) e atalhos para as telas de permissão do Android. */
@CapacitorPlugin(name = "ForjaAjustes")
public class ForjaAjustesPlugin extends Plugin {

    static final String CANAL = "descanso";
    static final String CANAL_AGUA = "agua";
    static final String CANAL_BACKUP = "backup";

    static void criarCanal(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CANAL, "Descanso", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Vibra no fim do descanso");
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[] { 0, 400, 200, 400, 200, 400 });
        AudioAttributes aa = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
        ch.setSound(null, aa);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);

        NotificationChannel ag = new NotificationChannel(CANAL_AGUA, "Água", NotificationManager.IMPORTANCE_HIGH);
        ag.setDescription("Lembretes para beber água");
        ag.enableVibration(true);
        ag.setVibrationPattern(new long[] { 0, 250, 150, 250 });
        ag.setSound(null, aa);
        ag.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ag);

        // importância padrão (aparece na barra, sem som e sem pular na tela), uma vibração curta
        NotificationChannel bk = new NotificationChannel(CANAL_BACKUP, "Backup", NotificationManager.IMPORTANCE_DEFAULT);
        bk.setDescription("Lembrete de backup dos seus treinos");
        bk.enableVibration(true);
        bk.setVibrationPattern(new long[] { 0, 300 });
        bk.setSound(null, aa);
        bk.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(bk);
    }

    @PluginMethod
    public void estado(PluginCall call) {
        Context c = getContext();
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        boolean notif = nm != null && nm.areNotificationsEnabled();
        boolean canal = true;
        boolean canalAgua = true;
        boolean canalBackup = true;
        boolean dnd = false;
        if (nm != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = nm.getNotificationChannel(CANAL);
                canal = ch != null && ch.getImportance() != NotificationManager.IMPORTANCE_NONE;
                NotificationChannel cg = nm.getNotificationChannel(CANAL_AGUA);
                canalAgua = cg != null && cg.getImportance() != NotificationManager.IMPORTANCE_NONE;
                NotificationChannel cb = nm.getNotificationChannel(CANAL_BACKUP);
                canalBackup = cb != null && cb.getImportance() != NotificationManager.IMPORTANCE_NONE;
            }
            dnd = nm.getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL;
        }
        boolean exato = true;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = c.getSystemService(AlarmManager.class);
            exato = am == null || am.canScheduleExactAlarms();
        }
        JSObject r = new JSObject();
        r.put("notificacoes", notif);
        r.put("canal", canal);
        r.put("canalAgua", canalAgua);
        r.put("canalBackup", canalBackup);
        r.put("exato", exato);
        r.put("naoPerturbe", dnd);
        call.resolve(r);
    }

    private void abrir(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            getContext().startActivity(i);
        } catch (Exception e) {
            Intent d = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getContext().getPackageName()));
            d.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(d);
        }
    }

    @PluginMethod
    public void abrirNotificacoes(PluginCall call) {
        Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        i.putExtra(Settings.EXTRA_APP_PACKAGE, getContext().getPackageName());
        abrir(i);
        call.resolve();
    }

    @PluginMethod
    public void abrirAlarmes(PluginCall call) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            abrir(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getContext().getPackageName())));
        } else {
            abrir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getContext().getPackageName())));
        }
        call.resolve();
    }
}
