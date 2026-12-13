# Noticias Chile para Fire Stick - como obtener el APK

Esta carpeta es el proyecto de la app. GitHub (gratis) la compila sola y te deja el APK para descargar.

## Parte 1: compilar el APK (en tu PC, una sola vez)

1. Entra a https://github.com y crea una cuenta gratis (o inicia sesion).
2. Arriba a la derecha: "+" -> "New repository".
   - Repository name: `noticias-tv`
   - Elige **Public**
   - Pulsa "Create repository".
3. En la pagina del repositorio nuevo pulsa el enlace **"uploading an existing file"**.
4. Descomprime este zip. Arrastra TODO el contenido de la carpeta (las carpetas `app`, `.github` y los archivos sueltos) a la ventana de GitHub.
   - Si la carpeta `.github` no aparece en la lista de archivos subidos: despues de subir lo demas, ve a "Add file" -> "Create new file", escribe el nombre `.github/workflows/build.yml` y pega ahi el contenido de ese archivo.
5. Abajo pulsa "Commit changes".
6. Ve a la pestana **Actions**. Veras "Compilar APK" en marcha (tarda unos 3-5 minutos). Espera el tilde verde.
   - Si sale una X roja: abre esa ejecucion, copia el texto del error y envialo a Claude.
7. Cuando termine, en la pagina principal del repositorio, a la derecha, entra a **Releases** -> "Noticias Chile (APK)". Ahi esta `NoticiasChile.apk`.

El enlace fijo para el Fire Stick queda asi (cambia TU-USUARIO por tu usuario de GitHub):

    https://github.com/TU-USUARIO/noticias-tv/releases/download/apk-latest/NoticiasChile.apk

## Parte 2: instalarlo en el Fire Stick

1. En el Fire Stick instala **Downloader** (buscalo en la tienda de apps; es gratis, icono naranja).
2. Ajustes -> Mi Fire TV -> Opciones para desarrolladores -> **Instalar apps desconocidas** -> activa **Downloader**.
   (En versiones nuevas te lo pide solo la primera vez que instalas.)
3. Abre Downloader, escribe el enlace de arriba, pulsa Ir, y cuando termine, "Instalar".
4. La app queda como **Noticias Chile** en tus aplicaciones. Puedes moverla al inicio.

## Como se usa

- Al abrirla muestra los 5 canales. **OK** elige un canal.
- La proxima vez que la abran, parte directo en el ultimo canal que se vio.
- **Atras** o el boton de **menu** (tres lineas) del control: vuelve a la lista de canales.
- Dentro de un canal, **OK** toca el centro de la pantalla (sirve para dar play o activar el sonido).
- Cada canal tiene un boton "Ver en YouTube" por si el reproductor oficial falla.

## Si cambian los enlaces de un canal

Los enlaces estan en `app/src/main/assets/menu.html`. Se editan en GitHub (lapiz) y GitHub vuelve a compilar solo. Despues se reinstala el APK con Downloader.
