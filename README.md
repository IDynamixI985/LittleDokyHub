# LittleDokyHub v2 — Entrega 4

Aplicación de pedidos de pizzería con Spring Boot 3.3.4, Thymeleaf, Spring Security, JPA/Hibernate y MySQL 8+. Esta guía corresponde a la carpeta **LittleDokyHub_v2**.

## 1. Preparar el entorno en Windows

1. Instala un **JDK 17 o 21** y abre PowerShell en la carpeta `LittleDokyHub_v2`, donde están `pom.xml` y `mvnw.cmd`.
2. Ejecuta `java -version`. Si PowerShell no encuentra Java o muestra otra versión, configura la ruta de tu JDK en esa terminal. Por ejemplo, en el equipo donde se probó el proyecto:

   ```powershell
   $env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.11'
   $env:Path = "$env:JAVA_HOME\bin;$env:Path"
   java -version
   ```
3. En la misma terminal, genera la clave JWT de desarrollo:

   ```powershell
   $jwtKey = New-Object byte[] 32
   $jwtRandom = [System.Security.Cryptography.RandomNumberGenerator]::Create()
   $jwtRandom.GetBytes($jwtKey)
   $jwtRandom.Dispose()
   $env:JWT_SECRET = [Convert]::ToBase64String($jwtKey)
   ```

El proyecto incluye Maven Wrapper. La primera ejecución puede descargar Maven y sus dependencias. Bootstrap y sus iconos se cargan desde CDN en el navegador. Si generas una nueva clave JWT, vuelve a iniciar sesión después de reiniciar la aplicación.

## 2. Arrancar el proyecto

Elige una de las dos opciones. Si cambias de opción, detén la aplicación, abre otra terminal y repite el paso 1 para evitar reutilizar las variables de la conexión anterior.

### Opción A. H2 local para probar la aplicación

Esta es la configuración usada para la vista previa local. Carga el catálogo y las cuentas de demostración desde el SQL de la v2. La base se guarda en `target/v2-preview-db.mv.db` y las compras de prueba se conservan entre reinicios mientras exista ese archivo. `mvn clean` elimina la carpeta `target` y sus datos.

Ejecuta este bloque desde PowerShell, en la misma terminal:

```powershell
New-Item -ItemType Directory -Path 'target' -Force | Out-Null
$previewSql = (Get-Content -LiteralPath 'bd-littledokyhub.sql' -Encoding UTF8) |
    Where-Object { $_ -notmatch '^(CREATE DATABASE|USE )' }
$previewSqlPath = Join-Path (Get-Location).Path 'target/v2-preview-schema.sql'
[System.IO.File]::WriteAllLines($previewSqlPath, [string[]]$previewSql, [System.Text.UTF8Encoding]::new($false))

$env:SPRING_CONFIG_LOCATION = 'file:./src/main/resources/application.properties'
$env:SPRING_DATASOURCE_URL = 'jdbc:h2:file:./target/v2-preview-db;MODE=MySQL'
$env:SPRING_DATASOURCE_DRIVER_CLASS_NAME = 'org.h2.Driver'
$env:SPRING_DATASOURCE_USERNAME = 'sa'
$env:SPRING_DATASOURCE_PASSWORD = ''
$env:SPRING_SQL_INIT_MODE = 'always'
$env:SPRING_SQL_INIT_SCHEMA_LOCATIONS = 'file:./target/v2-preview-schema.sql'
$env:SPRING_SQL_INIT_ENCODING = 'UTF-8'
$env:SERVER_ADDRESS = '127.0.0.1'

.\mvnw.cmd spring-boot:run '-Dspring-boot.run.useTestClasspath=true'
```

### Opción B. MySQL 8+ para desarrollo con la base del proyecto

1. Inicia el servicio de MySQL y conéctate a tu instancia local de pruebas en MySQL Workbench. Usa una cuenta con permisos para crear el esquema e importar los datos.
2. En Workbench, abre `bd-littledokyhub.sql` desde **File → Open SQL Script** y ejecuta el script completo. Debe aparecer el esquema `bd_littledokyhub`. Usa una base local de pruebas para cargar las cuentas de demostración.
3. En PowerShell, indica el usuario y la contraseña con los que la aplicación se conectará a ese esquema. El usuario debe poder consultar el esquema y leer y modificar sus datos. Ajusta el puerto en `DB_URL` si tu MySQL usa uno distinto.

   ```powershell
   $env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/bd_littledokyhub?serverTimezone=America/Lima'
   $env:DB_USER = 'tu_usuario_mysql'
   $dbPassword = Read-Host 'Contraseña de MySQL' -AsSecureString
   $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $dbPassword).Password
   $env:SERVER_ADDRESS = '127.0.0.1'

   .\mvnw.cmd spring-boot:run
   ```

Hibernate valida el esquema al iniciar. Si falla la validación, comprueba que importaste el SQL de **LittleDokyHub_v2** en la base indicada por `DB_URL`.

### Abrir y detener la aplicación

- Espera a que Maven muestre `Started LittledokyhubApplication`. Abre [http://127.0.0.1:8081](http://127.0.0.1:8081) y comprueba que carga el inicio.
- Deja PowerShell abierto mientras uses la aplicación. Para detenerla, presiona **Ctrl+C** en esa terminal.

## 3. Probar como cliente

Las cuentas siguientes se crean al importar el SQL de demostración en una base nueva.

| Rol           | Correo                              | Contraseña          |
| ------------- | ----------------------------------- | -------------------- |
| Cliente       | `cliente.demo@littledokyhub.test` | `ClienteDemo2026!` |
| Administrador | `admin.demo@littledokyhub.test`   | `AdminDemo2026!`   |

1. Abre [Iniciar sesión](http://127.0.0.1:8081/login) y entra con el **cliente**.
2. Abre [Categorías](http://127.0.0.1:8081/categorias). Escoge una pizza con stock, pulsa **Personalizar**, elige tamaño y masa, selecciona los extras que quieras y pulsa **Agregar al pedido**.
3. Abre **Carrito**, comprueba el producto, la cantidad y el total, y pulsa **Ver resumen y continuar**.
4. En el resumen, pulsa **Continuar con envío y pago**. Selecciona **Recojo en tienda** y **Efectivo al recibir o recoger**, y pulsa **Confirmar pedido**. Para probar delivery, elige **Delivery**, ingresa una dirección de prueba y comprueba el cargo de S/ 5.00.
5. Apunta el número del pedido confirmado. Pulsa tu nombre en la barra para entrar a **Mi cuenta**, luego abre [Mis pedidos](http://127.0.0.1:8081/pedidos) y revisa el detalle. El historial muestra los pedidos de la cuenta con la que iniciaste sesión.
6. Con la sesión de cliente abierta, intenta entrar a [Administración](http://127.0.0.1:8081/administracion) y comprueba que se bloquea el acceso. Pulsa **Salir** antes de pasar a la prueba de administrador.

## 4. Probar como administrador

1. Abre [Iniciar sesión](http://127.0.0.1:8081/login) y entra con el **administrador**. El inicio de sesión te lleva al panel. Desde la tienda también puedes abrirlo con el botón **Administrador**.
2. Abre [Pedidos](http://127.0.0.1:8081/administracion/pedidos), busca el número anotado en la prueba del cliente y comprueba el nombre del cliente en la lista. Abre el detalle y revisa los productos, el total, la entrega y el método de pago.
3. Abre [Usuarios](http://127.0.0.1:8081/administracion/usuarios) y pulsa **Nuevo usuario**. Escribe un nombre, un correo de prueba que no exista, una contraseña de al menos ocho caracteres, el rol **CLIENTE** y marca **Cuenta activa**. Pulsa **Guardar usuario** y comprueba que aparece en la lista.
4. Abre una ventana privada del navegador y verifica que el nuevo usuario puede iniciar sesión. En la ventana del administrador, edita esa cuenta, desmarca **Cuenta activa** y guarda. Cierra la sesión de prueba e intenta entrar de nuevo para comprobar que se bloquea el acceso. Puedes reactivarla desde el mismo formulario.
5. En **Productos**, puedes revisar el stock de la pizza comprada. En **Catálogo**, puedes consultar las categorías y las opciones de personalización.

## Pruebas automatizadas

En una terminal nueva, desde la carpeta `LittleDokyHub_v2`, ejecuta las pruebas Java con:

```powershell
.\mvnw.cmd test
```

Para las pruebas de interfaz con JavaScript, instala Node.js 18 o superior y ejecuta:

```powershell
npm ci
npm run test:ui
```

## Autenticación con JWT

El inicio de sesión web emite un JWT en la cookie HttpOnly `DOKY_JWT`. El token CSRF se guarda en `XSRF-TOKEN`. Para probar la API, envía un JSON con `email` y `password` a `POST /api/auth/login` y usa el token obtenido en la cabecera `Authorization: Bearer <token>` de `GET /api/auth/me`. La vigencia predeterminada es de 60 minutos y se puede ajustar con `JWT_EXPIRATION_MINUTES`.

## Documentos del grupo

- [Informe compartido](https://utpedupe-my.sharepoint.com/:w:/g/personal/u24268913_utp_edu_pe/IQAj_ABtRRULRZs7FaCx9Uj9AQ8qbTL_AkfGYUdiAa0A1Uw)
- [Presentación](https://www.canva.com/design/DAHWceo15xg/nIt4bVkshpe6G_nwakZIHg/edit)
