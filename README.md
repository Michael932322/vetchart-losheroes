# VetChart Los Héroes — Entrega final

[![Licencia: CC BY-NC-SA 4.0](https://licensebuttons.net/l/by-nc-sa/4.0/88x31.png)](https://creativecommons.org/licenses/by-nc-sa/4.0/deed.es)

Aplicación Android (Kotlin + Jetpack Compose) para la gestión administrativa y clínica de
**Veterinaria Los Héroes**: citas, expedientes clínicos, vacunas y reportes. La identidad la maneja **Firebase Authentication** (correo/contraseña y Google) y todos los
registros se guardan en **Cloud Firestore**, asociados al usuario autenticado, con
sincronización en tiempo real y reglas de seguridad por rol.

**Grupo C – Vet Solutions** · Universidad Don Bosco · Desarrollo de Software para Móviles
Docente: Ing. Carlos Emanuel Dubón Cornejo

| Carné | Integrante |
|---|---|
| LV220238 | Michael Alejandro López Valle |
| RR160517 | Alberto Alkindi Ramírez Rivas |
| RA232736 | Ángel Josué Rodríguez Alemán |
| HA240610 | Anderson Daniel Hernández Acevedo |
| VR222732 | Andrés René Velásquez Rodríguez |

---

## Requerimientos de la entrega final

| Requerimiento | Dónde está |
|---|---|
| 1. Autenticación con Firebase (correo y redes sociales) | Correo/contraseña y Google: `datos/firebase/IdentidadFirebase.kt`, `ui/autenticacion/` (`PantallaLogin`, `PantallaRegistro`, `PantallaCompletarPerfil`, `ClienteGoogle`) |
| 2. Módulos principales y secundarios | Principales: mascotas, citas, inicio, reportes y perfil. Secundarios: atender cita, aplicar vacuna, historial de actividad y gestión de usuarios (`ui/`) |
| 3. Persistencia en Firestore | `datos/firebase/` (`EscritorFirestore`, `SincronizadorFirestore`, `MapeadorFirestore`) + [`firestore.rules`](firestore.rules) |
| 4. Diseño UX/UI con Jetpack Compose | `ui/` (Material 3, tema propio en `ui/tema/`) |
| 5. Mockups | Sección [Mockups](#mockups) de este README (`docs/mockups/`) |
| 6. Licencia Creative Commons | [`LICENSE`](LICENSE) — CC BY-NC-SA 4.0 |
| 7. Repositorio con rama por alumno | Sección [Ramas y colaboradores](#ramas-y-colaboradores) |

## Mockups

Diseño de las pantallas principales de la aplicación.

| Iniciar sesión | Inicio | Mascotas | Detalle de mascota |
|---|---|---|---|
| ![Iniciar sesión](docs/mockups/01-login.png) | ![Inicio](docs/mockups/02-inicio.png) | ![Mascotas](docs/mockups/03-mascotas.png) | ![Detalle de mascota](docs/mockups/04-detalle-mascota.png) |

| Citas | Nueva cita | Historial de actividad | Gestión de usuarios |
|---|---|---|---|
| ![Citas](docs/mockups/05-citas.png) | ![Nueva cita](docs/mockups/06-nueva-cita.png) | ![Historial](docs/mockups/07-historial.png) | ![Usuarios](docs/mockups/08-usuarios.png) |

## Ramas y colaboradores

Cada integrante trabaja en su propia rama y se integra a `main`:

| Rama | Integrante |
|---|---|
| `michael-lopez` | Michael Alejandro López Valle |
| `alberto-ramirez` | Alberto Alkindi Ramírez Rivas |
| `angel-rodriguez` | Ángel Josué Rodríguez Alemán |
| `anderson-hernandez` | Anderson Daniel Hernández Acevedo |
| `andres-velasquez` | Andrés René Velásquez Rodríguez |

### Qué hace la integración

- **Correo y contraseña**: registro (siempre con rol cliente), inicio de sesión, recuperación
  de contraseña por correo real y bloqueo tras 5 intentos fallidos.
- **Google**: botón *Continuar con Google* con Credential Manager. La primera vez se pide
  teléfono, dirección y consentimiento de privacidad para crear el perfil.
- **Sesión persistente**: Firebase recuerda la sesión; al abrir la app se entra directo al menú.
  Al cerrar sesión se detienen las escuchas y se vacía la caché. El personal se desconecta tras
  15 minutos sin uso, y si un administrador desactiva una cuenta, esa sesión se cierra al instante.
- **Firestore**: colecciones `usuarios`, `mascotas`, `citas`, `consultas`, `vacunas`, `agenda` y
  `actividad`. Los documentos de usuario usan el UID como id y los demás guardan `idCliente`.
- **Tiempo real y sin conexión**: las pantallas se actualizan solas cuando otro dispositivo cambia
  algo; la caché persistente permite ver y registrar datos sin red.
- **Reglas de seguridad**: el cliente solo lee lo suyo, solo el veterinario registra consultas y
  vacunas, la bitácora no se puede editar ni borrar, y nadie puede asignarse un rol de personal.

## Configurar Firebase (una sola vez, ~15 minutos)

La guía paso a paso está en [`docs/CONFIGURAR_FIREBASE.md`](docs/CONFIGURAR_FIREBASE.md).
Resumen:

1. Crear el proyecto en <https://console.firebase.google.com> y agregar una app Android con el
   paquete `com.vetsolutions.vetchart`.
2. Registrar la huella **SHA-1** de la llave de depuración (`./gradlew signingReport`).
3. *Authentication → Sign-in method*: activar **Correo electrónico/contraseña** y **Google**.
4. *Firestore Database → Crear base de datos* (modo producción, región `us-central1` o cercana).
5. *Firestore → Reglas*: pegar el contenido de [`firestore.rules`](firestore.rules) y **Publicar**.
6. Descargar `google-services.json` (después de activar Google) y copiarlo en `app/`.
7. Abrir la app y tocar **Preparar cuentas de prueba en Firebase** en la pantalla de inicio de sesión.

> `google-services.json` se sube al repositorio para que el docente y el equipo puedan compilar.
> No es una contraseña: el acceso a los datos lo controlan las reglas de seguridad. Para que
> *Continuar con Google* funcione en otra computadora, agregue también su SHA-1 en Firebase.

## Cómo ejecutar

1. Android Studio (Ladybug o más reciente) → `File > Open` → esta carpeta.
2. Copiar `google-services.json` en `app/` y esperar **Gradle Sync**.
3. Emulador con **Google Play** (Android 8.0 / API 26 o superior) e internet → **Run ▶**.

```bash
./gradlew assembleDebug          # APK de depuración
./gradlew testDebugUnitTest      # 16 pruebas unitarias (sin conexión: usan implementaciones en memoria)
./gradlew connectedAndroidTest   # prueba de interfaz (requiere las cuentas de prueba en Firebase)
```

### Cuentas de prueba

Se crean con el botón **Preparar cuentas de prueba en Firebase** (o al tocar los chips de la
pantalla de inicio de sesión después de prepararlas).

| Correo | Contraseña | Rol |
|---|---|---|
| `admin@vetheroes.sv` | `admin123` | Administrador |
| `rrosales@vetheroes.sv` | `vet123` | Médico veterinario |
| `amartinez@vetheroes.sv` | `vet123` | Médico veterinario |
| `aramirez@correo.com` | `cliente123` | Cliente |
| `ajrodriguez@correo.com` | `cliente123` | Cliente |
| `ahernandez@correo.com` | `cliente123` | Cliente |

## Arquitectura

```
app/src/main/java/com/vetsolutions/vetchart/
├── VetChartAplicacion.kt        Configura Firestore (caché persistente) y crea el contenedor
├── datos/
│   ├── ContenedorApp.kt         Sesión, avisos, servicios e inyección de dependencias
│   ├── Sincronizacion.kt        Contrato de sincronización, historial de actividad
│   ├── firebase/                IdentidadFirebase, PerfilesFirestore, EscritorFirestore,
│   │                            SincronizadorFirestore, MapeadorFirestore, SembradorDemo
│   └── local/                   Implementaciones en memoria para las pruebas unitarias
├── modelo/ servicio/ util/      Lógica de la Etapa 2 (casi sin cambios)
├── repositorio/                 Repositorios = caché local con punto de extensión de persistencia
└── ui/                          Compose: autenticacion, inicio, mascotas, citas, reportes,
                                 perfil, historial, usuarios
```

Los servicios de la Etapa 2 no conocen Firebase. Los repositorios en memoria funcionan como
caché: cuando un servicio crea o actualiza algo, `EscritorFirestore` lo guarda en Firestore en
un lote atómico (documento + agenda + línea de actividad); cuando Firestore avisa un cambio,
`SincronizadorFirestore` reemplaza la caché y las pantallas se recargan.

```
Pantalla (Compose) → ViewModel → Servicio (reglas Etapa 2) → Repositorio (caché)
                                                              ↓ EscritorFirestore   ↑ SincronizadorFirestore
                                                          Cloud Firestore  ←— reglas de seguridad —→
```

La versión de consola de la Etapa 2 se conserva en [`etapa2-consola/`](etapa2-consola/).

## Licencia

Este proyecto está bajo la licencia [Creative Commons Atribución-NoComercial-CompartirIgual 4.0 Internacional](https://creativecommons.org/licenses/by-nc-sa/4.0/deed.es) (CC BY-NC-SA 4.0). Texto completo en [`LICENSE`](LICENSE).

© 2026 Grupo C – Vet Solutions, Universidad Don Bosco.
