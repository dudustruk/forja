# Forja: app pessoal de treino de academia

App web de uso pessoal do dono deste PC: ficha de treino, registro de séries e cargas, biblioteca de exercícios com fotos e evolução. O dono é leigo em programação e usa Windows. Explique tudo em português simples, sem jargão.

## Como abrir
- **No PC:** dê dois cliques em `index.html`. Não tem instalação nem build: é HTML, CSS e JavaScript puro.
- **No celular (Android), versão web:** o app fica publicado em https://dudustruk.github.io/forja/ (GitHub Pages, repositório `dudustruk/forja`, branch `main`, raiz). O dono instalou pelo Chrome ("Instalar app"). Os treinos dele ficam só no celular, no `localStorage` desse endereço.
- **No celular (Android), aplicativo de verdade (.apk):** é o mesmo app embrulhado com o Capacitor (appId `app.forja.treino`). Vira a versão principal. Link fixo para baixar: https://github.com/dudustruk/forja/releases/latest/download/forja.apk. **Os treinos do aplicativo ficam separados dos da versão web** (o aplicativo guarda os dados no endereço interno `https://localhost`). Para levar os treinos da web para o aplicativo: Fazer backup na web e Restaurar backup no aplicativo.

## Arquivos
- `index.html`: o app inteiro (estilos, telas e lógica).
- `exercicios.json`: lista de exercícios (nome, grupo, passos, erros comuns, dica, imagem).
- `exercicios.js`: a mesma lista em formato `window.FORJA_EX=[...]`. Existe porque o navegador bloqueia `fetch` em arquivo aberto com duplo clique. **Sempre que mudar `exercicios.json`, gere de novo o `exercicios.js` com o mesmo conteúdo.**
- `img/`: fotos dos exercícios (posição inicial e final lado a lado, 960×320, WebP). Fonte: Free Exercise DB (domínio público).
- `manifest.webmanifest` e os ícones `icon-192.png`, `icon-512.png`, `icon-maskable-512.png` e `apple-touch-icon.png`: deixam o app instalável no celular.
- `fonts/`: fontes Inter e Inter Tight (arquivos `.woff2`, licença OFL, com os textos de licença junto). O app as carrega daqui, sem depender do Google Fonts.
- `package.json`, `package-lock.json`, `capacitor.config.json`: projeto do aplicativo Android (Capacitor 9). Só servem para montar o .apk; a versão web não usa.
- `scripts/build.js`: o `npm run build`. Copia para `www/` só os arquivos que o aplicativo usa (index.html, exercicios.js, exercicios.json, manifest, ícones, `img/`, `fonts/`). **Se criar um arquivo novo que o app use, acrescente na lista desse script.**
- `www/`: pasta **gerada** pelo build. Está no `.gitignore`. Nunca edite nada aqui.
- `android/`: projeto Android (fica no repositório). Os ícones do aplicativo foram gerados com `@capacitor/assets` a partir de `resources/`. Em `android/app/build.gradle`, o `versionCode` e a assinatura vêm de variáveis de ambiente (o GitHub preenche).
- `.github/workflows/montar-apk.yml`: monta o .apk assinado a cada push na `main`. **Não renomeie este arquivo** (o número da execução, que vira o versionCode, voltaria para 1 e as versões novas não instalariam por cima).
- `.nojekyll`: deixa o GitHub Pages servir os arquivos como estão.
- `sw.js`: faz o app abrir sem internet (só na versão web; dentro do aplicativo ele não é registrado). A página e o `exercicios.js` vêm primeiro da internet (para pegar a versão nova); fotos, ícones e fontes vêm da cópia guardada. Não guarda nem apaga os treinos.

## Como sai uma versão nova do aplicativo (.apk)
1. Edite o app normalmente nos arquivos da raiz (`index.html` etc.). Aumente `VERSAO` no `index.html`.
2. Envie tudo para `dudustruk/forja`, branch `main`. Isso atualiza **o site (1 a 2 minutos)** e **dispara a montagem do .apk** (uns 5 a 10 minutos). Veja o andamento na aba Actions do repositório.
3. Quando terminar, aparece uma Release nova (tag `v1.0.<número da execução>`) com o arquivo `forja.apk`. O número da execução vira o `versionCode`, então sempre sobe e dá para instalar por cima sem perder os treinos.
4. No celular, baixe o `forja.apk` pelo link fixo acima e instale por cima do que já está instalado.
Testar o app localmente (precisa do Node 24): `npm install`, `npm run sync` (copia o app para o projeto Android). Montar o .apk exige o Android SDK; normalmente deixe isso para o GitHub Actions.

**A keystore (chave de assinatura) NUNCA vai para o repositório.** Ela e as senhas estão em `C:\Users\struck\Projetos\forja-chave\` e, no GitHub, nos Secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` e `ANDROID_KEY_PASSWORD`. O `.gitignore` bloqueia `*.keystore`, `*.jks` e `keystore.properties`. **Se o dono perder a keystore, as próximas versões não instalam por cima da atual.** Não mude o `appId` (`app.forja.treino`) pelo mesmo motivo.

## Dentro do aplicativo (código nativo)
O `index.html` detecta o aplicativo com `NATIVO` (`window.Capacitor.isNativePlatform()`) e usa os plugins por `PL('Nome')` (sem empacotador). Só quando `NATIVO` for verdadeiro:
- o service worker não é registrado;
- "Fazer backup" salva em Documents (`forja-backup-AAAA-MM-DD.json`) com `@capacitor/filesystem` e abre o compartilhar do Android com `@capacitor/share`; se Documents falhar, guarda no cache e compartilha mesmo assim;
- "manter a tela ligada" usa `@capacitor-community/keep-awake`; a vibração do fim do descanso usa `@capacitor/haptics` (3 vibrações). As opções de Ferramentas e ajustes continuam valendo;
- o seletor "Restaurar backup" aceita qualquer arquivo.
Na versão web tudo continua como era. Links externos (YouTube) abrem no navegador do celular (comportamento padrão do Capacitor).

## Como publicar uma melhoria no celular (versão web)
1. Aumente `VERSAO` no `index.html` (formato `AAAA.MM.DD`, ou `AAAA.MM.DD.2` se houver mais de uma no mesmo dia). Ela aparece em Ferramentas e ajustes, para o dono conferir que a atualização chegou.
2. Se mudar `sw.js`, fotos, ícones ou fontes, troque também o nome `CACHE` no `sw.js` (por exemplo, `forja-v1` para `forja-v2`).
3. Envie todos os arquivos para o repositório `dudustruk/forja`, branch `main`, sem apagar nada que já existe lá. O site atualiza em 1 ou 2 minutos.
4. No celular, basta abrir o app com internet. Se não aparecer na primeira vez, fechar e abrir de novo.
Nunca mude o endereço do site nem o nome do repositório: os dados do celular ficam presos a esse endereço e sumiriam do app.

## Regras
1. **Não perder dados.** Os dados ficam no `localStorage` com as chaves `forja.ficha`, `forja.sessoes`, `forja.medidas`, `forja.meta`, `forja.atual`, `forja.custom` e `forja.cfg`. Não renomeie essas chaves nem os campos já existentes. Se precisar mudar o formato, converta os dados antigos ao carregar.
2. Mantenha o app em `index.html`, sem frameworks. O site (versão web) continua sem etapa de build: abre direto da raiz. O `npm run build` existe só para montar o aplicativo Android. Os únicos arquivos extras são os do app instalável, a pasta `fonts/` e os do projeto Android, listados acima. Nada é carregado de fora da internet própria do app.
3. Precisa funcionar bem no celular (a partir de 360 px de largura) e no computador. Botões normais com 46 px de altura e botão "Feito" com 56 px. Os botões pequenos (`.btn.sm`) têm 38 px e só são usados para ações secundárias.
4. Mantenha o visual: grafite com laranja `#ff4d1a`, fonte Inter (texto e números) e Inter Tight (títulos), só pesos 400/500/600/700, raio 12 px nos botões e 16 px nos cartões, modo claro e escuro pelas variáveis CSS do `:root`.
5. O código que usa `window.claude` (sincronizar com a conta, baixar arquivo, instalar como app) só funciona quando o app roda como artifact no claude.ai. Aberto do PC, ele não faz nada e o app usa o `localStorage`. Não apague esse código.
6. Todo texto vindo de dados (nomes, anotações) passa pela função `esc()` antes de entrar no HTML.
7. Antes de mudar algo grande, explique o plano em poucas linhas e espere a aprovação. Ao terminar, diga o que mudou e como testar.
8. Teste abrindo o `index.html` no navegador (a versão web precisa continuar funcionando igual depois de qualquer mudança feita para o aplicativo) e confira o console (F12) sem erros, na largura de celular e de computador. Para testar a parte instalável e sem internet, abra por um servidor local (por exemplo `python -m http.server`), porque com dois cliques ela fica desligada.
