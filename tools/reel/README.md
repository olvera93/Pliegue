# Reel de Instagram

`render.py` dibuja el video vertical de 15 s (1080×1920, 30 fps) y su sonido sin ningún recurso externo. Necesita Python 3 con NumPy, OpenCV y Pillow, ffmpeg y la fuente Inter instalada en `/usr/share/fonts/opentype/inter/` (cambia `FONT_DIR` si está en otro sitio).

```
python3 render.py stills 3.5 10.9   # fotogramas sueltos para revisar
python3 render.py video             # video sin sonido
python3 render.py audio             # sonido
ffmpeg -i video_tmp.mp4 -i audio.wav -map 0:v -map 1:a -c:v copy -c:a aac -shortest reel.mp4
```

Las rutas de salida están al final del script; cámbialas a tu carpeta.
