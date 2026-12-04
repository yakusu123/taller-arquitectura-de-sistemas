# REST API Performance Report

## 1. Objetivo e hipótesis

El objetivo del Stage 4 es medir el rendimiento base (*Baseline*) de la API REST en el puerto `7070`, aplicar una técnica de optimización y comprobar la mejora relativa bajo las mismas condiciones de datos, máquina y carga.

## 2. Entorno

Tanto el generador de carga (`JMeter` / `ab`) como el servidor Javalin corrieron en el mismo equipo personal, compitiendo por CPU y memoria; por eso la comparación es relativa sobre el mismo hardware.

| Ítem | Valor |
|---|---|
| SO | Microsoft Windows 11 Home Single Language |
| CPU | AMD Ryzen 5 8645HS w/ Radeon 760M Graphics |
| RAM | 8 GB (7 GB utilizables) |
| Java | Amazon Corretto 26.0.2.1 |
| Gradle | 9.7.1 (detenido con `./gradlew --stop` antes de medir) |
| JVM flags | `-Xms512m -Xmx512m` |
| Javalin | 7.2.3 |
| JMeter | 5.6.3 (modo CLI `-n`) |
| ab | ApacheBench 2.3 (Apache Lounge 2.4.68) |
| Dataset | 10.000 libros, 1.000 socios, 5.000 préstamos (1.000 vencidos), 1.000 reservas |
| Puerto | 7070 |

## 3. Dataset

La base de datos de prueba (`database-bench.db`) se generó con `./gradlew seedBench` (`BenchmarkSeed.java`) en una sola transacción SQLite, junto con `docs/bench/book-ids.csv` para parametrizar JMeter. Se usó exactamente el mismo archivo `database-bench.db` en Baseline y After sin volver a sembrar.

## 4. Método

Para **Baseline** y **After**, en cada nivel de concurrencia (`1`, `10`, `50`, `100`):
1. Se inició un proceso fresco del servidor (`java -Xms512m -Xmx512m`) con `DB_URL=jdbc:sqlite:database-bench.db` y sin el daemon de Gradle activo.
2. Se ejecutó 1 *warm-up* con `ab` (`-k -n 500 -c 10`) y 1 *warm-up* con JMeter (`-Jthreads=10 -Jduration=15`), descartando ambos.
3. Se ejecutaron 3 corridas medidas de `ab` (`-k -n 2000 -H "Accept-Encoding: gzip"`) y 3 corridas de JMeter (`docs/bench/library.jmx`, 60s cada una, ramp-up `0`, sin think time).
4. Se reporta la mediana (y rango mín–máx) de la fila `GET /books` del dashboard de JMeter. Todas las 24 corridas tuvieron `0.00%` de error.

## 5. Resultados Baseline

Métricas de `GET /books` antes de optimizar (mediana de 3 corridas JMeter; bytes de `ab` `Document Length`):

| Concurrencia | RPS mediana (mín–máx) | p50 mediana (ms) | p95 mediana (mín–máx, ms) | p99 mediana (ms) | Error | Bytes (`ab`) |
|---|---|---|---|---|---|---|
| 1 | 10.95 (10.83–11.48) | 19.0 | 23.0 (21.0–26.0) | 26.0 | 0.00% | 82,888 |
| 10 | 6.02 (5.45–7.98) | 433.0 | 578.7 (431.0–619.0) | 623.1 | 0.00% | 82,888 |
| 50 | 6.53 (6.46–6.54) | 1385.0 | 1710.9 (1679.9–1751.0) | 1929.7 | 0.00% | 82,888 |
| 100 | 6.42 (6.40–6.44) | 3059.0 | 3860.8 (3518.0–4137.2) | 4915.2 | 0.00% | 82,888 |

**Justificación de la técnica:** En el Baseline, la latencia `p95` de `GET /books` escala de `23.0 ms` (`c=1`) a `1710.9 ms` (`c=50`) y `3860.8 ms` (`c=100`), enviando `82,888` bytes comprimidos por respuesta al serializar los 10.000 libros cada vez. Se elige **Paginación** para corregir directamente el Error #20 (*Unbounded result set*), esperando reducir los bytes en ~99% y la latencia `p95` en más del 20% sin agregar dependencias externas.

## 6. Técnica y configuración

- **Técnica elegida:** **Paginación** (Sección 3.2).
- **Contrato:** `GET /books?page=1&size=20` (por defecto `page=1`, `size=20`; máximo `size=100`; ordenado por `id` ascendente).
- **Respuesta:** `Page<T>(items, page, size, total)` en `cl.ucn.disc.arqsist.library.service.Page`.
- **Validación:** `page < 1`, `size < 1` o `size > 100` lanza `IllegalArgumentException` (HTTP `400`).
- **Capas modificadas:** `BookDao`, `BookService`, `BookController`, `app.js` y el test `BookPaginationTest`.

## 7. Resultados After

Métricas de `GET /books` después de aplicar paginación:

| Concurrencia | RPS mediana (mín–máx) | p50 mediana (ms) | p95 mediana (mín–máx, ms) | p99 mediana (ms) | Error | Bytes (`ab`) |
|---|---|---|---|---|---|---|
| 1 | 15.36 (13.38–15.50) | 1.0 | 1.0 (1.0–1.0) | 2.0 | 0.00% | 330 |
| 10 | 6.26 (5.68–7.96) | 2.0 | 5.0 (3.0–5.0) | 54.0 | 0.00% | 330 |
| 50 | 6.88 (6.80–8.53) | 10.0 | 38.0 (33.0–42.0) | 39.8 | 0.00% | 330 |
| 100 | 6.97 (6.54–8.07) | 28.0 | 555.0 (53.9–559.0) | 578.0 | 0.00% | 330 |

## 8. Comparación

| Concurrencia | Baseline RPS | After RPS | Baseline p95 (ms) | After p95 (ms) | Baseline bytes | After bytes |
|---|---|---|---|---|---|---|
| 1 | 10.95 | 15.36 | 23.0 | 1.0 | 82,888 | 330 |
| 10 | 6.02 | 6.26 | 578.7 | 5.0 | 82,888 | 330 |
| 50 | 6.53 | 6.88 | 1710.9 | 38.0 | 82,888 | 330 |
| 100 | 6.42 | 6.97 | 3860.8 | 555.0 | 82,888 | 330 |

- Se aprecia que los cambios de paginación mejoraron el tiempo de respuesta (`p95` a concurrencia 50) en un **97.8%** (de `1710.9 ms` a `38.0 ms`) y redujeron los bytes en un **99.6%** (de `82,888` a `330` bytes) sobre un computador de uso personal con 8 GB de RAM.
- La mejora (`1672.9 ms`) supera ampliamente el piso del 20% y es mayor que la dispersión (*spread*) del Baseline (`71.1 ms`).
- El RPS total de `GET /books` sube moderadamente (`6.53` a `6.88`) porque cada hilo de JMeter ejecuta secuencialmente las otras 3 rutas (`GET /books/{id}`, `GET /members`, `GET /loans/overdue`) en la misma iteración.

```mermaid
xychart-beta
    title "GET /books Throughput (RPS) vs Concurrency"
    x-axis ["1", "10", "50", "100"]
    y-axis "Requests per second (RPS)" 0 --> 18
    line "Baseline RPS" [10.95, 6.02, 6.53, 6.42]
    line "After RPS" [15.36, 6.26, 6.88, 6.97]
```

```mermaid
xychart-beta
    title "GET /books p95 Latency (ms) vs Concurrency"
    x-axis ["1", "10", "50", "100"]
    y-axis "p95 Latency (ms)" 0 --> 4000
    line "Baseline p95 (ms)" [23.0, 578.7, 1710.9, 3860.8]
    line "After p95 (ms)" [1.0, 5.0, 38.0, 555.0]
```

## 9. Amenazas a la validez

1. **Misma máquina:** JMeter y el servidor Javalin compiten por CPU y RAM (8 GB) en concurrencia alta.
2. **Caché del sistema operativo:** Las lecturas repetidas a `database-bench.db` aprovechan la caché de disco de Windows.
3. **Datos sintéticos:** `BenchmarkSeed` genera registros uniformes sin descontar `availableCopies` en préstamos.

## 10. Conclusión

Se estableció la línea base y se cerraron los errores **#19 (Sin línea base de rendimiento)** y **#20 (Conjunto de resultados sin límite)** mediante paginación, logrando un **97.8%** de mejora en `p95` a concurrencia 50 y **99.6%** menos bytes con `0.00%` de errores. Quedan abiertos **Error #21** (compresión explícita) y **Error #22** (caché de lectura) para futuras etapas.

## Apéndice: evidencia cruda

- Plan JMeter: `docs/bench/library.jmx` y `docs/bench/book-ids.csv`
- Evidencia Baseline: `docs/bench/baseline/`
- Evidencia After: `docs/bench/after/`
