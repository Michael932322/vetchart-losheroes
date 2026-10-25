# Guion del video — Etapa 3 (5 a 7 minutos)

Grabar el emulador con la grabadora de Android Studio (Running Devices → ⏺) o con OBS.
Cada integrante presenta la parte que desarrolló; los tiempos son aproximados.

| # | Tiempo | Qué se muestra | Qué se dice |
|---|---|---|---|
| 1 | 0:00–0:30 | Portada del documento y repositorio en GitHub | Grupo, proyecto y objetivo de la Etapa 3: migrar la lógica de Kotlin a Android con Jetpack Compose. |
| 2 | 0:30–1:15 | Android Studio: árbol `ui/`, `datos/`, `servicio/` | Arquitectura: los modelos y servicios de la Etapa 2 se reutilizan; cada pantalla tiene su ViewModel; flujo unidireccional de datos. |
| 3 | 1:15–2:15 | Login: tocar *Iniciar sesión* vacío → errores; contraseña incorrecta → mensaje con intentos restantes | Validaciones de formularios y protección contra intentos repetidos. |
| 4 | 2:15–3:00 | *Regístrese*: llenar con errores (teléfono, contraseña débil, sin aceptar aviso) y luego bien | Registro con validación en vivo, indicador de seguridad y aviso de privacidad; al crear la cuenta se inicia sesión sola. |
| 5 | 3:00–3:45 | Como cliente nuevo: Mascotas → Registrar → formulario → detalle | Formulario con DatePicker (no deja fechas futuras), lista desplegable y navegación con argumentos. |
| 6 | 3:45–4:45 | Nueva cita: tipo, veterinario, fecha → horarios libres → costo → agendar; aparece en Citas y en Inicio | Reglas de agenda de la Etapa 2 dentro de la UI; actualización dinámica entre pantallas. |
| 7 | 4:45–5:30 | Cerrar sesión → entrar como `admin@vetheroes.sv` → Reportes; detalle de *Rocky* con historial y vacunas | Permisos por rol: el cliente no ve Reportes; el administrador sí. Línea de tiempo del historial. |
| 8 | 5:30–6:00 | Botón Atrás en el login (no regresa), rotar pantalla en un formulario | La pila de navegación se limpia al cerrar sesión; el estado sobrevive a la rotación gracias al ViewModel. |
| 9 | 6:00–6:30 | Documento PDF, sección de Jetpack Compose | Cierre: qué aprendimos y qué sigue (Firebase en la próxima entrega). |
