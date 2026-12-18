package app.forja.treino;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import android.service.notification.StatusBarNotification;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Notificação fixa do treino (id 4210, canal "treino") e os avisos do descanso quando a notificação do treino está ligada.
 *
 * Estado mínimo do descanso em SharedPreferences ("forja_treino", chave "st", JSON):
 *  treino (id do treino), modo ("serie" | "descanso" | "hora" | "fim"), tit/txt (série atual), info (texto "Próximo: ..."),
 *  horaTit/horaTxt (estado "Hora da série X de N"), fim (ms) e tot (s) do descanso, canal (canal de vibração),
 *  rep e repFim (aviso repetido 4203 pedido e o fim do descanso a que ele se refere: toca em repFim + 20 s), fundo (app fora da tela), seq (mudanças feitas pela notificação), pulado.
 *
 * Com o app na tela o JavaScript é a fonte de verdade e manda o estado a cada mudança (atualizar).
 * Os botões "+30 s" e "Pular descanso" e os alarmes do fim (4201) e do aviso repetido (4203) são tratados aqui,
 * sem depender do JavaScript; cada botão aumenta "seq" e avisa o JavaScript se ele estiver vivo.
 */
public final class ForjaTreino {

    static final String CANAL_TREINO = "treino";
    static final int NID_TREINO = 4210, NID_FIM = 4201, NID_REP = 4203;
    static final int RC_FIM = 4211, RC_REP = 4213, RC_MAIS = 4214, RC_PULAR = 4215, RC_ABRIR = 4216, RC_FEITA = 4217, RC_DESF = 4218;
    static final String A_FIM = "app.forja.treino.FIM", A_REP = "app.forja.treino.REP",
        A_MAIS = "app.forja.treino.MAIS30", A_PULAR = "app.forja.treino.PULAR",
        A_FEITA = "app.forja.treino.FEITA", A_DESF = "app.forja.treino.DESFEITA";
    private static final String PREF = "forja_treino", K = "st";

    // diagnóstico (só em memória): resultado da última tentativa de publicar a notificação 4210
    static volatile String ultRes = "nenhuma tentativa ainda";
    static volatile long ultQuando = 0, tentativas = 0, geracao = 0;
    static volatile boolean teste = false;
    static volatile String ultBruto = "";

    private ForjaTreino() {}

    static String curto(Throwable e) {
        String m = e.getMessage();
        String t = e.getClass().getSimpleName() + (m == null ? "" : ": " + m);
        return t.length() > 120 ? t.substring(0, 120) : t;
    }

    static void registrar(String r) {
        ultRes = r;
        ultQuando = System.currentTimeMillis();
        tentativas++;
    }

    /** Valores brutos que o Android respondeu agora (só para o diagnóstico; nenhuma decisão usa o checkSelfPermission). */
    static String bruto(Context c, String origem) {
        StringBuilder b = new StringBuilder(origem).append(" [").append(c.getClass().getSimpleName()).append("]: ");
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            b.append("areNotificationsEnabled=").append(nm == null ? "sem gerenciador" : String.valueOf(nm.areNotificationsEnabled()));
            if (Build.VERSION.SDK_INT >= 23) {
                int p = c.checkSelfPermission("android.permission.POST_NOTIFICATIONS");
                b.append("; checkSelfPermission=").append(p == 0 ? "concedida" : "negada(" + p + ")");
            }
            if (nm != null && Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = nm.getNotificationChannel(CANAL_TREINO);
                b.append("; canal=").append(ch == null ? "não existe" : "importância " + ch.getImportance());
            }
            b.append("; targetSdk=").append(c.getApplicationInfo().targetSdkVersion);
        } catch (Throwable e) { b.append("erro ao ler: ").append(curto(e)); }
        b.append("; Android ").append(Build.VERSION.RELEASE).append(" (nível ").append(Build.VERSION.SDK_INT).append(")");
        return b.toString();
    }

    static boolean ativa(NotificationManager nm) {
        if (nm == null || Build.VERSION.SDK_INT < 23) return false;
        try {
            for (StatusBarNotification n : nm.getActiveNotifications()) if (n.getId() == NID_TREINO) return true;
        } catch (Throwable e) { /* sem acesso: conta como não ativa */ }
        return false;
    }

    static void criarCanal(Context c, NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26 || nm == null) return;
        NotificationChannel ch = new NotificationChannel(CANAL_TREINO, "Treino", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Treino em andamento e descanso na tela bloqueada");
        ch.enableVibration(false);
        ch.setSound(null, null);
        ch.setShowBadge(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    // ===== estado =====
    static synchronized JSONObject ler(Context c) {
        String s = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(K, null);
        if (s == null) return new JSONObject();
        try { return new JSONObject(s); } catch (JSONException e) { return new JSONObject(); }
    }

    private static synchronized void gravar(Context c, JSONObject st) {
        SharedPreferences.Editor e = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit();
        e.putString(K, st.toString());
        e.commit();
    }

    // ===== plano do treino (Fase 2): "Série feita" e "Desfazer série" sem JavaScript =====
    // pl = {a: posição aberta, auto: descanso automático, rp: aviso repetido, fx: texto do fim,
    //       it:[{u: ex desconhecido, ex, n: nome, d: descanso (s), s:[{f: feita, v: feita pela notificação sem repetições, x1, h1, h2, px}]}]}
    // ev = eventos ainda não confirmados pelo JS: {id, t, k:"f"|"d", i, j, ex, a0}; ack = último id que o JS já aplicou.
    private static boolean itemFeito(JSONObject o) {
        JSONArray s = o == null ? null : o.optJSONArray("s");
        if (s == null || s.length() == 0) return false;
        for (int j = 0; j < s.length(); j++) if (s.optJSONObject(j).optInt("f", 0) == 0) return false;
        return true;
    }

    private static boolean tudoFeito(JSONObject pl) {
        JSONArray it = pl.optJSONArray("it");
        if (it == null || it.length() == 0) return false;
        for (int i = 0; i < it.length(); i++) if (!itemFeito(it.optJSONObject(i))) return false;
        return true;
    }

    private static int contarFeitas(JSONObject pl) {
        int n = 0;
        JSONArray it = pl == null ? null : pl.optJSONArray("it");
        if (it == null) return 0;
        for (int i = 0; i < it.length(); i++) {
            JSONArray s = it.optJSONObject(i) == null ? null : it.optJSONObject(i).optJSONArray("s");
            if (s != null) for (int j = 0; j < s.length(); j++) if (s.optJSONObject(j).optInt("f", 0) == 1) n++;
        }
        return n;
    }

    /** Mesma regra do app (ntProx): a posição aberta primeiro, depois a ordem da fila; exercício desconhecido é pulado. */
    static int[] prox(JSONObject pl) {
        JSONArray it = pl == null ? null : pl.optJSONArray("it");
        if (it == null) return null;
        int n = it.length(), a = pl.optInt("a", -1);
        for (int q = -1; q < n; q++) {
            int i = q < 0 ? a : q;
            if (i < 0 || i >= n) continue;
            JSONObject o = it.optJSONObject(i);
            if (o == null || o.optInt("u", 0) == 1) continue;
            JSONArray s = o.optJSONArray("s");
            if (s == null) continue;
            for (int j = 0; j < s.length(); j++) if (s.optJSONObject(j).optInt("f", 0) == 0) return new int[] { i, j };
        }
        return null;
    }

    /** Mesmo texto do app (infoDesc) para depois de marcar uma série do item i. */
    private static String infoDepois(JSONObject pl, int i) {
        JSONArray it = pl.optJSONArray("it");
        JSONArray s = it.optJSONObject(i).optJSONArray("s");
        for (int j = 0; j < s.length(); j++) if (s.optJSONObject(j).optInt("f", 0) == 0) return s.optJSONObject(j).optString("px", "");
        for (int nx = i + 1; nx < it.length(); nx++) {
            JSONObject o = it.optJSONObject(nx);
            if (itemFeito(o)) continue;
            JSONArray s2 = o.optJSONArray("s");
            for (int k = 0; s2 != null && k < s2.length(); k++)
                if (s2.optJSONObject(k).optInt("f", 0) == 0)
                    return "Próximo: " + o.optString("n", "") + " · " + s2.optJSONObject(k).optString("px", "").replaceFirst("^Próxima: ", "");
        }
        return "Último exercício feito";
    }

    private static void textosDe(JSONObject st, JSONObject pl, int i, int j) throws JSONException {
        JSONObject o = pl.optJSONArray("it").optJSONObject(i), x = o.optJSONArray("s").optJSONObject(j);
        st.put("tit", o.optString("n", "")).put("txt", x.optString("x1", ""))
            .put("horaTit", x.optString("h1", "")).put("horaTxt", x.optString("h2", ""));
    }

    private static void cancelarAvisos(Context c) {
        cancelarAlarme(c, A_FIM, RC_FIM);
        cancelarAlarme(c, A_REP, RC_REP);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) { nm.cancel(NID_FIM); nm.cancel(NID_REP); }
    }

    /** Estado vindo do JavaScript (app vivo). Se o JS ainda não viu uma mudança feita pela notificação (seq menor) ou ainda não aplicou eventos, o que está aqui é mantido. */
    static synchronized JSONObject atualizar(Context c, JSONObject p) {
        teste = false;
        JSONObject st = ler(c);
        long seqN = st.optLong("seq", 0), seqJ = p.optLong("seq", 0), ack = p.optLong("ack", 0);
        boolean mesmoTreino = p.optString("treino", "").equals(st.optString("treino", ""));
        JSONObject n = new JSONObject();
        try {
            // eventos que o JS ainda não aplicou
            JSONArray evK = new JSONArray();
            JSONArray evN = mesmoTreino ? st.optJSONArray("ev") : null;
            for (int q = 0; evN != null && q < evN.length(); q++) if (evN.optJSONObject(q).optLong("id", 0) > ack) evK.put(evN.optJSONObject(q));
            boolean pendEv = evK.length() > 0;
            String[] campos = { "treino", "tit", "txt", "info", "horaTit", "horaTxt", "canal", "fimTit", "fimTxt" };
            for (String f : campos) n.put(f, p.optString(f, ""));
            n.put("fundo", p.optBoolean("fundo", false));
            n.put("seq", Math.max(seqN, seqJ));
            n.put("evn", mesmoTreino ? st.optLong("evn", 0) : 0);
            n.put("ult", mesmoTreino ? st.optLong("ult", 0) : 0);
            n.put("ev", evK);
            JSONObject plJ = p.optJSONObject("pl");
            if (plJ != null) n.put("pl", plJ);
            if (mesmoTreino && pendEv) {
                // o JS ainda não aplicou o que a notificação fez: o ponteiro e o descanso daqui mandam
                for (String f : new String[] { "tit", "txt", "info", "horaTit", "horaTxt" }) n.put(f, st.optString(f, ""));
                if (st.optJSONObject("pl") != null) n.put("pl", st.optJSONObject("pl"));
                n.put("modo", st.optString("modo", "serie"));
                n.put("fim", st.optLong("fim", 0));
                n.put("tot", st.optLong("tot", 0));
                n.put("rep", st.optBoolean("rep", false));
                n.put("repFim", st.optLong("repFim", 0));
                n.put("pulado", st.optBoolean("pulado", false));
                if (st.optJSONObject("und") != null) n.put("und", st.optJSONObject("und"));
            } else if (mesmoTreino && seqJ < seqN) {
                // o JS ainda não aplicou o que o botão fez: o descanso daqui manda
                n.put("modo", st.optString("modo", p.optString("modo", "serie")));
                n.put("fim", st.optLong("fim", 0));
                n.put("tot", st.optLong("tot", 0));
                n.put("rep", st.optBoolean("rep", false));
                n.put("repFim", st.optLong("repFim", 0));
                n.put("pulado", st.optBoolean("pulado", false));
            } else {
                n.put("modo", p.optString("modo", "serie"));
                n.put("fim", p.optLong("fim", 0));
                n.put("tot", p.optLong("tot", 0));
                n.put("rep", p.optBoolean("rep", false));
                n.put("repFim", p.optLong("repFim", 0));
                n.put("pulado", false);
            }
            // "Desfazer série" só continua valendo se o JS não mexeu em mais nada além de aplicar o que veio daqui
            JSONObject und = st.optJSONObject("und");
            if (mesmoTreino && !pendEv && und != null && plJ != null) {
                try {
                    JSONObject sj = plJ.optJSONArray("it").optJSONObject(und.optInt("i")).optJSONArray("s").optJSONObject(und.optInt("j"));
                    if (sj.optInt("f", 0) == 1 && sj.optInt("v", 0) == 1 && contarFeitas(plJ) == contarFeitas(st.optJSONObject("pl"))) n.put("und", und);
                } catch (Throwable e) { /* plano diferente: não desfaz */ }
            }
        } catch (JSONException e) { return st; }
        boolean voltou = st.optBoolean("fundo", false) && !n.optBoolean("fundo", false);
        gravar(c, n);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        boolean novoDesc = "descanso".equals(n.optString("modo")) && n.optLong("fim", 0) != st.optLong("fim", 0);
        if (nm != null && (voltou || novoDesc)) { nm.cancel(NID_FIM); nm.cancel(NID_REP); } // como hoje: voltar à tela ou começar outro descanso tira os avisos já entregues
        try { mostrar(c, n); } catch (Throwable e) { registrar("erro ao mostrar: " + curto(e)); }
        try { agendar(c, n); } catch (Throwable e) { if ("ok".equals(ultRes)) ultRes = "ok, mas o alarme falhou: " + curto(e); }
        return n;
    }

    /** Botão "Série feita": marca a próxima série do plano, anota o evento e começa o descanso (mesmas regras do app). Não grava carga nem repetições. */
    private static void serieFeita(Context c, JSONObject st, long agora) throws JSONException {
        JSONObject pl = st.optJSONObject("pl");
        String modo = st.optString("modo", "");
        if (pl == null || !("serie".equals(modo) || "hora".equals(modo))) return;
        if (agora - st.optLong("ult", 0) < 3000) return; // toque duplo sem querer
        int[] p = prox(pl);
        if (p == null) return;
        JSONArray its = pl.optJSONArray("it");
        JSONObject it = its.optJSONObject(p[0]);
        int a0 = pl.optInt("a", -1);
        it.optJSONArray("s").optJSONObject(p[1]).put("f", 1).put("v", 1);
        if (itemFeito(it)) for (int nx = p[0] + 1; nx < its.length(); nx++) if (!itemFeito(its.optJSONObject(nx))) { pl.put("a", nx); break; }
        long id = st.optLong("evn", 0) + 1;
        JSONArray ev = st.optJSONArray("ev");
        if (ev == null) ev = new JSONArray();
        ev.put(new JSONObject().put("id", id).put("t", agora).put("k", "f").put("i", p[0]).put("j", p[1]).put("ex", it.optString("ex", "")).put("a0", a0));
        st.put("ev", ev).put("evn", id).put("ult", agora);
        st.put("und", new JSONObject().put("id", id).put("i", p[0]).put("j", p[1]).put("a0", a0));
        boolean tudo = tudoFeito(pl);
        int[] q = prox(pl);
        cancelarAvisos(c);
        st.put("rep", false).put("repFim", 0).put("pulado", false).put("fim", 0).put("tot", 0);
        if (q == null) {
            st.put("modo", "fim");
            if (!pl.optString("fx", "").isEmpty()) st.put("fimTit", "Treino completo").put("fimTxt", pl.optString("fx"));
            st.put("tit", st.optString("fimTit", "Treino completo")).put("txt", st.optString("fimTxt", ""));
            st.put("horaTit", st.optString("fimTit", "")).put("horaTxt", st.optString("fimTxt", ""));
        } else {
            textosDe(st, pl, q[0], q[1]);
            if (!tudo && pl.optBoolean("auto", true)) {
                int d = Math.max(1, it.optInt("d", 60));
                long fim = agora + d * 1000L;
                st.put("modo", "descanso").put("fim", fim).put("tot", d).put("info", infoDepois(pl, p[0]));
                if (pl.optBoolean("rp", false)) st.put("rep", true).put("repFim", fim);
            } else {
                st.put("modo", "serie");
            }
        }
        st.put("seq", st.optLong("seq", 0) + 1);
        gravar(c, st);
        agendar(c, st);
        mostrar(c, st);
        ForjaAjustesPlugin.avisarTreino(st);
    }

    /** Botão "Desfazer série": só se for a última série marcada aqui e ainda estiver sem repetições; senão não faz nada e avisa de leve. */
    private static void desfazerSerie(Context c, JSONObject st, long agora) throws JSONException {
        JSONObject pl = st.optJSONObject("pl"), u = st.optJSONObject("und");
        boolean ok = pl != null && u != null && "descanso".equals(st.optString("modo", "")) && u.optLong("id", -1) == st.optLong("evn", 0);
        JSONObject sj = null;
        if (ok) {
            try { sj = pl.optJSONArray("it").optJSONObject(u.optInt("i")).optJSONArray("s").optJSONObject(u.optInt("j")); } catch (Throwable e) { sj = null; }
            ok = sj != null && sj.optInt("f", 0) == 1 && sj.optInt("v", 0) == 1;
        }
        if (!ok) {
            try { Toast.makeText(c, "Não deu para desfazer", Toast.LENGTH_SHORT).show(); } catch (Throwable e) { /* sem aviso */ }
            if (u != null && !"descanso".equals(st.optString("modo", ""))) { st.remove("und"); gravar(c, st); mostrar(c, st); }
            return;
        }
        int i = u.optInt("i"), j = u.optInt("j"), a0 = u.optInt("a0", -1);
        sj.put("f", 0).put("v", 0);
        pl.put("a", a0);
        long id = st.optLong("evn", 0) + 1;
        JSONArray ev = st.optJSONArray("ev");
        if (ev == null) ev = new JSONArray();
        ev.put(new JSONObject().put("id", id).put("t", agora).put("k", "d").put("i", i).put("j", j)
            .put("ex", pl.optJSONArray("it").optJSONObject(i).optString("ex", "")).put("a0", a0));
        st.put("ev", ev).put("evn", id).put("ult", 0).remove("und");
        cancelarAvisos(c);
        textosDe(st, pl, i, j);
        st.put("modo", "hora").put("fim", 0).put("tot", 0).put("rep", false).put("repFim", 0).put("pulado", true);
        st.put("seq", st.optLong("seq", 0) + 1);
        gravar(c, st);
        mostrar(c, st);
        ForjaAjustesPlugin.avisarTreino(st);
    }

    static synchronized void limpar(Context c) {
        teste = false;
        geracao++;
        cancelarAlarme(c, A_FIM, RC_FIM);
        cancelarAlarme(c, A_REP, RC_REP);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) { nm.cancel(NID_TREINO); nm.cancel(NID_FIM); nm.cancel(NID_REP); }
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove(K).commit();
    }

    // ===== alarmes =====
    private static PendingIntent pi(Context c, String acao, int rc, long fim) {
        Intent i = new Intent(c, ForjaTreinoReceiver.class).setAction(acao).putExtra("fim", fim);
        return PendingIntent.getBroadcast(c, rc, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void cancelarAlarme(Context c, String acao, int rc) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(pi(c, acao, rc, 0));
    }

    private static void alarme(Context c, String acao, int rc, long quando, long fim) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent p = pi(c, acao, rc, fim);
        boolean exato = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        if (exato) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
    }

    /** Idempotente: um alarme por ação (mesmo requestCode), sempre substituído. */
    private static void agendar(Context c, JSONObject st) {
        long fim = st.optLong("fim", 0), agora = System.currentTimeMillis();
        boolean desc = "descanso".equals(st.optString("modo")) && fim > agora;
        if (desc) alarme(c, A_FIM, RC_FIM, fim, fim); else cancelarAlarme(c, A_FIM, RC_FIM);
        long rf = st.optLong("repFim", 0);
        if (st.optBoolean("rep", false) && rf > 0 && rf + 20000 > agora) alarme(c, A_REP, RC_REP, rf + 20000, rf);
        else cancelarAlarme(c, A_REP, RC_REP);
    }

    // ===== notificação fixa =====
    private static PendingIntent abrirApp(Context c) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (i == null) i = new Intent(c, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, RC_ABRIR, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Notification.Action acao(Context c, String titulo, String acao, int rc) {
        Notification.Action.Builder b = new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_stat_forja), titulo, pi(c, acao, rc, 0));
        if (Build.VERSION.SDK_INT >= 31) b.setAuthenticationRequired(false); // funciona sem desbloquear
        return b.build();
    }

    /** Publica a notificação fixa e guarda o resultado (ok ou o motivo) para o diagnóstico. */
    static String mostrar(Context c, JSONObject st) {
        String r;
        try {
            r = publicar(c, st);
        } catch (Throwable e) {
            r = "erro ao publicar: " + curto(e);
        }
        registrar(r);
        return r;
    }

    private static String publicar(Context c, JSONObject st) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return "sem acesso ao gerenciador de notificações";
        if (st.optString("treino", "").isEmpty()) return "sem treino no estado";
        ultBruto = bruto(c, "na tentativa");
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = nm.getNotificationChannel(CANAL_TREINO);
            if (ch == null) { criarCanal(c, nm); ch = nm.getNotificationChannel(CANAL_TREINO); }
            if (ch == null) return "canal Treino não existe";
            if (ch.getImportance() == NotificationManager.IMPORTANCE_NONE) return "canal Treino desligado";
        }
        long fim = st.optLong("fim", 0);
        String modo = st.optString("modo", "serie");
        if ("descanso".equals(modo) && fim <= System.currentTimeMillis()) modo = "hora";
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CANAL_TREINO) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_stat_forja).setOngoing(true).setOnlyAlertOnce(true).setAutoCancel(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(abrirApp(c)).setCategory(Notification.CATEGORY_PROGRESS);
        if ("descanso".equals(modo)) {
            b.setContentTitle(st.optString("tit")).setContentText(st.optString("info"))
                .setWhen(fim).setShowWhen(true).setUsesChronometer(true);
            if (Build.VERSION.SDK_INT >= 24) b.setChronometerCountDown(true);
            b.addAction(acao(c, "+30 s", A_MAIS, RC_MAIS));
            b.addAction(acao(c, "Pular descanso", A_PULAR, RC_PULAR));
            JSONObject u = st.optJSONObject("und");
            if (u != null && u.optLong("id", -1) == st.optLong("evn", 0)) b.addAction(acao(c, "Desfazer série", A_DESF, RC_DESF));
        } else if ("hora".equals(modo)) {
            b.setContentTitle(st.optString("horaTit")).setContentText(st.optString("horaTxt")).setShowWhen(false).setUsesChronometer(false);
            if (prox(st.optJSONObject("pl")) != null) b.addAction(acao(c, "Série feita", A_FEITA, RC_FEITA));
        } else if ("fim".equals(modo)) {
            b.setContentTitle(st.optString("fimTit")).setContentText(st.optString("fimTxt")).setShowWhen(false).setUsesChronometer(false);
        } else {
            b.setContentTitle(st.optString("tit")).setContentText(st.optString("txt")).setShowWhen(false).setUsesChronometer(false);
            if (prox(st.optJSONObject("pl")) != null) b.addAction(acao(c, "Série feita", A_FEITA, RC_FEITA));
        }
        try {
            nm.notify(NID_TREINO, b.build());
        } catch (Throwable e) {
            return "notify() lançou " + curto(e);
        }
        // confere de novo um instante depois: o sistema publica de forma assíncrona
        final long g = ++geracao;
        final Context app = c.getApplicationContext();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (g != geracao) return;
            NotificationManager m = app.getSystemService(NotificationManager.class);
            if (!ativa(m)) {
                boolean on = m != null && m.areNotificationsEnabled();
                ultRes = "publicada mas não aparece em getActiveNotifications" + (on ? "" : " (o Android diz que as notificações do app estão desligadas)");
                ultQuando = System.currentTimeMillis();
            }
        }, 1500);
        return "ok";
    }

    /** Teste do diagnóstico: publica a 4210 com texto de exemplo, sem depender de treino nem do JavaScript. */
    static String testar(Context c) {
        JSONObject st = new JSONObject();
        try {
            st.put("treino", "teste").put("modo", "serie").put("tit", "Teste do Forja")
                .put("txt", "Teste · Série 1 de 3 · 40 kg × 10");
        } catch (JSONException e) { return "erro: " + curto(e); }
        teste = true;
        return mostrar(c, st);
    }

    /** Tira a notificação de teste; se houver treino de verdade, mostra a dele de volta. */
    static void removerTeste(Context c) {
        teste = false;
        geracao++;
        JSONObject st = ler(c);
        if (!st.optString("treino", "").isEmpty()) { mostrar(c, st); return; }
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(NID_TREINO);
    }

    private static void aviso(Context c, int id, String titulo, String texto, String canal) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (canal == null || canal.isEmpty()) canal = ForjaAjustesPlugin.CANAL_FORTE;
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, canal) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_stat_forja).setContentTitle(titulo).setContentText(texto).setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(abrirApp(c)).setCategory(Notification.CATEGORY_ALARM);
        try { nm.notify(id, b.build()); } catch (SecurityException e) { /* sem permissão */ }
    }

    // ===== receptor (botões e alarmes) =====
    static synchronized void receber(Context c, Intent it) {
        String a = it.getAction();
        if (a == null) return;
        JSONObject st = ler(c);
        if (st.optString("treino", "").isEmpty()) return;
        long agora = System.currentTimeMillis(), fim = st.optLong("fim", 0);
        boolean desc = "descanso".equals(st.optString("modo")) && fim > agora;
        try {
            if (A_FIM.equals(a)) {
                if (!"descanso".equals(st.optString("modo")) || it.getLongExtra("fim", -1) != fim) return; // alarme velho
                st.put("modo", "hora");
                gravar(c, st);
                mostrar(c, st);
                if (st.optBoolean("fundo", false)) {
                    String info = st.optString("info", "");
                    aviso(c, NID_FIM, "Descanso acabou", info.isEmpty() ? "Hora da próxima série" : info, st.optString("canal"));
                }
            } else if (A_REP.equals(a)) {
                if (!st.optBoolean("rep", false) || it.getLongExtra("fim", -1) != st.optLong("repFim", 0)) return;
                st.put("rep", false);
                gravar(c, st);
                aviso(c, NID_REP, "Descanso acabou", "Descanso acabou. Próxima série?", st.optString("canal"));
            } else if (A_MAIS.equals(a)) {
                if (!desc) return;
                long nf = Math.max(fim, agora) + 30000;
                st.put("fim", nf);
                if (st.optBoolean("rep", false)) st.put("repFim", nf);
                st.put("tot", Math.max(st.optLong("tot", 0), (nf - agora + 999) / 1000));
                st.put("seq", st.optLong("seq", 0) + 1);
                gravar(c, st);
                agendar(c, st);
                mostrar(c, st);
                ForjaAjustesPlugin.avisarTreino(st);
            } else if (A_FEITA.equals(a)) {
                serieFeita(c, st, agora);
            } else if (A_DESF.equals(a)) {
                desfazerSerie(c, st, agora);
            } else if (A_PULAR.equals(a)) {
                if (!desc) return;
                st.put("modo", "hora");
                st.put("fim", 0);
                st.put("rep", false);
                st.put("repFim", 0);
                st.put("pulado", true);
                st.put("seq", st.optLong("seq", 0) + 1);
                gravar(c, st);
                cancelarAlarme(c, A_FIM, RC_FIM);
                cancelarAlarme(c, A_REP, RC_REP);
                NotificationManager nm = c.getSystemService(NotificationManager.class);
                if (nm != null) { nm.cancel(NID_FIM); nm.cancel(NID_REP); }
                mostrar(c, st);
                ForjaAjustesPlugin.avisarTreino(st);
            }
        } catch (JSONException e) { /* estado inválido: ignora */ }
    }
}
