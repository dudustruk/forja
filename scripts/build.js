// Copia para www/ só os arquivos que o aplicativo usa.
// (O site no GitHub Pages continua usando os arquivos da raiz, sem build.)
const fs = require('fs');
const path = require('path');
const raiz = path.join(__dirname, '..');
const www = path.join(raiz, 'www');

fs.rmSync(www, { recursive: true, force: true });
fs.mkdirSync(www, { recursive: true });

const arquivos = ['index.html', 'exercicios.js', 'exercicios.json',
  'manifest.webmanifest', 'icon-192.png', 'icon-512.png', 'icon-maskable-512.png', 'apple-touch-icon.png'];
const pastas = ['img', 'fonts'];

for (const a of arquivos) {
  const origem = path.join(raiz, a);
  if (!fs.existsSync(origem)) throw new Error('Arquivo não encontrado: ' + a);
  fs.copyFileSync(origem, path.join(www, a));
}
for (const p of pastas) {
  const origem = path.join(raiz, p);
  if (!fs.existsSync(origem)) throw new Error('Pasta não encontrada: ' + p);
  fs.cpSync(origem, path.join(www, p), { recursive: true });
}
console.log('www/ pronta: ' + fs.readdirSync(www).length + ' itens');
