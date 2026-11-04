# Reloop

Aplicación web de gestión para tiendas de compraventa de artículos de segunda mano: compra a particulares, libro registro de objetos usados, inventario por pieza única y venta con ticket.

Proyecto de fin de ciclo del CS de Desarrollo de Aplicaciones Web (IES Chan do Monte, curso 2025-2026). Autor: Diego González Soto.

## Tecnologías

- Backend: Java 21, Spring Boot 4.1 (Web, Data JPA, Validation, Security con JWT), Flyway y OpenPDF.
- Frontend: React con Vite, React Router y Bootstrap.
- Base de datos: PostgreSQL 17.
- Despliegue: Docker Compose.

## Estructura

```text
backend/    API REST con Spring Boot
frontend/   interfaz con React
docs/       diario de desarrollo
```

## Puesta en marcha

```bash
cp .env.example .env            # y define JWT_SECRET
docker compose up -d --build    # http://localhost:8081
```

