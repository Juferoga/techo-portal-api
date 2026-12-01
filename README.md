# techo-portal-api

API del portal web y del bot de Techo, una plataforma de arriendos para estudiantes. Es un Backend for Frontend y una fachada sobre `contracts`, `payments`, `maintenance` y `bot`. No tiene base de datos: autentica, autoriza por grupo y por dueño, llama a los servicios y devuelve sus formas. Escucha en el puerto 8101.

> Proyecto académico, no es un canal oficial de la Universidad Distrital. Todos los datos son falsos.

Usa Java 21, Spring Boot 3.5.16, `techo-java-commons`, Resilience4j y Apache HttpClient 5. Las rutas están en [openapi/openapi.yaml](openapi/openapi.yaml) y los patrones en [PATRONES.md](PATRONES.md).

## Cómo se corre

La construcción necesita el contexto adicional `commons`:

```sh
docker build --build-context commons=../../libs/techo-java-commons -t techo/portal-api:dev .
docker run --rm --env-file .env.example -p 127.0.0.1:8101:8101 techo/portal-api:dev
curl -s http://127.0.0.1:8101/health
```

La API arranca aunque los servicios no respondan. Las rutas que dependan de uno caído responden 503. Los valores de `.env.example` apuntan a los nombres de la red de Compose.

| Variable | Obligatoria | Para qué |
| --- | --- | --- |
| `IDENTITY_PROVIDER` | sí | `gateway-headers` en local o `alb-oidc` en AWS |
| `APP_ENV` | con `gateway-headers` | `local`, `dev`, `staging` o `prod`; `gateway-headers` solo arranca con `local` o `dev`. También es la etiqueta `environment` de las métricas, `unknown` si falta |
| `API_KEY_BOT` | sí | llave compartida con el bot, para entrar a `/bot/*` y para llamar a `POST /link-codes` |
| `CONTRACTS_URL`, `PAYMENTS_URL`, `MAINTENANCE_URL`, `BOT_URL` | sí | direcciones de los servicios |
| `ALB_ARN` | con `alb-oidc` | ARN del balanceador; fija `signer` y la región de las claves públicas |
| `OIDC_ISSUER` | con `alb-oidc` | valor exacto que debe traer `iss` |
| `PORT` | no, 8101 | puerto HTTP |

Si falta una obligatoria, si `IDENTITY_PROVIDER` tiene otro valor o si es `gateway-headers` y `APP_ENV` no es `local` ni `dev`, la API no arranca y dice por qué en español.

## Cómo se prueba

```sh
docker build --build-context commons=../../libs/techo-java-commons --target test .
```

La construcción falla si una prueba falla o si la cobertura baja del 80 % de las líneas o de las ramas. Los cuatro servicios son dobles HTTP que responden las formas del contrato. Las llaves de `alb-oidc` se generan en cada prueba y no se llama a AWS.

Con un JDK 21 también puedes usar `./mvnw verify`, después de instalar `techo-java-commons` en tu repositorio local de Maven.

## Quién puede qué

La autorización se declara en cada método con `@PortalAccess` o en la clase con `@BotAccess`. Un método sin declaración se niega. Como depende del método que atiende la petición, no de cómo se escribió la ruta, una ruta codificada no la evita.

- Sin identidad la respuesta es 401. Con un grupo no permitido es 403, antes de llamar a un servicio.
- Un recurso ajeno responde 404 con el mismo cuerpo que uno inexistente, salvo `requestId` e `instance`.
- Ser dueño solo cuenta con el grupo que corresponde: `inquilinos` por `tenantUserId`, `propietarios` por `ownerUserId` y `tecnicos` por `technicianUserId`.
- Antes de pagar, crear, iniciar, cerrar, cancelar o subir un adjunto se consulta el recurso y se comprueba el dueño.
- En los listados, el filtro de dueño sale solo de la identidad. Si un servicio devuelve un elemento que no lo cumple, la respuesta es 502 y no se entrega nada.
- El `tenantUserId` de una solicitud nueva lo pone la API. El que mande el cliente se ignora.
- Los identificadores de la ruta deben ser UUID y cada segmento se codifica antes de llamar a un servicio.

Quien tiene varios grupos ve la unión de lo suyo, sin repetidos y paginada por la API. Para armarla se leen hasta 20 páginas de 100 por filtro; con más, la respuesta es 502.

### Rutas del bot

`/bot/*` exige `X-Api-Key`, comparada en tiempo constante sobre su resumen SHA-256, y `Remote-User`. No usa el proveedor de identidad, no lee grupos ni nombre y actúa solo como inquilino. Estas rutas nunca se publican por el gateway.

### Confirmación de adjuntos

La confirmación lleva `{requestId}`. La API comprueba que esa solicitud sea de quien llama como inquilino, o esté asignada a quien llama como técnico, y lo reenvía a `maintenance` con `Remote-User`. Antes de cambiar nada, `maintenance` comprueba que el adjunto sea de la solicitud y que lo haya creado ese usuario (`uploaded_by`); si no, responde 404. La API envía `Remote-User` también al pedir la carga, tanto en `/uploads` como en `/bot/uploads`.

### Ubicación de las solicitudes

Las solicitudes de la lista, el detalle, `/home` y las respuestas al crear, iniciar o cerrar llevan además `unitCode`, `buildingName` y `buildingAddress`. Salen de `GET /units/{unitId}` y `GET /buildings/{id}` de `contracts`, y solo se consultan después de autorizar.

- Cada unidad y cada edificio se piden una vez por petición y se recuerdan 60 s, hasta 500 de cada uno.
- Estas consultas no se reintentan. Si `contracts` no está disponible, se dejan de hacer en esa petición; además, pasados 2 s no se empieza ninguna otra.
- Un fallo nunca rompe la respuesta: los campos que no se pudieron obtener no aparecen.
- Lo que `maintenance` envíe con esos nombres se descarta.

## Identidad

Dentro de la red interna se envían `Remote-User`, `Remote-Email`, `Remote-Name` y `Remote-Groups` ya validados. `Remote-Name` viaja en UTF-8. Las llamadas salen con Apache HttpClient 5 configurado en UTF-8: el cliente del JDK cambia por `?` los caracteres que no son ASCII, y HttpClient sin esa configuración daña mayúsculas acentuadas como `Á` o `Ñ`. Una cabecera de identidad repetida se rechaza. No se reenvían las cookies, el token del ALB ni la llave del bot, salvo la llave en las llamadas al bot.

- `gateway-headers`: confía en `Remote-*`. Es seguro solo si a la API llega únicamente la entrada, que borra las que mande el cliente. Por eso no arranca en `staging`, en `prod` ni sin `APP_ENV`.
- `alb-oidc`: ignora `Remote-*` y lee `x-amzn-oidc-data`.

### Token del ALB

La fuente es [AWS-ALB-AUTH](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/listener-authenticate-users.html), sección "User claims encoding and signature verification", consultada el 2026-12-01. Según esa página:

- es un JWT firmado con ES256, en base64url con caracteres de relleno, y no es un ID token;
- en la cabecera del JWT van `alg`, `kid`, `signer`, `iss`, `client` y `exp`, y en el contenido, los claims de UserInfo;
- la clave pública se pide en `https://public-keys.auth.elb.<región>.amazonaws.com/<kid>`;
- hay que verificar la firma y que `signer` sea el ARN del balanceador antes de autorizar.

La página muestra `exp` como un marcador y no describe el formato de la clave. Para esos dos puntos se consultó [aws-jwt-verify](https://github.com/awslabs/aws-jwt-verify), la biblioteca de AWS que la página enlaza: declara `exp` como número en la cabecera ([jwt-model.ts](https://github.com/awslabs/aws-jwt-verify/blob/main/src/jwt-model.ts)) y lee la clave como PEM después de exigir que `kid` sea un UUID ([alb-cache.ts](https://github.com/awslabs/aws-jwt-verify/blob/main/src/alb-cache.ts)).

La API verifica:

1. Un solo valor de la cabecera, de hasta 16384 caracteres y con tres partes.
2. `alg` igual a `ES256` y `kid` con forma de UUID.
3. `signer` igual a `ALB_ARN`, `iss` igual a `OIDC_ISSUER`, `client` igual a `alb-portal` y `exp` numérico y futuro, sin margen. Todo esto ocurre antes de descargar una clave.
4. La clave descargada debe ser P-256.
5. La firma de 64 bytes sobre las dos primeras partes tal como llegaron, con su relleno. Se usa la criptografía del JDK, sin biblioteca de JWT.
6. El usuario sale de `preferred_username`, no de `sub`, como decide `identidad.md` en contra de lo que sugiere la página para identificar a la persona. Un grupo con coma se rechaza, porque al propagarlo se convertiría en dos.

Se guardan hasta 16 claves en memoria. Las regiones GovCloud usan otra dirección y no se admiten. La integración con un ALB real no se ha probado.

## Resiliencia y errores

- Conexión: 1 s. Petición completa: 3 s, también si la respuesta llega de a pocos.
- Un Circuit Breaker por servicio: ventana de 20 llamadas, mínimo 10, se abre con 50 % de fallos y espera 10 s. Cuentan los errores de red, los 5xx y el 429; los demás 4xx no.
- Retry: hasta 3 intentos con espera exponencial y variación aleatoria desde 100 ms, solo ante errores de red, 429, 502, 503 y 504, y solo en `GET` y en `POST /payments`, con la misma `Idempotency-Key`. Ningún otro `POST` ni `DELETE` se repite, y las consultas de ubicación tampoco.
- El cliente HTTP no reintenta por su cuenta, no sigue redirecciones y no guarda cookies.

Los valores se cambian con las propiedades `techo.upstream.*` y `techo.locations.*` de `application.yaml`.

Los errores son `application/problem+json` (RFC 9457).

| Qué pasa en el servicio | Respuesta |
| --- | --- |
| 404 | 404 `NOT_FOUND`, sin su texto |
| 400, 409 o 422 al escribir | el mismo estado, con su `code`, `detail` y `errors` |
| caído, lento, circuito abierto, 429, 502, 503 o 504 | 503 `UPSTREAM_ERROR` |
| cualquier otra respuesta o un cuerpo ilegible | 502 `UPSTREAM_ERROR` |

`POST /payments` exige una sola `Idempotency-Key`, con o sin comillas, la reenvía tal como llegó y conserva el estado de `payments`, 201 o 200. De cada respuesta solo salen los campos del contrato, más la ubicación de las solicitudes; los que un servicio agregue se descartan.

## Operación

- `GET /health` es superficial: no consulta a los servicios.
- `GET /metrics` entrega métricas de Prometheus, incluidas las de los Circuit Breaker y los reintentos. La API no le pide identidad; la entrada no debe publicar `/api/metrics`.
- Los registros salen por la consola como JSON, una línea por evento, en el formato `logstash` de Spring Boot.
- Cada petición deja una sola línea de acceso con `requestId`, `method`, `route`, `status` y `durationMs`, más `traceId`. `route` es la plantilla, como `/leases/{leaseId}`, o `unmatched` si no hay una ruta, también en `/error` y en un método no admitido. No lleva ids, usuario, parámetros, cabeceras ni cuerpos. `/health` y `/metrics` no se registran.
- Una ruta desconocida, incluidas `/error` y `/metrics/<algo>`, responde 404 en `application/problem+json`.
- A los servicios se les envía `X-Client: web` en las rutas del portal y `X-Client: bot` en `/bot/*`, sin importar lo que declare quien llama. `maintenance` lo usa para el canal de la solicitud y para saber con qué dirección firmar las URL de las fotos. Nunca autoriza.

## Maven wrapper e integración continua

El wrapper es el mismo de `techo-java-commons` y se puede regenerar:

```sh
docker build --build-context commons=../../libs/techo-java-commons --target wrapper --output type=local,dest=. .
```

`.github/workflows/ci.yml` llama a `java.yml` de `techo-ci` con el contexto `commons`.

## Licencia

Techo es un proyecto académico. El código y el contenido propio de este repo se publican bajo la [GNU General Public License, versión 2](LICENSE), sin versiones posteriores (SPDX `GPL-2.0-only`).

Quedan excluidos `mvnw`, `mvnw.cmd` y `.mvn/wrapper/maven-wrapper.properties`: son del Maven Wrapper de la Apache Software Foundation y se rigen por la Apache License 2.0. Se conservan sin cambios, con el [texto de la licencia](licenses/Apache-2.0.txt) y su [NOTICE](licenses/Maven-Wrapper-NOTICE.txt). Las dependencias conservan sus propias licencias.

### Aviso académico

Proyecto académico, no es un canal oficial de la Universidad Distrital. Los usuarios, contratos, cuentas y pagos son ficticios, y los pagos son simulados: no se mueve dinero.
