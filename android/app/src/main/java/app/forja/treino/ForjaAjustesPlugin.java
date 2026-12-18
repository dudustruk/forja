package app.forja.treino;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Canais "Descanso" (normal, forte e bem forte), "Treino", "Água" e "Backup" (só vibram, sem som), atalhos para as telas de permissão do Android e o backup direto em Downloads. */
@CapacitorPlugin(name = "ForjaAjustes")
public class ForjaAjustesPlugin extends Plugin {

    // instância viva (app aberto), para avisar o JavaScript quando um botão da notificação do treino é usado
    private static volatile ForjaAjustesPlugin vivo;

    @Override
    public void load() {
        vivo = this;
    }

    static void avisarTreino(org.json.JSONObject st) {
        ForjaAjustesPlugin p = vivo;
        if (p == null) return;
        try {
            p.notifyListeners("treinoMudou", new JSObject(st.toString()));
        } catch (Exception e) { /* JS parado: ele lê o estado ao voltar */ }
    }

    @PluginMethod
    public void treinoAtualizar(PluginCall call) {
        try {
            org.json.JSONObject r = ForjaTreino.atualizar(getContext(), new org.json.JSONObject(call.getData().toString()));
            call.resolve(new JSObject(r.toString()));
        } catch (Throwable e) {
            String m = ForjaTreino.curto(e);
            ForjaTreino.registrar("erro no plugin: " + m);
            call.reject(m, "ERRO");
        }
    }

    /** Situação da notificação fixa do treino, para o diagnóstico em Ajustes. */
    @PluginMethod
    public void treinoDiag(PluginCall call) {
        Context c = getContext();
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        JSObject r = new JSObject();
        r.put("android", Build.VERSION.RELEASE);
        r.put("sdk", Build.VERSION.SDK_INT);
        r.put("notif", nm != null && nm.areNotificationsEnabled());
        boolean existe = false, ligado = false;
        if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = nm.getNotificationChannel(ForjaTreino.CANAL_TREINO);
            existe = ch != null;
            ligado = ch != null && ch.getImportance() != NotificationManager.IMPORTANCE_NONE;
        } else if (nm != null) { existe = true; ligado = true; }
        r.put("canalExiste", existe);
        r.put("canalLigado", ligado);
        r.put("ativa", ForjaTreino.ativa(nm));
        r.put("resultado", ForjaTreino.ultRes);
        r.put("quando", ForjaTreino.ultQuando);
        r.put("tentativas", ForjaTreino.tentativas);
        r.put("teste", ForjaTreino.teste);
        r.put("bruto", ForjaTreino.ultBruto);
        // leitura pelo mesmo caminho do estado() (o que alimenta o "Testar vibração"): getContext() do plugin
        r.put("agora", ForjaTreino.bruto(c, "agora, como o estado()"));
        call.resolve(r);
    }

    @PluginMethod
    public void treinoTeste(PluginCall call) {
        JSObject r = new JSObject();
        try {
            r.put("resultado", ForjaTreino.testar(getContext()));
        } catch (Throwable e) {
            String m = ForjaTreino.curto(e);
            ForjaTreino.registrar("erro no teste: " + m);
            r.put("resultado", "erro no teste: " + m);
        }
        call.resolve(r);
    }

    @PluginMethod
    public void treinoTesteRemover(PluginCall call) {
        try { ForjaTreino.removerTeste(getContext()); } catch (Throwable e) { /* nada a tirar */ }
        call.resolve();
    }

    @PluginMethod
    public void treinoEstado(PluginCall call) {
        try {
            call.resolve(new JSObject(ForjaTreino.ler(getContext()).toString()));
        } catch (Exception e) {
            call.resolve(new JSObject());
        }
    }

    @PluginMethod
    public void treinoLimpar(PluginCall call) {
        ForjaTreino.limpar(getContext());
        call.resolve();
    }

    static final String CANAL = "descanso";
    static final String CANAL_FORTE = "descanso_forte";
    static final String CANAL_MFORTE = "descanso_mforte";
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

        // mesmas regras do "Descanso" (só vibra, sem som); o padrão de vibração fica gravado na criação do canal
        NotificationChannel cf = new NotificationChannel(CANAL_FORTE, "Descanso (forte)", NotificationManager.IMPORTANCE_HIGH);
        cf.setDescription("Vibra forte no fim do descanso");
        cf.enableVibration(true);
        cf.setVibrationPattern(new long[] { 0, 600, 150, 600, 150, 600 });
        cf.setSound(null, aa);
        cf.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(cf);

        NotificationChannel cm = new NotificationChannel(CANAL_MFORTE, "Descanso (bem forte)", NotificationManager.IMPORTANCE_HIGH);
        cm.setDescription("Vibra bem forte no fim do descanso");
        cm.enableVibration(true);
        cm.setVibrationPattern(new long[] { 0, 900, 200, 900, 200, 900 });
        cm.setSound(null, aa);
        cm.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(cm);

        ForjaTreino.criarCanal(c, nm);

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
        boolean canalForte = true;
        boolean canalMForte = true;
        boolean dnd = false;
        if (nm != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = nm.getNotificationChannel(CANAL);
                canal = ch != null && ch.getImportance() != NotificationManager.IMPORTANCE_NONE;
                NotificationChannel cfo = nm.getNotificationChannel(CANAL_FORTE);
                canalForte = cfo != null && cfo.getImportance() != NotificationManager.IMPORTANCE_NONE;
                NotificationChannel cmf = nm.getNotificationChannel(CANAL_MFORTE);
                canalMForte = cmf != null && cmf.getImportance() != NotificationManager.IMPORTANCE_NONE;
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
        r.put("canalForte", canalForte);
        r.put("canalMForte", canalMForte);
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

    // ---- Backup direto em Downloads (Android 10+, MediaStore, sem permissão de armazenamento) ----

    /** (o prefixo é sempre do tipo forja-backup-AAAA-MM-DD, sem % nem _)
     * Nomes que já existem em Downloads começando com o prefixo (só os que o app enxerga: no Android 11+ são os que ele mesmo criou). */
    @PluginMethod
    public void nomesBackup(PluginCall call) {
        JSArray nomes = new JSArray();
        String prefixo = call.getString("prefixo", "");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try (Cursor c = getContext().getContentResolver().query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    new String[] { MediaStore.MediaColumns.DISPLAY_NAME },
                    MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?",
                    new String[] { prefixo + "%" },
                    null)) {
                while (c != null && c.moveToNext()) {
                    String n = c.getString(0);
                    if (n != null) nomes.put(n);
                }
            } catch (Exception e) {
                // sem lista: o JS usa o nome pedido e o sistema renomeia se precisar
            }
        }
        JSObject r = new JSObject();
        r.put("nomes", nomes);
        call.resolve(r);
    }

    /**
     * Grava o backup em Downloads. IS_PENDING=1 durante a escrita; só vira 0 depois de escrever e fechar o fluxo.
     * Se falhar no meio, apaga a entrada incompleta. Devolve o nome REAL lido de volta (o sistema pode ter renomeado).
     * Android 8-9: rejeita com o código ANTIGO e o JS usa o caminho de antes (Documents + compartilhar).
     */
    @PluginMethod
    public void salvarBackup(PluginCall call) {
        String nome = call.getString("nome");
        String texto = call.getString("texto");
        if (nome == null || nome.isEmpty() || texto == null) {
            call.reject("dados incompletos");
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            call.reject("antigo", "ANTIGO");
            return;
        }
        ContentResolver cr = getContext().getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, nome);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = null;
        try {
            uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IOException("não foi possível criar o arquivo");
            try (OutputStream os = cr.openOutputStream(uri, "wt")) {
                if (os == null) throw new IOException("não foi possível abrir o arquivo");
                os.write(texto.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
            ContentValues pronto = new ContentValues();
            pronto.put(MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(uri, pronto, null, null);
            String real = null;
            try (Cursor c = cr.query(uri, new String[] { MediaStore.MediaColumns.DISPLAY_NAME }, null, null, null)) {
                if (c != null && c.moveToFirst()) real = c.getString(0);
            } catch (Exception e) {
                real = null; // sem nome confirmado: o JS não mostra nome
            }
            JSObject r = new JSObject();
            if (real != null && !real.isEmpty()) r.put("nome", real);
            r.put("uri", uri.toString());
            call.resolve(r);
        } catch (Exception e) {
            if (uri != null) {
                try {
                    cr.delete(uri, null, null); // não deixa backup pela metade em Downloads
                } catch (Exception ignorar) {
                }
            }
            call.reject("falha ao gravar: " + e.getMessage());
        }
    }

    /** Abre o menu de compartilhar do Android com o arquivo já salvo. */
    @PluginMethod
    public void compartilhar(PluginCall call) {
        String u = call.getString("uri");
        if (u == null || u.isEmpty()) {
            call.reject("sem arquivo");
            return;
        }
        try {
            Uri uri = Uri.parse(u);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_SUBJECT, "Backup do Forja");
            i.setClipData(ClipData.newRawUri("Backup do Forja", uri));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent ch = Intent.createChooser(i, "Enviar backup");
            ch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(ch);
            call.resolve();
        } catch (Exception e) {
            call.reject("não foi possível compartilhar: " + e.getMessage());
        }
    }
}
