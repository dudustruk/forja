# Forja: app pessoal de treino de academia

> Este repositório é **público** (o GitHub Pages grátis exige). Por isso nada pessoal entra aqui: onde aparece `SEU-USUARIO` vale o usuário do GitHub do dono. Nenhum dado do dono (nome, foto, pesos, medidas, treinos) pode ir para o repositório; quem instala o app começa limpo.

App web de uso pessoal do dono deste PC: ficha de treino, registro de séries e cargas, biblioteca de exercícios com fotos e evolução. O dono é leigo em programação e usa Windows. Explique tudo em português simples, sem jargão.

## Como abrir
- **No PC:** dê dois cliques em `index.html`. Não tem instalação nem build: é HTML, CSS e JavaScript puro.
- **No celular (Android), versão web:** o app fica publicado em https://SEU-USUARIO.github.io/forja/ (GitHub Pages, repositório `SEU-USUARIO/forja`, branch `main`, raiz). O dono instalou pelo Chrome ("Instalar app"). Os treinos dele ficam só no celular, no `localStorage` desse endereço.
- **No celular (Android), aplicativo de verdade (.apk):** é o mesmo app embrulhado com o Capacitor (appId `app.forja.treino`). Vira a versão principal. Link fixo para baixar: https://github.com/SEU-USUARIO/forja/releases/latest/download/forja.apk. **Os treinos do aplicativo ficam separados dos da versão web** (o aplicativo guarda os dados no endereço interno `https://localhost`). Para levar os treinos da web para o aplicativo: Fazer backup na web e Restaurar backup no aplicativo.

## Arquivos
- `index.html`: o app inteiro (estilos, telas e lógica).
- `exercicios.json`: lista de exercícios (nome, grupo, passos, erros comuns, dica, imagem).
- `exercicios.js`: a mesma lista em formato `window.FORJA_EX=[...]`. Existe porque o navegador bloqueia `fetch` em arquivo aberto com duplo clique. **Sempre que mudar `exercicios.json`, gere de novo o `exercicios.js` com o mesmo conteúdo.**
- `img/`: fotos dos exercícios (posição inicial e final lado a lado, 960×320, WebP). Fonte: Free Exercise DB (domínio público).
- `manifest.webmanifest` e os ícones `icon-192.png`, `icon-512.png`, `icon-maskable-512.png` e `apple-touch-icon.png`: deixam o app instalável no celular.
- `fonts/`: fonte Inter, só os pesos 400, 500 e 600 (arquivos `.woff2`, licença OFL, com o texto da licença junto). O app a carrega daqui, sem depender do Google Fonts. Não há mais Inter Tight nem peso 700.
- `referencia-visual/`: só existe no PC, são as duas telas de referência do visual (`inicio.html`, `treino.html`). Não entra no app nem no repositório do aplicativo (o `scripts/build.js` copia uma lista fixa).
- `package.json`, `package-lock.json`, `capacitor.config.json`: projeto do aplicativo Android (Capacitor 9). Só servem para montar o .apk; a versão web não usa.
- `scripts/build.js`: o `npm run build`. Copia para `www/` só os arquivos que o aplicativo usa (index.html, exercicios.js, exercicios.json, manifest, ícones, `img/`, `fonts/`). **Se criar um arquivo novo que o app use, acrescente na lista desse script.**
- `www/`: pasta **gerada** pelo build. Está no `.gitignore`. Nunca edite nada aqui.
- `android/`: projeto Android (fica no repositório). Os ícones do aplicativo foram gerados com `@capacitor/assets` a partir de `resources/`. Em `android/app/build.gradle`, o `versionCode` e a assinatura vêm de variáveis de ambiente (o GitHub preenche).
- `.github/workflows/montar-apk.yml`: monta o .apk assinado a cada push na `main`. **Não renomeie este arquivo** (o número da execução, que vira o versionCode, voltaria para 1 e as versões novas não instalariam por cima).
- `.nojekyll`: deixa o GitHub Pages servir os arquivos como estão.
- `sw.js`: faz o app abrir sem internet (só na versão web; dentro do aplicativo ele não é registrado). A página e o `exercicios.js` vêm primeiro da internet (para pegar a versão nova); fotos, ícones e fontes vêm da cópia guardada. Não guarda nem apaga os treinos.

## Como sai uma versão nova do aplicativo (.apk)
1. Edite o app normalmente nos arquivos da raiz (`index.html` etc.). Aumente `VERSAO` no `index.html`.
2. Envie tudo para `SEU-USUARIO/forja`, branch `main`. Isso atualiza **o site (1 a 2 minutos)** e **dispara a montagem do .apk** (uns 5 a 10 minutos). Veja o andamento na aba Actions do repositório.
3. Quando terminar, aparece uma Release nova (tag `v1.0.<número da execução>`) com o arquivo `forja.apk`. O número da execução vira o `versionCode`, então sempre sobe e dá para instalar por cima sem perder os treinos.
4. No celular, baixe o `forja.apk` pelo link fixo acima e instale por cima do que já está instalado.
Testar o app localmente (precisa do Node 24): `npm install`, `npm run sync` (copia o app para o projeto Android). Montar o .apk exige o Android SDK; normalmente deixe isso para o GitHub Actions.

**A keystore (chave de assinatura) NUNCA vai para o repositório.** Ela e as senhas estão em `uma pasta `forja-chave` fora do projeto, no PC do dono` e, no GitHub, nos Secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` e `ANDROID_KEY_PASSWORD`. O `.gitignore` bloqueia `*.keystore`, `*.jks` e `keystore.properties`. **Se o dono perder a keystore, as próximas versões não instalam por cima da atual.** Não mude o `appId` (`app.forja.treino`) pelo mesmo motivo.

## Dentro do aplicativo (código nativo)
O `index.html` detecta o aplicativo com `NATIVO` (`window.Capacitor.isNativePlatform()`) e usa os plugins por `PL('Nome')` (sem empacotador). Só quando `NATIVO` for verdadeiro:
- o service worker não é registrado;
- "Fazer backup" salva em Documents (`forja-backup-AAAA-MM-DD.json`) com `@capacitor/filesystem` e abre o compartilhar do Android com `@capacitor/share`; se Documents falhar, guarda no cache e compartilha mesmo assim;
- "manter a tela ligada" usa `@capacitor-community/keep-awake`; a vibração do fim do descanso usa `@capacitor/haptics` (3 vibrações). As opções de Ferramentas e ajustes continuam valendo;
- o seletor "Restaurar backup" aceita qualquer arquivo.
- **Fim do descanso com a tela bloqueada:** quando o app sai da tela (`@capacitor/app`, `appStateChange`, e também `visibilitychange`) com um descanso rodando, `agendarFim()` agenda pelo `@capacitor/local-notifications` (id 4201) a notificação "Descanso acabou" para o segundo exato do fim, com `allowWhileIdle`. Ao voltar, `aoVoltar()` cancela, e o app não vibra junto se o fim já passou (nunca vibra duas vezes). Pular, concluir ou descartar o treino também cancelam. Se o app for reaberto antes do fim, o descanso volta na tela.
- O canal "Descanso" (vibra, sem som, aparece na tela bloqueada) é criado em Java no `MainActivity` pelo plugin próprio `ForjaAjustesPlugin.java`, que também informa o estado (`estado()`) e abre as telas de permissão (`abrirNotificacoes()`, `abrirAlarmes()`). Não crie esse canal pelo JavaScript (o plugin de notificações não deixa tirar o som).
- Alarme exato: o `AndroidManifest.xml` declara `USE_EXACT_ALARM` (liberada ao instalar; serve para apps de cronômetro fora da Play Store). Ícone da notificação: `res/drawable/ic_stat_forja.xml`.
- A permissão de notificação é pedida no primeiro treino (`S.cfg.pediuNotif`). Ferramentas e ajustes mostra "Vibração com a tela bloqueada" com Liberar e Testar vibração (id 4202, em 10 s).
- Ao marcar a última série que faltava no treino, não há descanso: aparece "Treino completo!" com "Concluir treino" e "Ainda não".
Na versão web tudo continua como era. Links externos (YouTube) abrem no navegador do celular (comportamento padrão do Capacitor).

## Como publicar uma melhoria no celular (versão web)
1. Aumente `VERSAO` no `index.html` (formato `AAAA.MM.DD`, ou `AAAA.MM.DD.2` se houver mais de uma no mesmo dia). Ela aparece em Ferramentas e ajustes, para o dono conferir que a atualização chegou.
2. Se mudar `sw.js`, fotos, ícones ou fontes, troque também o nome `CACHE` no `sw.js` (por exemplo, `forja-v1` para `forja-v2`).
3. Envie todos os arquivos para o repositório `SEU-USUARIO/forja`, branch `main`, sem apagar nada que já existe lá. O site atualiza em 1 ou 2 minutos.
4. No celular, basta abrir o app com internet. Se não aparecer na primeira vez, fechar e abrir de novo.
Nunca mude o endereço do site nem o nome do repositório: os dados do celular ficam presos a esse endereço e sumiriam do app.

## Aparência (claro / escuro)
- Opção em Ferramentas e ajustes > "Aparência": Claro, Escuro, Seguir o celular. Fica em `S.cfg.tema` (`"claro"`, `"escuro"` ou `"auto"`). **O padrão é `"claro"`**, inclusive para quem já tinha ajustes salvos sem esse campo.
- Um pequeno script no `<head>` do `index.html` lê `forja.cfg` e põe `data-theme` e `color-scheme` no `<html>` antes de o app desenhar (sem piscar). `window.forjaTema(t)` troca na hora; no modo `auto` acompanha o celular ao vivo.
- No aplicativo Android, `barras()` (em `index.html`) ajusta a barra de cima (`@capacitor/status-bar`) e a de baixo (`SystemBars` do Capacitor) a cada troca: claro = fundo branco e ícones escuros; escuro = #0A0A0A e ícones claros.
- Android: `capacitor.config.json` com fundo #FFFFFF; em `android/app/src/main/res/values/styles.xml` o tema do app é claro, com `forceDarkAllowed` falso (o Android não escurece sozinho) e a abertura (splash) branca.

## Corpo (peso, calorias e proteína)
- A tela do Corpo fica **dentro de Evolução, na aba "Corpo"**: no topo peso/calorias/proteína (cartão "Hoje" `#cp-hoje`, gráfico, tendência, médias, histórico), embaixo as medidas (`#cp-med`). Não existe item "Corpo" no menu; o endereço antigo `#corpo` redireciona para Evolução > Corpo. `irCorpo('hoje'|'med')` abre essa aba e rola até o cartão "Hoje" ou até as medidas. O código é `corpoHtml()` + `corpoLigar()` (chamados por `vEvo`).
- Dados em `forja.corpo`: lista de `{d:"AAAA-MM-DD", peso, kcal, prot}` (cada um pode ser `null`), um registro por dia (salvar de novo no mesmo dia edita). O dia é sempre a data local do celular (`hoje()`), nunca UTC. Limites: peso 30–300 kg, kcal 0–10000, proteína 0–500 g.
- **O peso é registrado só na tela Corpo.** O formulário de medidas (Evolução > Corpo) não tem mais o campo de peso; os pesos antigos de `forja.medidas` continuam intactos e aparecem na tabela/gráfico antigos.
- Na primeira abertura desta versão, `migrarPesos()` COPIA os pesos de `forja.medidas` para `forja.corpo` (só em datas sem registro) e marca `S.cfg.corpoMigrado`. Restaurar backup antigo (sem `corpo`) também copia os pesos das medidas, sem sobrescrever datas existentes.
- `S.cfg` ganhou `metaProt` (padrão 130), `metaKcal` (opcional), `cinturaAdiada` (data até quando o lembrete da cintura fica escondido) e `corpoMigrado`.
- Contas puras (sem tela) ficam juntas antes de `// ===== dados =====`: `tendencia` (média móvel exponencial, fator `CORPO_ALFA=0.2`), `resumoPeso`, `gastoEstimado` (7700 kcal/kg), `media7`, `lerCampos`, `corpoLimpo`, `copiarPesos`. Expostas em `window.FORJA_CORPO` só para testes.
- `cinturaAdiada` continua no `cfg` mas **não é mais usado** (o botão "Depois" foi removido).

## Início e perfil
- Menu de baixo com 5 itens: Início, Ficha, Treinar (botão central), Catálogo, Evolução. Na barra de baixo do celular "Exercícios" aparece como "Catálogo" (no computador, na lateral, continua "Exercícios"). Ajustes fica na engrenagem.
- Ordem do Início: cabeçalho (foto ou inicial ou ícone, "Olá, {nome}", data por extenso, engrenagem; no celular o `.topbar` fica escondido só no Início, por `html[data-rota=inicio]`), próximo treino, grade 2×2 (`gradeInicio()`), atalhos, calendário da semana, evolução de carga, resumos, treinos, recuperação, recordes.
- Grade: **Peso** (tendência + kg/sem, selo verde só no ritmo bom; abre Evolução > Corpo no "Hoje"), **Semana** (anel com treinos feitos / meta; abre Histórico), **Proteína** (hoje / meta com barra; abre o "Hoje"), **Água** (ver seção Água), **Cintura** (última + variação desde a anterior, selo verde se diminuiu; com a última medida há mais de 14 dias ou sem medidas aparece um ponto preto e "Medir"; abre as medidas). Sem dados mostram "—".
- Perfil: `S.cfg.nome` (texto, até 40) e `S.cfg.foto` (data URL JPEG 256×256, qualidade 0,8, uns 10–30 KB). Seção "Perfil" em Ferramentas e ajustes. `escolherFoto()` recorta o centro quadrado, e só troca a foto se o `localStorage` aceitar; sem espaço ou arquivo inválido mantém a anterior e avisa. Nome e foto entram no backup junto com o `cfg`. Nome sempre passa por `esc()`; a foto só é usada se `fotoOk()` (data URL de imagem).

## Menu e textos
- Menu de baixo (celular): o item ativo ganha uma pílula de superfície (56×32 px) atrás do ícone, com peso 600. O botão Treinar do meio ganha um anel de 2 px (a 3 px de distância) quando a tela é Treinar; no computador o mesmo anel aparece no botão Treinar do menu lateral.
- O contorno do menu só aparece para quem usa o teclado (classe `teclado` no `<html>`, ligada ao apertar Tab/setas e desligada ao tocar).
- Não escreva textos que só explicam como usar a tela ou dizem o óbvio. Fique com informação real (números, metas, estado), avisos importantes e a ajuda do "?".

## Primeira abertura (configuração do Perfil)
- O app **não tem conta, login, senha nem servidor**. Tudo fica só no celular. Na tela se chama "Perfil", nunca "conta".
- Aparece **só quando o app está totalmente vazio**: sem ficha, sem treinos, sem registros do Corpo, sem medidas, sem exercícios próprios, sem treino em andamento, sem `nome` no `cfg` e sem `S.cfg.onboardOk`. Quem já tem dados não vê nada e `S.cfg.onboardOk=true` é marcado em silêncio (`verificarOnb()`).
- 4 telas em tela cheia (`#onb`, `abrirOnb()`/`renderOnb()`), barrinhas de progresso (4 px, enchem em 0,5 s), "Continuar" 52 px, "Pular" e "Voltar" de 44 px (voltar mantém o digitado; "Pular" avança um passo): 1 Boas-vindas ("Começar", "Já tenho um backup" usa o `importar()`), 2 Perfil (nome, foto opcional pela mesma `trocarFoto()` de Ajustes, peso atual 30–300, altura 100–250), 3 Objetivo (`massa`, `gordura` ou `recomp`; meta de proteína sugerida = 1,6 g/kg arredondada de 5 em 5, 130 sem peso), 4 Treino ("Usar o programa sugerido", "Montar o meu", "Começar vazio"). Não pergunta idade nem sexo.
- Grava só em `S.cfg`: `nome`, `foto`, `altura`, `objetivo`, `metaProt`, `onboardOk` (sem chaves novas no `localStorage`; entram no backup; backup antigo sem esses campos restaura normalmente). O peso digitado vira o primeiro registro de `forja.corpo` com a data **local** (`hoje()`).
- **Animações do onboarding (só visual):** cada tela é uma camada (`.onb-l`, `overflow-y:auto`, rola sozinha; nada corta conteúdo na vertical) que desliza 44 px com fade, 0,5 s, `cubic-bezier(.2,.8,.2,1)`; os itens (`.onb-it`) sobem 14 px com 80 ms entre eles; só `transform` e `opacity` (fora o traço do check final e a cor do contorno). Digitar ou escolher cartão **nunca** chama `renderOnb()` de novo (atualiza o elemento direto), para o campo não perder o foco. Ao focar um campo ele rola para o centro após 300 ms e 650 ms; `visualViewport` encolhe o `#onb` quando o teclado abre. Escolher cartão dá vibração leve (`Haptics.impact`, só no aplicativo). Com `prefers-reduced-motion` há só um fade de 0,15 s. Depois do último passo o app já grava tudo (`onbTreino()`, `onboardOk=true`) e só então mostra a tela "Tudo pronto" ("Perfil atualizado" no Refazer, que volta aos Ajustes).
- Pulando o passo 4, o Início mostra o cartão "Seu programa" com "Usar este programa" (`cartaoPrograma()`), sem foto.
- Ajustes > Perfil: Nome, Foto, Altura, Meta de proteína, Meta de calorias, Objetivo e "Refazer configuração inicial" (`abrirOnb('refazer')`: só os passos Perfil e Objetivo, já preenchidos; não apaga nada nem mexe na ficha). A antiga seção "Metas do corpo" foi unida ao Perfil.

## Água
- Dados em `forja.agua`: lista de `{d:"AAAA-MM-DD", h:"HH:MM", ml}`, um registro por toque; o total do dia é a soma. Data e hora são sempre locais (`hoje()`), nunca UTC. Entra no backup; backup antigo sem `agua` restaura como lista vazia e nunca apaga a água que já existe (junta só os registros que faltam).
- `S.cfg`: `metaAgua` (ml, padrão 2500; tela em litros, aceita vírgula, 0,5 a 8), `garrafa` (padrão 700, 100 a 2000), `aguaAviso` (padrão true), `aguaIni`/`aguaFim` ("08:00"/"20:00"; início tem de ser antes do fim), `aguaInt` (60, 90, 120 ou 180 min, padrão 120), `pediuAgua` (já pediu a permissão de notificação).
- Contas puras (antes de `const S=`, expostas em `window.FORJA_AGUA` só para testes): `agHorarios`, `agTotal`, `agSerie`, `agMedia7`, `agFmtL`, `agLimpa`.
- Início: bloco "Água" (total em litros / meta, barra fina). A grade tem a regra `.gr>.tl:last-child:nth-child(odd){grid-column:1/-1}`: se o número de blocos for ímpar, o último ocupa as duas colunas (um bloco novo, como Cardio, entra sozinho).
- **Folha de baixo reutilizável:** `abrirFolha({titulo,html,aoFechar})` e `fecharFolha()`. Fundo escurecido, sobe com `transform`, X de 44 px, respeita `--sa-b`. O botão voltar do Android (e o gesto) fecha a folha, não o app: ela empilha um passo no histórico (`history.pushState`) e fecha no `popstate`. A folha da água é `abrirAgua()` / `aguaFolhaHtml()` / `aguaFolhaAtualiza()` (atualiza sem refazer a tela).
- Evolução > Corpo > seção "Água": gráfico de 7/30 dias, média dos últimos 7 dias (só dias com registro) e histórico de 14 dias; tocar no dia mostra os registros, cada um com apagar (pede confirmação). Ajustes > Água: meta, garrafa, avisos, horários, intervalo, "Testar aviso de água".
- **Avisos (só no aplicativo):** canal próprio "agua" (vibra, sem som, aparece na tela bloqueada), criado em Java no `ForjaAjustesPlugin` como o "descanso". Ids **2000 a 2899** (um por horário; o teste usa 2900, fora do que a sincronização apaga; não colide com 4201/4202). São notificações individuais para as **próximas 48 horas**: cada dia, no horário inicial e a cada intervalo até o final (inclusive), pulando o que já passou; se o total de hoje já bateu a meta, não agenda o resto de hoje. `aguaSync()` apaga todos os ids da água e agenda de novo ao abrir/voltar ao app, ao registrar/desfazer/apagar, ao mudar qualquer ajuste da água e quando vira o dia (percebido ao abrir). Sem permissão de notificação não agenda nada. Tocar na notificação abre a folha da água.
- **Sem alarme exato:** os avisos usam `isExactNotification:false` + `allowWhileIdle:true` (o plugin usa `setAndAllowWhileIdle`): chegam com o celular parado (Doze), podendo atrasar um pouco, e economizam bateria. Não troque por alarme exato.
- **Reiniciar o celular:** conferido no código do `@capacitor/local-notifications` 9.0.0: ele tem um receptor de boot (`LocalNotificationRestoreReceiver`, BOOT_COMPLETED) que reagenda os avisos salvos depois que o celular é desbloqueado. Ou seja, sobrevivem ao reinício. Aviso cujo horário passou com o celular desligado dispara uns 15 s depois de ligar (podem vir vários de uma vez); o app refaz tudo na próxima abertura.
- **Limite de 48 h:** se o dono ficar mais de 2 dias sem abrir o app, os avisos acabam e só voltam na próxima abertura.

## Margens do Android (barra de cima e de baixo)
- O app desenha por baixo das barras do sistema (Android 15). `capacitor.config.json` usa `plugins.SystemBars.insetsHandling:"css"` (confirmado no Capacitor 9.2 em `node_modules/@capacitor/core/system-bars.md`), que cria `--safe-area-inset-top/bottom`. No `:root`, `--sa-t` e `--sa-b` usam essas variáveis com `env(safe-area-inset-*)` de reserva. **Use sempre `--sa-t`/`--sa-b`, nunca `env()` direto.**
- Duas faixas fixas (`body::before` e `body::after`, z-index 25, fundo `var(--bg)`) cobrem as áreas das barras, para o conteúdo não passar por trás do relógio nem da barra de gestos.
- A cor dos ícones da barra de status (relógio, bateria, sinal) segue a **Aparência do app**, não o tema do Android: `barras()` roda ao abrir, ao voltar para o app (`visibilitychange`) e a cada troca de tema; `style:"LIGHT"` no config é o padrão do plugin (ícones escuros).

## Início (resumo das regras atuais)
- Cabeçalho: foto/inicial/ícone, "Olá, {primeiro nome}" (o nome inteiro fica em Ajustes) e a data por extenso. A linha acima do treino diz só "Próximo treino".
- Os blocos da grade (Peso, Semana, Proteína, Água, Cintura) têm a mesma estrutura e altura (140 px). Sem dado: Proteína mostra "0 / 130 g" com a barra; Cintura mostra "Sem medida" e o selo preto "Medir"; Peso sem variação mostra "Registrar hoje". Não há mais o pontinho preto.
- Atalhos: quatro botões separados em uma linha (Ficha, Histórico, Medidas, Anilhas), ícone em cima e nome embaixo, mínimo 56 px de altura.

## Regras
1. **Não perder dados.** Os dados ficam no `localStorage` com as chaves `forja.ficha`, `forja.sessoes`, `forja.medidas`, `forja.meta`, `forja.atual`, `forja.custom`, `forja.cfg`, `forja.corpo` e `forja.agua`. Não renomeie essas chaves nem os campos já existentes. Se precisar mudar o formato, converta os dados antigos ao carregar.
2. Mantenha o app em `index.html`, sem frameworks. O site (versão web) continua sem etapa de build: abre direto da raiz. O `npm run build` existe só para montar o aplicativo Android. Os únicos arquivos extras são os do app instalável, a pasta `fonts/` e os do projeto Android, listados acima. Nada é carregado de fora da internet própria do app.
3. Precisa funcionar bem no celular (a partir de 360 px de largura) e no computador. **Tamanhos:** botão principal 52 px de altura, botão "Feito" 56 px, raio 14 px. **Nenhum botão ou área de toque pode ficar abaixo de 44 px de altura (nem de largura)**, inclusive os "pequenos" (abas, pílulas de período, "+ Série", "Trocar", "Ver execução", "Concluir", +15/Pular). Se o visual precisar parecer menor, deixe o desenho menor, mas mantenha a área de toque com 44 px (com `min-height`, ou com `padding`/borda transparente, como nas classes `.btn.sm`, `.chip` e `.per`).
4. **Visual: preto e branco, estilo app financeiro.** Sem laranja, azul nem amarelo em lugar nenhum. Cores só pelas variáveis do `:root` (modo claro e escuro seguem o celular): claro = fundo #FFFFFF, superfícies #F4F4F4, linhas #EDEDED, texto #090909, texto secundário #5F5F5F, texto apagado #B1AEBB (só sobre fundo escuro ou itens desativados); escuro = fundo #0A0A0A, superfícies #1A1A1A, linhas #262626, texto #F5F5F5, secundário #A0A0A0. Positivo ("subiu a carga", "+X kg", recorde): texto #17703F sobre #E4F4EA (escuro: #5BD08A sobre #12301F). Perigo (descartar, excluir): só o texto em vermelho #B3261E, nunca fundo vermelho. Botão principal = cor do texto como fundo (preto no claro, branco no escuro). Seletores ativos = pílula preta com texto branco. Avisos (toasts) e o cartão de descanso = fundo preto, texto branco. Só a fonte Inter, só pesos 400, 500 e 600 (nunca 700 ou mais). Números de destaque grandes e finos (40 a 48 px, peso 400, `letter-spacing:-.03em`, unidade "kg" pequena e cinza ao lado), sempre com `font-variant-numeric:tabular-nums`. Título de tela 34 a 36 px peso 500. Ícones de traço fino (stroke-width 1.8). Gráficos: linha na cor do texto, 2 px, área em degradê, grade tracejada bem clara, último ponto = círculo branco com borda, balão escuro (#262626) com a data e os valores. Separe as seções com espaço em branco e linhas de 1 px, não com caixas grossas.
5. O código que usa `window.claude` (sincronizar com a conta, baixar arquivo, instalar como app) só funciona quando o app roda como artifact no claude.ai. Aberto do PC, ele não faz nada e o app usa o `localStorage`. Não apague esse código.
6. Todo texto vindo de dados (nomes, anotações) passa pela função `esc()` antes de entrar no HTML.
7. Antes de mudar algo grande, explique o plano em poucas linhas e espere a aprovação. Ao terminar, diga o que mudou e como testar.
8. Teste abrindo o `index.html` no navegador (a versão web precisa continuar funcionando igual depois de qualquer mudança feita para o aplicativo) e confira o console (F12) sem erros, na largura de celular e de computador. Para testar a parte instalável e sem internet, abra por um servidor local (por exemplo `python -m http.server`), porque com dois cliques ela fica desligada.
