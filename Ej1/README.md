# E1 · Botonera de sonidos

App con tres efectos de sonido (SoundPool) y música en bucle (MediaPlayer).

## ¿Qué hace setMaxStreams()?
Indica cuántos sonidos puede reproducir a la vez un mismo SoundPool. Con
setMaxStreams(1), cada efecto cortaría al anterior. He puesto 6 para que los
tres efectos se solapen incluso pulsando varias veces el mismo botón. Si se
supera el límite, SoundPool detiene el stream de menor prioridad y, a igual
prioridad, el más antiguo. Un número muy alto gasta más CPU. La música no
cuenta en este límite porque usa MediaPlayer.

## ¿Por qué SoundPool y MediaPlayer?
- SoundPool carga en memoria sonidos cortos ya decodificados: poca latencia.
- MediaPlayer lee el audio poco a poco: adecuado para pistas largas.

## Ciclo de vida
Los dos se crean en onStart() y se liberan con release() en onStop(), para no
gastar memoria ni seguir sonando con la app en segundo plano. Se guarda la
posición de la música para continuar donde estaba.

## Velocidad y silencio
La velocidad es el parámetro rate de play(), que admite de 0.5 a 2.0 y también
cambia el tono. «Silencio» pone la música a volumen 0 y no lanza efectos.

## Pruebas de funcionamiento

Imagen

![Captura ejercicio 1](Ej1.png)