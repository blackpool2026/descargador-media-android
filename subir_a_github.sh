#!/data/data/com.termux/files/usr/bin/bash
# Sube el proyecto a GitHub desde Termux. GitHub compila el APK solo (pestaña Actions).
# Uso:  bash subir_a_github.sh https://github.com/TU_USUARIO/descargador-android.git
set -e
if [ -z "$1" ]; then echo "Falta la dirección del repositorio. Ejemplo:"; echo "  bash subir_a_github.sh https://github.com/TU_USUARIO/descargador-android.git"; exit 1; fi
pkg install -y git >/dev/null 2>&1 || true
[ -d .git ] || git init
git add -A
git commit -m "Descargador Android" || true
git branch -M main
git remote remove origin 2>/dev/null || true
git remote add origin "$1"
echo "Cuando pida contraseña, pega tu TOKEN de GitHub (no tu contraseña)."
git push -u origin main
echo "Listo. Abre el repositorio > Actions > 'Compilar APK' y descarga el APK al terminar."
