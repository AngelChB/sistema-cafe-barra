const fs = require('node:fs');
const path = require('node:path');
const { execFileSync } = require('node:child_process');

const frontend = path.resolve(__dirname, '..');
const browser = path.join(frontend, 'dist', 'frontend-restaurante', 'browser');
const salida = path.join(frontend, 'dist', 'ROOT.war');
if (!fs.existsSync(path.join(browser, 'index.html'))) throw new Error('Ejecuta npm run build antes de generar el WAR.');
const jar = process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', process.platform === 'win32' ? 'jar.exe' : 'jar') : 'jar';
const argumentos = ['--create', '--file', salida, '-C', browser, '.', '-C', __dirname, 'META-INF', '-C', __dirname, 'WEB-INF'];
const licencias = path.join(frontend, 'dist', 'frontend-restaurante');
if (fs.existsSync(path.join(licencias, '3rdpartylicenses.txt'))) argumentos.push('-C', licencias, '3rdpartylicenses.txt');
execFileSync(jar, argumentos, { stdio: 'inherit' });
console.log('Generado: ' + salida);
