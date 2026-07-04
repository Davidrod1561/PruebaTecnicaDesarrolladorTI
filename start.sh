#!/usr/bin/env bash
# Levanta toda la aplicación (API + front) en Docker y abre el navegador.
# Uso: ./start.sh
#      POLIZAS_PORT=8081 ./start.sh   (si el 8080 está ocupado)
set -euo pipefail
cd "$(dirname "$0")"

PUERTO="${POLIZAS_PORT:-8080}"

if ! command -v docker >/dev/null 2>&1; then
  echo "ERROR: Docker no está instalado. Descárgalo de https://www.docker.com/products/docker-desktop/"
  exit 1
fi

if ! docker info >/dev/null 2>&1; then
  echo "ERROR: el daemon de Docker no está corriendo. Abre Docker Desktop e inténtalo de nuevo."
  exit 1
fi

echo "==> Construyendo y levantando el contenedor (la primera vez tarda varios minutos)..."
docker compose up -d --build

echo "==> Esperando a que la aplicación responda en el puerto ${PUERTO}..."
INTENTOS=0
until curl -sf "http://localhost:${PUERTO}/actuator/health" 2>/dev/null | grep -q UP; do
  INTENTOS=$((INTENTOS + 1))
  if [ "$INTENTOS" -ge 90 ]; then
    echo "ERROR: la aplicación no respondió a tiempo. Revisa los logs con: docker compose logs -f"
    exit 1
  fi
  sleep 2
done

echo ""
echo "  ✅ Aplicación lista:"
echo "     - Front + API : http://localhost:${PUERTO}"
echo "     - Swagger UI  : http://localhost:${PUERTO}/swagger-ui.html"
echo "     - Usuarios    : admin/admin123 (gestión) · consulta/consulta123 (solo lectura)"
echo "     - API key     : x-api-key: 123456"
echo ""
echo "  Para detener: docker compose down"

if command -v open >/dev/null 2>&1; then
  open "http://localhost:${PUERTO}"
elif command -v xdg-open >/dev/null 2>&1; then
  xdg-open "http://localhost:${PUERTO}"
fi
