# VetChart Los Héroes — Etapa 3 (aplicación Android con Jetpack Compose)

Primera entrega de la versión Android del proyecto de cátedra: sistema de gestión
administrativa y clínica para **Veterinaria Los Héroes**. Se reutiliza el núcleo en
Kotlin de la Etapa 2 (modelo, repositorios, servicios y validaciones) y se le agrega
una interfaz gráfica construida con **Jetpack Compose** y **Material 3**.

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

## Requerimientos de la entrega

| Requerimiento | Dónde está |
|---|---|
| Autenticación (login/registro) funcional | `ui/autenticacion/` + `servicio/ServicioAutenticacion.kt` |
| Módulo principal con interfaz en Compose | `ui/inicio/`, `ui/mascotas/`, `ui/citas/`, `ui/reportes/`, `ui/perfil/` |
| Navegación entre pantallas | `ui/navegacion/NavegacionVetChart.kt` (Navigation Compose) |
| Validaciones de formularios | `util/ReglasFormulario.kt` + estado de cada ViewModel |

### Pantallas (según los mockups del Anexo A)

| Mockup | Pantalla en la app |
|---|---|
| Fig. 3 Inicio de sesión | `PantallaLogin` (+ `PantallaRegistro` y diálogo de recuperación) |
| Fig. 4 Menú principal | `PantallaInicio` |
| Fig. 5 Lista de mascotas | `PantallaMascotas` (búsqueda y filtros) |
| Fig. 6 Detalle de mascota | `PantallaDetalleMascota` (pestañas Historial / Vacunas / Citas) |
| Fig. 7 Lista de citas | `PantallaCitas` (confirmar y cancelar) |
| Fig. 8 Nueva cita | `PantallaNuevaCita` (horarios libres y costo estimado) |
| Fig. 9 Historial clínico | Pestaña Historial del detalle (línea de tiempo) |
| Fig. 10 Reportes estadísticos | `PantallaReportes` (solo administrador y veterinario) |
| — | `PantallaFormularioMascota` (registrar / editar) y `PantallaPerfil` |

---

## Cómo ejecutar

1. Android Studio (Ladybug o más reciente) → `File > Open` → seleccionar esta carpeta.
2. Esperar a que termine **Gradle Sync** (descarga las dependencias la primera vez).
3. Crear o elegir un emulador con Android 8.0 (API 26) o superior y presionar **Run ▶**.

Desde la terminal:

```bash
./gradlew assembleDebug          # genera app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # pruebas unitarias (lógica, autenticación, validaciones)
./gradlew connectedAndroidTest   # prueba de interfaz en un emulador encendido
```

### Usuarios de prueba

En la pantalla de inicio de sesión hay botones de **Cuentas de prueba** que llenan el formulario.

| Correo | Contraseña | Rol |
|---|---|---|
| `admin@vetheroes.sv` | `admin123` | Administrador |
| `rrosales@vetheroes.sv` | `vet123` | Médico veterinario |
| `amartinez@vetheroes.sv` | `vet123` | Médico veterinario |
| `aramirez@correo.com` | `cliente123` | Cliente |
| `arodriguez@correo.com` | `cliente123` | Cliente |
| `ahernandez@correo.com` | `cliente123` | Cliente |

Las cuentas nuevas creadas desde **Regístrese** siempre tienen rol de cliente y exigen
una contraseña de al menos 8 caracteres con letras y números.

---

## Arquitectura

```
app/src/main/java/com/vetsolutions/vetchart/
├── MainActivity.kt              Única actividad; carga el tema y la navegación
├── VetChartAplicacion.kt        Application: bitácora y contenedor de dependencias
├── datos/                       ContenedorApp (sesión + servicios) y DatosIniciales
├── modelo/                      Entidades de la Etapa 2 (sin cambios)
├── repositorio/                 Repositorios en memoria de la Etapa 2
├── servicio/                    Reglas de negocio de la Etapa 2 + ServicioAutenticacion
├── util/                        Validaciones, ReglasFormulario y Bitacora
├── excepciones/                 Jerarquía VetChartException
└── ui/
    ├── tema/                    Colores, tipografía y TemaVetChart (Material 3)
    ├── componentes/             Composables reutilizables (campos, botones, tarjetas)
    ├── navegacion/              Rutas, barra inferior y NavHost
    ├── autenticacion/           Login, registro y sus ViewModels
    ├── inicio/ mascotas/ citas/ reportes/ perfil/
    ├── ModelosUi.kt             Modelos inmutables para la interfaz
    └── Dependencias.kt          LocalContenedor y vetViewModel { }
```

- **Vista**: funciones `@Composable` sin estado propio; reciben el estado y avisan los eventos.
- **Controlador**: un `ViewModel` por pantalla. Valida, llama a los servicios y publica un
  estado inmutable (`data class Estado…`). Así se aplica el flujo unidireccional de datos.
- **Modelo**: las mismas clases de la Etapa 2. `ContenedorApp.cambios` avisa a todas las
  pantallas cuando cambian los datos, para que se actualicen sin recargar.

## Limitaciones de esta entrega

- Los datos siguen en memoria: se pierden al cerrar la app (Firestore llega en la siguiente entrega).
- La recuperación de contraseña se simula; el inicio con Google se habilitará con Firebase Authentication.
- La versión de consola de la Etapa 2 se conserva en la carpeta [`etapa2-consola/`](etapa2-consola/).
