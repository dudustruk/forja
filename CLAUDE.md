# Forja: app pessoal de treino de academia

App web de uso pessoal do dono deste PC: ficha de treino, registro de séries e cargas, biblioteca de exercícios com fotos e evolução. O dono é leigo em programação e usa Windows. Explique tudo em português simples, sem jargão.

## Como abrir
- **No PC:** dê dois cliques em `index.html`. Não tem instalação nem build: é HTML, CSS e JavaScript puro.
- **No celular (Android), o uso principal:** o app fica publicado em https://dudustruk.github.io/forja/ (GitHub Pages, repositório `dudustruk/forja`, branch `main`, raiz). O dono instalou pelo Chrome ("Instalar app"). Os treinos dele ficam só no celular, no `localStorage` desse endereço.

## Arquivos
- `index.html`: o app inteiro (estilos, telas e lógica).
- `exercicios.json`: lista de exercícios (nome, grupo, passos, erros comuns, dica, imagem).
- `exercicios.js`: a mesma lista em formato `window.FORJA_EX=[...]`. Existe porque o navegador bloqueia `fetch` em arquivo aberto com duplo clique. **Sempre que mudar `exercicios.json`, gere de novo o `exercicios.js` com o mesmo conteúdo.**
- `img/`: fotos dos exercícios (posição inicial e final lado a lado, 960×320, WebP). Fonte: Free Exercise DB (domínio público).
- `manifest.webmanifest` e os ícones `icon-192.png`, `icon-512.png`, `icon-maskable-512.png` e `apple-touch-icon.png`: deixam o app instalável no celular.
- `fonts/`: fontes Inter e Inter Tight (arquivos `.woff2`, licença OFL, com os textos de licença junto). O app as carrega daqui, sem depender do Google Fonts.
- `sw.js`: faz o app abrir sem internet. A página e o `exercicios.js` vêm primeiro da internet (para pegar a versão nova); fotos, ícones e fontes vêm da cópia guardada. Não guarda nem apaga os treinos.

## Como publicar uma melhoria no celular
1. Aumente `VERSAO` no `index.html` (formato `AAAA.MM.DD`, ou `AAAA.MM.DD.2` se houver mais de uma no mesmo dia). Ela aparece em Ferramentas e ajustes, para o dono conferir que a atualização chegou.
2. Se mudar `sw.js`, fotos, ícones ou fontes, troque também o nome `CACHE` no `sw.js` (por exemplo, `forja-v1` para `forja-v2`).
3. Envie todos os arquivos para o repositório `dudustruk/forja`, branch `main`, sem apagar nada que já existe lá. O site atualiza em 1 ou 2 minutos.
4. No celular, basta abrir o app com internet. Se não aparecer na primeira vez, fechar e abrir de novo.
Nunca mude o endereço do site nem o nome do repositório: os dados do celular ficam presos a esse endereço e sumiriam do app.

## Regras
1. **Não perder dados.** Os dados ficam no `localStorage` com as chaves `forja.ficha`, `forja.sessoes`, `forja.medidas`, `forja.meta`, `forja.atual`, `forja.custom` e `forja.cfg`. Não renomeie essas chaves nem os campos já existentes. Se precisar mudar o formato, converta os dados antigos ao carregar.
2. Mantenha o app em `index.html`, sem frameworks e sem etapa de build. Os únicos arquivos extras são os do app instalável e a pasta `fonts/`, listados acima. Nada é carregado de fora da internet própria do app.
3. Precisa funcionar bem no celular (a partir de 360 px de largura) e no computador. Botões normais com 46 px de altura e botão "Feito" com 56 px. Os botões pequenos (`.btn.sm`) têm 38 px e só são usados para ações secundárias.
4. Mantenha o visual: grafite com laranja `#ff4d1a`, fonte Inter (texto e números) e Inter Tight (títulos), só pesos 400/500/600/700, raio 12 px nos botões e 16 px nos cartões, modo claro e escuro pelas variáveis CSS do `:root`.
5. O código que usa `window.claude` (sincronizar com a conta, baixar arquivo, instalar como app) só funciona quando o app roda como artifact no claude.ai. Aberto do PC, ele não faz nada e o app usa o `localStorage`. Não apague esse código.
6. Todo texto vindo de dados (nomes, anotações) passa pela função `esc()` antes de entrar no HTML.
7. Antes de mudar algo grande, explique o plano em poucas linhas e espere a aprovação. Ao terminar, diga o que mudou e como testar.
8. Teste abrindo o `index.html` no navegador e confira o console (F12) sem erros, na largura de celular e de computador. Para testar a parte instalável e sem internet, abra por um servidor local (por exemplo `python -m http.server`), porque com dois cliques ela fica desligada.
