# Guion del video — Avance 2: Firebase (10 a 13 minutos, máximo 15)

Grabar el emulador con la grabadora de Android Studio (Running Devices → ⏺) o con OBS.
Conviene tener **dos emuladores** (o emulador + teléfono) para mostrar el tiempo real, y la
consola de Firebase abierta en el navegador. Cada integrante presenta su parte.

Antes de grabar: publicar `firestore.rules`, copiar `google-services.json` y tocar
**Preparar cuentas de prueba en Firebase** una vez.

| # | Tiempo | Qué se muestra | Qué se dice |
|---|---|---|---|
| 1 | 0:00–0:45 | Portada del PDF y repositorio en GitHub | Grupo, proyecto y objetivo del avance: Firebase Authentication + Cloud Firestore. |
| 2 | 0:45–2:00 | Consola de Firebase: Authentication (proveedores y usuarios), Firestore (colecciones) | Configuración: correo/contraseña y Google; modelo de datos con `usuarios`, `mascotas`, `citas`, `consultas`, `vacunas`, `agenda` y `actividad`. |
| 3 | 2:00–3:00 | Android Studio: `datos/firebase/` y `firestore.rules` | Arquitectura: los servicios de la Etapa 2 no cambiaron; los repositorios son caché, `EscritorFirestore` guarda en lote y `SincronizadorFirestore` escucha en tiempo real. |
| 4 | 3:00–4:15 | Login: campos vacíos, contraseña incorrecta (intentos restantes), «¿Olvidó su contraseña?» | Validaciones, manejo de errores de Firebase traducidos al español y recuperación por correo real (mostrar el correo recibido si es posible). |
| 5 | 4:15–5:15 | *Regístrese* con una cuenta nueva → entra sola → en la consola aparece el usuario y su documento con rol `CLIENTE` | El registro crea la cuenta y el perfil con consentimiento de privacidad; el rol siempre es cliente. |
| 6 | 5:15–6:15 | *Continuar con Google* → completar perfil → menú principal | Credential Manager + Firebase; la primera vez se piden teléfono, dirección y consentimiento. |
| 7 | 6:15–7:30 | Como cliente: registrar mascota y agendar cita → mostrar los documentos nuevos en Firestore (`idCliente` = UID) | Persistencia asociada al usuario; la agenda compartida evita choques con citas de otros clientes sin exponer sus datos. |
| 8 | 7:30–9:00 | Dos dispositivos: veterinario (`rrosales`) atiende la cita y aplica una vacuna; en el teléfono del cliente cambian el estado, el historial y el carné **sin recargar** | Sincronización en tiempo real con snapshot listeners; solo el veterinario registra información clínica. |
| 9 | 9:00–10:00 | Historial de actividad (cliente y administrador) | Bitácora inmutable: quién hizo qué y cuándo; el cliente solo ve lo de sus mascotas. |
| 10 | 10:00–11:00 | Admin → Perfil → Gestión de usuarios → desactivar al cliente; en el otro dispositivo la sesión se cierra | Reglas de seguridad + escucha del perfil propio; manejo de sesión consistente. |
| 11 | 11:00–11:45 | Cerrar la app y volver a abrirla (entra directo); modo avión: registrar algo y reconectar | Sesión persistente y caché sin conexión de Firestore. |
| 12 | 11:45–12:30 | Documento PDF (sección de Firebase) y cierre | Qué aprendimos y qué sigue: notificaciones con Cloud Messaging y Custom Claims para roles. |
