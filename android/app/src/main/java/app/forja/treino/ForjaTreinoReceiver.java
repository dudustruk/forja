package app.forja.treino;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Botões "+30 s" e "Pular descanso" da notificação do treino e alarmes do fim do descanso (4201) e do aviso repetido (4203). Funciona sem o JavaScript. */
public class ForjaTreinoReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        ForjaTreino.receber(context.getApplicationContext(), intent);
    }
}
