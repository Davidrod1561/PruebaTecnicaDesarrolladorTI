@echo off
REM Levanta toda la aplicacion (API + front) en Docker y abre el navegador.
REM Uso: start.bat   (o doble clic)
REM      set POLIZAS_PORT=8081 antes de ejecutarlo si el 8080 esta ocupado.
setlocal
cd /d %~dp0

if "%POLIZAS_PORT%"=="" (set PUERTO=8080) else (set PUERTO=%POLIZAS_PORT%)

where docker >nul 2>nul
if errorlevel 1 (
  echo ERROR: Docker no esta instalado. Descargalo de https://www.docker.com/products/docker-desktop/
  exit /b 1
)

docker info >nul 2>nul
if errorlevel 1 (
  echo ERROR: el daemon de Docker no esta corriendo. Abre Docker Desktop e intentalo de nuevo.
  exit /b 1
)

echo ==^> Construyendo y levantando el contenedor (la primera vez tarda varios minutos)...
docker compose up -d --build
if errorlevel 1 exit /b 1

echo ==^> Esperando a que la aplicacion responda en el puerto %PUERTO%...
set INTENTOS=0

:esperar
curl -sf http://localhost:%PUERTO%/actuator/health 2>nul | findstr UP >nul 2>nul
if not errorlevel 1 goto listo
set /a INTENTOS+=1
if %INTENTOS% geq 90 (
  echo ERROR: la aplicacion no respondio a tiempo. Revisa los logs con: docker compose logs -f
  exit /b 1
)
timeout /t 2 /nobreak >nul
goto esperar

:listo
echo.
echo   Aplicacion lista:
echo      - Front + API : http://localhost:%PUERTO%
echo      - Swagger UI  : http://localhost:%PUERTO%/swagger-ui.html
echo      - Usuarios    : admin/admin123 (gestion) - consulta/consulta123 (solo lectura)
echo      - API key     : x-api-key: 123456
echo.
echo   Para detener: docker compose down
start http://localhost:%PUERTO%
endlocal
