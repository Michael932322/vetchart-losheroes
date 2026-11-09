# Configurar Firebase para VetChart Los Héroes

Tiempo aproximado: 15 minutos. Solo lo hace **una persona del grupo**; después se comparte el
archivo `google-services.json` en el repositorio. Tome capturas de cada paso para el documento PDF.

## 1. Crear el proyecto

1. Entrar a <https://console.firebase.google.com> con una cuenta de Google del grupo.
2. **Crear un proyecto** → nombre `VetChart Los Heroes` → Google Analytics es opcional (puede desactivarse).

## 2. Registrar la app Android

1. En la página del proyecto, tocar el ícono de **Android**.
2. Nombre del paquete: `com.vetsolutions.vetchart` (debe ser exacto).
3. Apodo: `VetChart`.
4. **Certificado de firma SHA-1** (necesario para *Continuar con Google*). En Android Studio abra la
   terminal y ejecute:

   ```bash
   ./gradlew signingReport        # Windows: gradlew signingReport
   ```

   Copie el valor `SHA1` de la variante `debug`. Otra opción:

   ```bash
   keytool -list -v -alias androiddebugkey -storepass android -keypass android \
     -keystore ~/.android/debug.keystore
   ```

   Cada computadora tiene su propia llave de depuración: si otro integrante quiere probar el
   inicio con Google, agregue también su SHA-1 en *Configuración del proyecto → Tus apps*.

5. Continuar; por ahora no descargue el JSON (se descarga en el paso 5, cuando Google ya esté activo).

## 3. Activar los proveedores de autenticación

*Compilación → Authentication → Comenzar → Sign-in method*:

1. **Correo electrónico/contraseña** → Habilitar → Guardar.
2. **Google** → Habilitar → elegir el correo de asistencia → Guardar.

En *Authentication → Configuración* puede dejar activada la **protección contra la enumeración
de correos** (viene por defecto): la app ya muestra el mismo mensaje exista o no la cuenta.

## 4. Crear Cloud Firestore y publicar las reglas

1. *Compilación → Firestore Database → Crear base de datos*.
2. Ubicación: la más cercana disponible (por ejemplo `us-central1` o `nam5`). No se puede cambiar después.
3. Elegir **modo de producción**.
4. Pestaña **Reglas** → borrar el contenido → pegar todo el archivo [`firestore.rules`](../firestore.rules)
   del repositorio → **Publicar**.

   Con Firebase CLI también se puede hacer desde la terminal:

   ```bash
   npm install -g firebase-tools
   firebase login
   firebase use --add            # elegir el proyecto
   firebase deploy --only firestore:rules
   ```

## 5. Descargar `google-services.json`

1. *Configuración del proyecto (engranaje) → General → Tus apps → VetChart*.
2. Descargar **google-services.json** y copiarlo en la carpeta `app/` del proyecto
   (al lado de `app/build.gradle.kts`).
3. En Android Studio: **Sync Project with Gradle Files**.

Si el archivo se descargó antes de activar Google, vuelva a descargarlo: el inicio con Google
necesita el cliente web (`default_web_client_id`) que solo aparece después de activarlo.

## 6. Preparar los datos de demostración

1. Ejecutar la app en un emulador **con Google Play** e internet.
2. En la pantalla de inicio de sesión tocar **Preparar cuentas de prueba en Firebase** → *Preparar*.
3. Al terminar aparece un mensaje con el resumen. En la consola verá:
   - *Authentication → Users*: 6 cuentas.
   - *Firestore → Datos*: colecciones `usuarios`, `mascotas`, `citas`, `agenda`, `consultas`,
     `vacunas` y `actividad`.

El botón se puede usar varias veces: si las cuentas ya existen, actualiza los mismos documentos.

## Problemas frecuentes

| Síntoma | Causa y solución |
|---|---|
| `File google-services.json is missing` al compilar | Falta el archivo en `app/` (paso 5). |
| «El inicio con Google aún no está configurado» | Google no estaba activo al descargar el JSON, o falta el SHA-1. Repita los pasos 2.4, 3.2 y 5. |
| Google muestra error 10 / `DEVELOPER_ERROR` | El SHA-1 registrado no es el de esta computadora. Agréguelo y espere 5 minutos. |
| «No hay cuentas de Google en el dispositivo» | El emulador no tiene cuenta: *Ajustes → Cuentas → Agregar Google*, o use una imagen con Google Play. |
| «Las reglas de seguridad de Firestore no permiten este cambio» | Las reglas no se publicaron o se pegaron incompletas (paso 4.4). |
| Preparar cuentas falla con `PERMISSION_DENIED` | Igual que el anterior: publique `firestore.rules`. |
