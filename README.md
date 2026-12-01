# Park Bella Estudio (app Android)

App con galerías (Quinceañeras, Niños y Bebés, Familiar, Embarazadas),
Paquetes y Precios (Photobooks), botón de WhatsApp y redes sociales.
Diseño negro y dorado.

## Cómo obtener la APK con GitHub

1. Crea una cuenta en github.com y un repositorio nuevo (por ejemplo `park-bella-app`).
2. Sube TODO el contenido de esta carpeta al repositorio
   (en la página del repositorio: *Add file > Upload files*, arrastra todo).
   Asegúrate de que se suba también la carpeta oculta `.github`.
3. Ve a la pestaña **Actions**. La compilación empieza sola (tarda unos 5 a 10 minutos).
   Si no empieza: *Compilar APK > Run workflow*.
4. Cuando termine con una marca verde, entra a esa ejecución y baja hasta **Artifacts**.
   Descarga `ParkBellaEstudio-apk` (es un .zip con la APK dentro).
5. Pasa la APK al celular e instálala (hay que permitir "instalar apps desconocidas").

## Cómo poner tus fotos

Sube las imágenes a la carpeta `app/src/main/res/drawable/` del repositorio con estos nombres
(minúsculas, sin espacios, formato .jpg o .png):

- Quinceañeras: `quince_1.jpg` ... `quince_8.jpg`
- Niños y Bebés: `ninos_1.jpg` ... `ninos_8.jpg`
- Familiar: `familiar_1.jpg` ... `familiar_8.jpg`
- Embarazadas: `embarazo_1.jpg` ... `embarazo_8.jpg`

Conviene reducir cada foto a unos 1200 px de ancho. Cada vez que subas cambios, GitHub
genera una APK nueva.

## Datos que puedes cambiar

Todo está al inicio de `app/src/main/java/com/parkbella/estudio/MainActivity.kt`:
número de WhatsApp, enlaces de redes, cantidad de fotos y precios de los Photobooks.
