# Arranca toda la aplicación (base de datos, API y web) con un solo comando.
#
#   .\demo.ps1               Reconstruye y arranca conservando los datos
#   .\demo.ps1 -BorrarDatos  Parte de cero: borra los datos y vuelve a sembrar la demo
#                            (antes de la exposición, para empezar con datos limpios)
#
# Las imágenes se construyen con «docker build» y no con «docker compose up --build»:
# en Windows, Docker Compose v5 construye con «bake», que pide un permiso de lectura
# de los Dockerfile que no puede conceder, y la construcción falla.

param(
    [switch]$BorrarDatos
)

$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

function Paso($texto) { Write-Host "`n==> $texto" -ForegroundColor Cyan }

function Ejecutar {
    # Lanza un comando externo y para el script si falla
    & $args[0] $args[1..($args.Count - 1)]
    if ($LASTEXITCODE -ne 0) { throw "Ha fallado: $($args -join ' ')" }
}

# 1. Requisitos
Paso 'Comprobando Docker'
docker info --format '{{.ServerVersion}}' *> $null
if ($LASTEXITCODE -ne 0) { throw 'Docker no responde: abre Docker Desktop y vuelve a intentarlo.' }

if (-not (Test-Path '.env')) {
    throw 'Falta el fichero .env: copia .env.example como .env y rellena JWT_SECRET y ADMIN_PASSWORD.'
}

# 2. Imágenes
Paso 'Construyendo la imagen de la API (backend)'
Ejecutar docker build -t reloop-api ./backend

Paso 'Construyendo la imagen de la web (frontend)'
Ejecutar docker build -t reloop-web ./frontend

# 3. Contenedores
if ($BorrarDatos) {
    Paso 'Parando los contenedores y borrando los datos (se vuelve a sembrar la demo)'
    Ejecutar docker compose down -v
} else {
    # La primera vez, sin base de datos previa, la demo se siembra igualmente
    Paso 'Parando los contenedores (se conservan los datos)'
    Ejecutar docker compose down
}

Paso 'Arrancando base de datos, API y web'
Ejecutar docker compose up -d

# 4. Espera a que la API responda a través de nginx (401 = viva, pide sesión)
Paso 'Esperando a la API'
$lista = $false
for ($i = 0; $i -lt 60 -and -not $lista; $i++) {
    try {
        Invoke-WebRequest -Uri 'http://localhost:8081/api/compras' -UseBasicParsing -TimeoutSec 2 | Out-Null
        $lista = $true
    } catch {
        if ($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq 401) { $lista = $true }
        else { Start-Sleep -Seconds 2 }
    }
}
if (-not $lista) {
    docker compose logs --tail 30 api
    throw 'La API no ha arrancado en 2 minutos: revisa el registro de arriba.'
}

Write-Host "`nReloop está en marcha: http://localhost:8081" -ForegroundColor Green
Write-Host '  Empleado:      empleado@reloop.es / empleado123'
Write-Host '  Administrador: admin@reloop.es / la contraseña ADMIN_PASSWORD del .env'
Write-Host '  Registro de la API: docker compose logs -f api'
